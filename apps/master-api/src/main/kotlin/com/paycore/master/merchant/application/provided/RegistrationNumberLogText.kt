package com.paycore.master.merchant.application.provided

/**
 * BRN-UNMASK-001(D-BIZ-007): 조회 View는 사업자등록번호 원문을 담지만 `toString`(로그·예외 메시지로 흘러가는 문자열)에는 마스킹 값만 쓴다 — 로그 마스킹 유지.
 * 모양은 `BusinessRegistrationNumber.masked()`와 같다(앞 3자리 + `*` 7개). View 값은 저장 원문이라 길이는 늘 10이다.
 */
internal fun registrationNumberLogText(raw: String): String = raw.take(VISIBLE_DIGITS) + "*".repeat(MASKED_DIGITS)

private const val VISIBLE_DIGITS = 3
private const val MASKED_DIGITS = 7

/**
 * ADMIN-BIZ-UI-FB-001 B3(BR-BIZ-043 — 명세 §3.3·§3.8): 목록 View는 대표자 이름 원문을 담지만(D-GOV-028 ①) `toString`에는 Domain [BusinessPiiMask.name] 마스킹만 쓴다. null은 그대로.
 */
internal fun representativeNameLogText(raw: String?): String? = raw?.let { com.paycore.master.merchant.domain.BusinessPiiMask.name(it) }
