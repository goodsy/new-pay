/**
 * 사업자 목록 엑셀 내려받기 화면 규칙(BIZ-GUIDE-ALIGN-001 §6.3·§6.7 — D-GOV-031 ④, 제안 BR-BIZ-465·468).
 * 사유 검사는 ADMIN `BusinessExportReasonRule`과 같은 순서의 **안내용 복제**다(판정은 서버가 다시 한다 — 화면을 통과해도 서버 400이면 그 칸 오류를 보인다).
 * 사유 원문은 대화상자 상태에만 있고 이 모듈은 값을 저장·기록하지 않는다.
 */
export const EXPORT_REASON_MAX = 200
export type ExportReasonError = 'REQUIRED' | 'FORMAT' | 'TOO_LONG'

/** 앞뒤 U+0020만 지운다(서버 `trim(' ')` — 전체 공백 `trim()`이면 끝 줄바꿈이 통과해 FORMAT과 어긋난다). */
const trimSpaces = (value: string) => value.replace(/^ +| +$/g, '')
/** 공백 문자만(서버 `Character.isWhitespace`·`isSpaceChar`에서 제어문자를 뺀 것 + U+200B·U+FEFF): Zs·Zl·Zp. */
const BLANK_ONLY = /^[\p{Zs}\p{Zl}\p{Zp}\u200B\uFEFF]*$/u
/** 서버 FORMAT 제어문자: U+0000..U+001F·U+007F(줄바꿈·탭 포함 — U+0080..U+009F는 서버도 막지 않는다). */
// eslint-disable-next-line no-control-regex
const CONTROL = /[\u0000-\u001F\u007F]/
/** 짝 없는 서로게이트. */
const LONE_SURROGATE = /[\uD800-\uDBFF](?![\uDC00-\uDFFF])|(?<![\uD800-\uDBFF])[\uDC00-\uDFFF]/

/** 글자 수 표시(code point — 서버 길이 판정과 같은 단위). */
export function exportReasonLength(value: string): number {
  return [...trimSpaces(value)].length
}

export function exportReasonError(value: string): ExportReasonError | null {
  const text = trimSpaces(value)
  if (BLANK_ONLY.test(text)) return 'REQUIRED'
  if (CONTROL.test(text) || LONE_SURROGATE.test(text)) return 'FORMAT'
  if ([...text].length > EXPORT_REASON_MAX) return 'TOO_LONG'
  return null
}

export const EXPORT_REASON_MESSAGES: Readonly<Record<ExportReasonError, string>> = {
  REQUIRED: '내려받는 사유를 입력하세요.',
  FORMAT: '내려받는 사유에 줄바꿈·탭 같은 제어문자는 쓸 수 없습니다.',
  TOO_LONG: `내려받는 사유는 ${EXPORT_REASON_MAX}자까지 입력할 수 있습니다.`,
}

/** 대화상자 안내(§6.7 — NIT-B9 '내려받는 시점의 데이터'). 행 상한 숫자는 화면 상수로 두지 않는다(NIT-B7 — 넘으면 422 응답의 maxRows로 알린다). */
export const EXPORT_NOTICE =
  '현재 목록 조건·정렬로 최대 행 수(Demo 값)까지 내려받습니다. 파일에는 사업자등록번호 앞 5자리·가린 대표자 이름이 들어가고 상호는 원문입니다. 파일은 내려받는 시점의 데이터로 다시 만들어지므로 지금 화면에 보이는 목록과 다를 수 있습니다. 내려받기는 감사 기록에 남습니다.'
/** '?' 말풍선(사용자 요청 — 상한·마스킹 설명). */
export const EXPORT_HELP =
  '파일에는 사업자등록번호 앞 5자리(123-45-*****)와 가린 대표자 이름이 들어가고, 상호는 원문입니다. 영업 담당자 열은 없습니다. 한 번에 최대 행 수(Demo 값)를 넘는 조건이면 파일을 만들지 않으니 조건을 좁혀 주세요. 번호 조회 결과는 내려받을 수 없습니다.'
export const EXPORT_DONE = '파일을 내려받았습니다. 파일 내용은 내려받는 시점의 데이터입니다.'

const count = (n: number) => n.toLocaleString('en-US')

export function exportTooLargeMessage(maxRows: number | undefined): string {
  return maxRows === undefined
    ? '조건을 좁혀 주세요. 한 번에 내려받을 수 있는 행 수(Demo 값)를 넘었습니다.'
    : `조건을 좁혀 주세요. 한 번에 최대 ${count(maxRows)}행(Demo 값)까지 내려받을 수 있습니다.`
}

/** 429 문구는 응답의 `window`로 고른다(rev 0.3b NIT-R3) — 숫자는 응답 `perMinute`(NIT-B7). 창을 모르면 null(호출자가 일반 문구). */
export function exportRateLimitedMessage(window: 'EXPORT' | 'BUSINESS_READ' | undefined, perMinute: number | undefined): string | null {
  if (window === 'EXPORT') {
    return perMinute === undefined ? '내려받기가 너무 잦습니다(Demo 값). 잠시 후 다시 시도하세요.' : `내려받기는 분당 ${count(perMinute)}회(Demo 값)까지입니다. 잠시 후 다시 시도하세요.`
  }
  if (window === 'BUSINESS_READ') {
    return perMinute === undefined
      ? '사업자 조회가 너무 잦습니다. 잠시 후 다시 시도하세요(목록·상세·이력·번호 조회·내려받기 합산, Demo 값·운영값 아님).'
      : `사업자 조회가 너무 잦습니다. 잠시 후 다시 시도하세요(사업자 조회 분당 ${count(perMinute)}회 — 목록·상세·이력·번호 조회·내려받기 합산, Demo 값·운영값 아님).`
  }
  return null
}

export const EXPORT_UNAVAILABLE = '사업자 정보를 읽지 못했거나 파일을 만들지 못해 내려받지 않았습니다. 잠시 후 다시 시도하세요.'
export const EXPORT_AUDIT_UNAVAILABLE = '감사 기록을 남길 수 없어 파일을 내려주지 않았습니다. 잠시 후 다시 시도하세요.'
/** 사유 밖 400 뒤(리뷰 MAJOR-1): 대화상자를 닫고 목록을 다시 검색할 때까지 내려받기를 막는다. */
export const EXPORT_SEARCH_AGAIN = '목록을 다시 검색한 뒤 내려받으세요.'
