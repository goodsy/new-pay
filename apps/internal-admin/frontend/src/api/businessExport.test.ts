import { describe, expect, it, vi } from 'vitest'
import { ApiError, XSRF_COOKIE, XSRF_HEADER } from './client'
import { businessExportBody, createAdminApi, XLSX_MEDIA_TYPE } from './adminApi'

/**
 * BIZ-GUIDE-ALIGN-001 S4-4 T4-18(화면 API 부분 — §6.3): `POST /api/businesses/exports`.
 * - 본문 = 목록 조건·정렬(빈 값 키 생략, `after`·`limit` 없음) + `reason`. Accept = xlsx + JSON(오류 JSON이 406이 되지 않게 — S4-3 기록).
 * - 200 = Blob + 서버 `Content-Disposition` 파일명(안전한 모양만 — 아니면 고정 이름). 200인데 xlsx가 아니면 실패.
 * - 오류 JSON: 422 `EXPORT_TOO_LARGE` maxRows, 429 window·perMinute, 400 fieldErrors, 503 `UNAVAILABLE`·`AUDIT_UNAVAILABLE`, 403.
 */
const XSRF = `${XSRF_COOKIE}=tok-x`
const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
const xlsx = (disposition: string | null, type = XLSX_MEDIA_TYPE) => {
  const headers: Record<string, string> = { 'Content-Type': type }
  if (disposition !== null) headers['Content-Disposition'] = disposition
  return new Response(new Uint8Array([0x50, 0x4b, 0x03, 0x04]), { status: 200, headers })
}
function apiWith(response: Response, cookie = XSRF) {
  const fetch = vi.fn(async (_input: string, _init: RequestInit) => response)
  return { api: createAdminApi({ fetch, cookie: () => cookie }), fetch }
}

describe('businessExportBody', () => {
  it('copies the list criteria (empty values omitted), drops after/limit, adds reason as typed', () => {
    expect(businessExportBody({ displayNamePrefix: '', businessType: 'INDIVIDUAL', after: 'cur', limit: 20, sort: 'DISPLAY_NAME', direction: 'ASC', salesManager: 'MINE' }, ' 월말 정산 ')).toEqual({
      businessType: 'INDIVIDUAL', sort: 'DISPLAY_NAME', direction: 'ASC', salesManager: 'MINE', reason: ' 월말 정산 ',
    })
  })
})

describe('exportBusinesses', () => {
  it('POSTs same-origin with CSRF, Accept xlsx + JSON, the JSON body; returns the blob and the server file name', async () => {
    const { api, fetch } = apiWith(xlsx('attachment; filename="businesses-20261130-101112.xlsx"'))
    const file = await api.exportBusinesses({ contractStatus: 'CONTRACT_ACTIVE', createdFrom: '2026-11-01' }, '감사 대응')
    expect(file.filename).toBe('businesses-20261130-101112.xlsx')
    expect(file.blob.size).toBe(4)
    const [path, init] = fetch.mock.calls[0]!
    expect(path).toBe('/api/businesses/exports')
    expect(init.method).toBe('POST')
    expect(init.credentials).toBe('same-origin')
    expect(init.cache).toBe('no-store')
    const headers = new Headers(init.headers)
    expect(headers.get('Accept')).toBe(`${XLSX_MEDIA_TYPE}, application/json`)
    expect(headers.get('Content-Type')).toBe('application/json')
    expect(headers.get(XSRF_HEADER)).toBe('tok-x')
    expect(JSON.parse(init.body as string)).toEqual({ contractStatus: 'CONTRACT_ACTIVE', createdFrom: '2026-11-01', reason: '감사 대응' })
  })

  it('an unexpected or missing file name falls back to a fixed name (never a path or quoted junk)', async () => {
    for (const d of [null, 'attachment', 'attachment; filename="../x.xlsx"', 'attachment; filename="a b.xlsx"', 'attachment; filename="businesses.exe"']) {
      const { api } = apiWith(xlsx(d))
      expect((await api.exportBusinesses({}, '확인')).filename, String(d)).toBe('businesses.xlsx')
    }
  })

  it('a 200 that is not xlsx is a failure (no file)', async () => {
    const { api } = apiWith(xlsx('attachment; filename="businesses-20261130-101112.xlsx"', 'text/html'))
    await expect(api.exportBusinesses({}, '확인')).rejects.toMatchObject({ code: 'SERVER_ERROR' })
  })

  it('refuses without the XSRF cookie (not sent)', async () => {
    const { api, fetch } = apiWith(xlsx(null), '')
    await expect(api.exportBusinesses({}, '확인')).rejects.toMatchObject({ code: 'CSRF_MISSING' })
    expect(fetch).not.toHaveBeenCalled()
  })

  it('422 EXPORT_TOO_LARGE keeps maxRows; 429 keeps window + perMinute; invalid numbers / windows are dropped', async () => {
    const tooLarge = await apiWith(json(422, { error: 'EXPORT_TOO_LARGE', maxRows: 1234 })).api.exportBusinesses({}, '확인').catch((e: unknown) => e)
    expect(tooLarge).toBeInstanceOf(ApiError)
    expect(tooLarge).toMatchObject({ status: 422, code: 'EXPORT_TOO_LARGE', limit: { maxRows: 1234 } })
    const exportWindow = await apiWith(json(429, { error: 'RATE_LIMITED', window: 'EXPORT', perMinute: 7 })).api.exportBusinesses({}, '확인').catch((e: unknown) => e)
    expect(exportWindow).toMatchObject({ code: 'RATE_LIMITED', limit: { window: 'EXPORT', perMinute: 7 } })
    const readWindow = await apiWith(json(429, { error: 'RATE_LIMITED', window: 'BUSINESS_READ', perMinute: 41 })).api.exportBusinesses({}, '확인').catch((e: unknown) => e)
    expect(readWindow).toMatchObject({ code: 'RATE_LIMITED', limit: { window: 'BUSINESS_READ', perMinute: 41 } })
    const odd = await apiWith(json(429, { error: 'RATE_LIMITED', window: 'OTHER', perMinute: -1 })).api.exportBusinesses({}, '확인').catch((e: unknown) => e)
    expect((odd as ApiError).limit).toEqual({})
    const oddRows = await apiWith(json(422, { error: 'EXPORT_TOO_LARGE', maxRows: '1000' })).api.exportBusinesses({}, '확인').catch((e: unknown) => e)
    expect((oddRows as ApiError).limit).toEqual({})
  })

  it('400 keeps reason field errors; 503 UNAVAILABLE / AUDIT_UNAVAILABLE and 403 keep their codes', async () => {
    const invalid = await apiWith(json(400, { error: 'INVALID_INPUT', fieldErrors: [{ path: 'reason', code: 'TOO_LONG' }] })).api.exportBusinesses({}, '확인').catch((e: unknown) => e)
    expect(invalid).toMatchObject({ code: 'INVALID_INPUT', fieldErrors: [{ path: 'reason', code: 'TOO_LONG' }] })
    await expect(apiWith(json(503, { error: 'UNAVAILABLE' })).api.exportBusinesses({}, '확인')).rejects.toMatchObject({ code: 'UNAVAILABLE' })
    await expect(apiWith(json(503, { error: 'AUDIT_UNAVAILABLE' })).api.exportBusinesses({}, '확인')).rejects.toMatchObject({ code: 'AUDIT_UNAVAILABLE' })
    await expect(apiWith(json(403, { error: 'FORBIDDEN' })).api.exportBusinesses({}, '확인')).rejects.toMatchObject({ code: 'FORBIDDEN' })
  })
})
