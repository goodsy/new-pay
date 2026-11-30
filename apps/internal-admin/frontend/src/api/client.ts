import { type ConsoleErrorCode, errorCodeFrom } from '../errors/errorCodes'
import { parseFieldErrors, type FieldError } from '../errors/fieldErrors'
import { parseInputProblem } from '../errors/inputProblems'

/** 서버가 세션 저장 CSRF 토큰을 전달하는 쿠키(HttpOnly 아님)와, 상태 변경 요청에서 돌려보내는 헤더(D-10). */
export const XSRF_COOKIE = '__Host-PCADMIN-XSRF'
export const XSRF_HEADER = 'X-XSRF-TOKEN'

const SAFE_METHODS = new Set(['GET', 'HEAD'])

/** I-111: 입력 거절의 필드·이유 code(값 원문 없음). */
export interface InputProblem {
  field: string
  reason: string
}

/**
 * BIZ-GUIDE-ALIGN-001 §6.3: 내려받기 한도 오류의 숫자(422 `EXPORT_TOO_LARGE` maxRows, 429 `RATE_LIMITED` window·perMinute). 모양이 어긋난 값은 버린다(화면은 숫자 없는 문구).
 */
export interface LimitProblem {
  maxRows?: number
  window?: 'EXPORT' | 'BUSINESS_READ'
  perMinute?: number
}

export class ApiError extends Error {
  readonly status: number
  readonly code: ConsoleErrorCode
  readonly detail?: InputProblem
  /** BUSINESS-PROFILE-001 §7.3: 사업자 명령 400의 필드 오류(path·code만 — 문법·code 집합 밖이면 없음). */
  readonly fieldErrors?: FieldError[]
  /** 내려받기 422·429의 한도 숫자([LimitProblem]). */
  readonly limit?: LimitProblem

  constructor(status: number, code: ConsoleErrorCode, detail?: InputProblem, fieldErrors?: FieldError[], limit?: LimitProblem) {
    super(code)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    if (detail) this.detail = detail
    if (fieldErrors) this.fieldErrors = fieldErrors
    if (limit) this.limit = limit
  }
}

export interface ApiRequest {
  method?: string
  body?: unknown
}

export interface ApiDeps {
  fetch: (input: string, init: RequestInit) => Promise<Response>
  cookie: () => string
}

const browserDeps: ApiDeps = {
  fetch: (input, init) => globalThis.fetch(input, init),
  cookie: () => document.cookie,
}

export function readCookie(name: string, cookieHeader: string): string | undefined {
  for (const part of cookieHeader.split(';')) {
    const index = part.indexOf('=')
    if (index < 0) continue
    if (part.slice(0, index).trim() === name) return part.slice(index + 1).trim()
  }
  return undefined
}

/**
 * 같은 출처 `/api/` JSON 호출의 단일 진입점. 세션 쿠키는 브라우저가 보낸다(`credentials: 'same-origin'`).
 * 상태 변경 요청은 XSRF 쿠키 값을 헤더로 돌려보내고, 쿠키가 없으면 보내지 않는다(서버도 거부한다).
 * 권한 판정은 서버가 하고 이 함수는 표시용 오류 code만 만든다.
 */
function requestInit(method: string, body: unknown, accept: string, deps: ApiDeps): RequestInit {
  const headers: Record<string, string> = { Accept: accept }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (!SAFE_METHODS.has(method)) {
    const token = readCookie(XSRF_COOKIE, deps.cookie())
    if (!token) throw new ApiError(0, 'CSRF_MISSING')
    headers[XSRF_HEADER] = token
  }
  return {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    credentials: 'same-origin',
    cache: 'no-store',
    redirect: 'error',
  }
}

async function failure(response: Response): Promise<ApiError> {
  const body: unknown = await response.json().catch(() => null)
  const code = errorCodeFrom(response.status, body)
  return new ApiError(
    response.status,
    code,
    code === 'INVALID_INPUT' ? parseInputProblem(body) : undefined,
    code === 'INVALID_INPUT' ? parseFieldErrors(body) : undefined,
    code === 'EXPORT_TOO_LARGE' || code === 'RATE_LIMITED' ? parseLimitProblem(body) : undefined,
  )
}

const positiveInt = (v: unknown): number | undefined => (typeof v === 'number' && Number.isSafeInteger(v) && v > 0 ? v : undefined)

function parseLimitProblem(body: unknown): LimitProblem {
  if (typeof body !== 'object' || body === null) return {}
  const { maxRows, window, perMinute } = body as { maxRows?: unknown; window?: unknown; perMinute?: unknown }
  const limit: LimitProblem = {}
  const rows = positiveInt(maxRows)
  if (rows !== undefined) limit.maxRows = rows
  if (window === 'EXPORT' || window === 'BUSINESS_READ') {
    limit.window = window
    const n = positiveInt(perMinute)
    if (n !== undefined) limit.perMinute = n
  }
  return limit
}

/**
 * 같은 출처 `/api/` JSON 호출의 단일 진입점. 세션 쿠키는 브라우저가 보낸다(`credentials: 'same-origin'`).
 * 상태 변경 요청은 XSRF 쿠키 값을 헤더로 돌려보내고, 쿠키가 없으면 보내지 않는다(서버도 거부한다).
 * 권한 판정은 서버가 하고 이 함수는 표시용 오류 code만 만든다.
 */
export async function apiFetch<T>(path: string, request: ApiRequest = {}, deps: ApiDeps = browserDeps): Promise<T> {
  if (!path.startsWith('/api/')) throw new Error('apiFetch only calls same-origin /api/ paths')
  const response = await deps.fetch(path, requestInit((request.method ?? 'GET').toUpperCase(), request.body, 'application/json', deps))
  if (response.ok) {
    return (response.status === 204 ? undefined : await response.json()) as T
  }
  throw await failure(response)
}

/** 내려받은 파일(Blob + 저장 이름). */
export interface DownloadedFile {
  blob: Blob
  filename: string
}

/**
 * 같은 출처 `/api/` 파일 내려받기(BIZ-GUIDE-ALIGN-001 §6.3 — 사업자 목록 엑셀). [apiFetch]와 같은 쿠키·CSRF·캐시 규칙이고 Accept는 `<파일 형식>, application/json`
 * (오류는 JSON — Accept에 JSON이 없으면 서버 오류 응답이 406이 된다). 200인데 형식이 [mediaType]이 아니면 실패(SERVER_ERROR — 파일 없음).
 * 파일 이름은 `Content-Disposition`의 `filename`이 [safeName]에 맞을 때만 쓰고, 아니면 [fallbackName](경로·따옴표·다른 확장자를 저장 이름으로 쓰지 않는다).
 */
export async function apiDownload(
  path: string,
  request: ApiRequest & { mediaType: string; safeName: RegExp; fallbackName: string },
  deps: ApiDeps = browserDeps,
): Promise<DownloadedFile> {
  if (!path.startsWith('/api/')) throw new Error('apiDownload only calls same-origin /api/ paths')
  const response = await deps.fetch(path, requestInit((request.method ?? 'POST').toUpperCase(), request.body, `${request.mediaType}, application/json`, deps))
  if (!response.ok) throw await failure(response)
  const type = (response.headers.get('Content-Type') ?? '').split(';')[0]!.trim().toLowerCase()
  if (type !== request.mediaType) throw new ApiError(response.status, 'SERVER_ERROR')
  const named = /(?:^|;)\s*filename="([^"]*)"/i.exec(response.headers.get('Content-Disposition') ?? '')?.[1]
  return { blob: await response.blob(), filename: named !== undefined && request.safeName.test(named) ? named : request.fallbackName }
}
