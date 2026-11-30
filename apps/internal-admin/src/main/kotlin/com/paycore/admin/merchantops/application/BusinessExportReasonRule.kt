package com.paycore.admin.merchantops.application

import com.paycore.admin.merchantops.application.provided.BusinessExportRequest
import com.paycore.admin.merchantops.application.provided.BusinessFieldError

/**
 * 내려받는 사유 규칙(D-GOV-031 ④): 앞뒤 공백(U+0020)을 뺀 뒤 1..200 code point, 제어문자(U+0000..U+001F·U+007F)와 짝 없는 서로게이트 금지.
 * 공백 문자로만 이루어진 값(U+00A0·U+2000..U+200B·U+3000·U+FEFF 등)은 없음(REQUIRED)이다.
 *
 * 감사에는 입력 분류([classify])만 남긴다 — `Y` 유효, `N` 없음·null·공백만, `INVALID` 그 밖 위반. 원문·길이·digest는 남기지 않는다.
 */
internal object BusinessExportReasonRule {
    const val VALID = "Y"
    const val MISSING = "N"
    const val INVALID = "INVALID"
    private const val MAX_CODE_POINTS = 200
    private const val PATH = "reason"

    fun classify(reason: BusinessExportRequest.Reason): String = when (error(reason)) {
        null -> VALID
        "REQUIRED" -> MISSING
        else -> INVALID
    }

    fun fieldErrors(reason: BusinessExportRequest.Reason): List<BusinessFieldError> = listOfNotNull(error(reason)?.let { BusinessFieldError(PATH, it) })

    private fun error(reason: BusinessExportRequest.Reason): String? = when (reason) {
        BusinessExportRequest.Reason.Absent -> "REQUIRED"
        BusinessExportRequest.Reason.NotText -> "FORMAT"
        is BusinessExportRequest.Reason.Text -> textError(reason.value.trim(' '))
    }

    private fun textError(value: String): String? = when {
        value.isEmpty() || value.all(::blank) -> "REQUIRED"
        value.any { it.code <= 0x1F || it.code == 0x7F } || !wellFormedUtf16(value) -> "FORMAT"
        value.codePointCount(0, value.length) > MAX_CODE_POINTS -> "TOO_LONG"
        else -> null
    }

    /** 공백 문자만(U+00A0·U+2000..U+200B·U+3000·U+FEFF 포함)이면 사유가 없는 것으로 본다. 줄바꿈 등 제어문자는 여기서 빼고 FORMAT으로 둔다. */
    private fun blank(c: Char): Boolean = !c.isISOControl() && (Character.isWhitespace(c) || Character.isSpaceChar(c) || c == '\u200B' || c == '\uFEFF')

    private fun wellFormedUtf16(value: String): Boolean {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            when {
                Character.isHighSurrogate(c) -> if (i + 1 < value.length && Character.isLowSurrogate(value[i + 1])) i++ else return false
                Character.isLowSurrogate(c) -> return false
            }
            i++
        }
        return true
    }
}
