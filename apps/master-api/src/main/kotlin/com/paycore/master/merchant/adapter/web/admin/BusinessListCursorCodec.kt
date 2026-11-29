package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessListCursor
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.DisplayName
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.time.Instant
import java.util.Base64

/**
 * BIZ-GUIDE-ALIGN-001 §4.2(값 커서 글자 모양 — MASTER가 만들고 MASTER가 해석한다, ADMIN은 불투명): `<사업자 키>.<v>.<s>.<d>.<base64url(k)>` — `v` = `1`, `s` = `C`·`U`·`N`(정렬), `d` = `A`·`D`(방향),
 * `k` = 정렬 값 바이트(시각 = UTC epoch ms 10진 ASCII, 상호 = 원문 UTF-8 — JSON을 쓰지 않아 이스케이프 팽창이 없다).
 * - 길이: 상호 최대 100 code point × 4바이트 = 400바이트 → base64url 534자 → 커서 최장 571자. 상한 [MAX_LENGTH] 1,024자(여유) — **해독 전에** 전체 길이·조각 형식을 본다.
 * - 해독 엄격성(r2 ④): 패딩 없는 정규형 base64url만(길이 mod 4 = 1·남는 비트 ≠ 0 거절 — 다시 인코딩한 값이 입력과 같아야 함), UTF-8은 엄격 디코더(대체 문자 없음),
 *   시각은 앞자리 0 없는 10진 숫자(`0`만 예외) 0..[MAX_EPOCH_MILLI], 상호는 `DisplayName.errorOf == null`. 하나라도 어긋나면 null(호출자 400 `REQUEST_MALFORMED`).
 */
object BusinessListCursorCodec {
    const val MAX_LENGTH = 1_024
    private const val VERSION = "1"
    private const val MAX_EPOCH_MILLI = 253_402_300_799_999L // 9999-12-31T23:59:59.999Z
    private val BUSINESS_ID = Regex("^biz_[0-9A-HJKMNP-TV-Z]{26}$")
    private val KEY_TEXT = Regex("^[A-Za-z0-9_-]+$")
    private val EPOCH_TEXT = Regex("^(0|[1-9][0-9]{0,14})$")
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    fun encode(cursor: BusinessListCursor): String {
        val key = when (val k = cursor.key) {
            is BusinessListCursor.Key.At -> k.at.toEpochMilli().also { require(it in 0..MAX_EPOCH_MILLI) { "cursor time out of range" } }.toString().toByteArray(Charsets.US_ASCII)
            is BusinessListCursor.Key.Name -> k.value.toByteArray(Charsets.UTF_8)
        }
        return "${cursor.businessId.value}.$VERSION.${cursor.sort.code}.${cursor.direction.code}.${encoder.encodeToString(key)}"
    }

    fun decode(text: String): BusinessListCursor? {
        if (text.length > MAX_LENGTH) return null
        val parts = text.split('.')
        if (parts.size != PARTS) return null
        val (id, version, sortCode, directionCode, keyText) = parts
        if (!BUSINESS_ID.matches(id) || version != VERSION || sortCode.length != 1 || directionCode.length != 1 || !KEY_TEXT.matches(keyText)) return null
        val sort = BusinessListSort.ofCode(sortCode[0]) ?: return null
        val direction = BusinessListSortDirection.ofCode(directionCode[0]) ?: return null
        val bytes = canonicalBase64Url(keyText) ?: return null
        val key = if (sort == BusinessListSort.DISPLAY_NAME) name(bytes) else time(bytes)
        return key?.let { BusinessListCursor(BusinessId(id), sort, direction, it) }
    }

    private fun canonicalBase64Url(text: String): ByteArray? {
        if (text.length % 4 == 1) return null
        val bytes = try {
            Base64.getUrlDecoder().decode(text)
        } catch (e: IllegalArgumentException) {
            return null
        }
        return bytes.takeIf { encoder.encodeToString(it) == text }
    }

    private fun time(bytes: ByteArray): BusinessListCursor.Key? {
        if (bytes.any { it < '0'.code.toByte() || it > '9'.code.toByte() }) return null
        val digits = String(bytes, Charsets.US_ASCII)
        if (!EPOCH_TEXT.matches(digits)) return null
        val millis = digits.toLong().takeIf { it in 0..MAX_EPOCH_MILLI } ?: return null
        return BusinessListCursor.Key.At(Instant.ofEpochMilli(millis))
    }

    private fun name(bytes: ByteArray): BusinessListCursor.Key? {
        val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        val value = try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            return null
        }
        return if (DisplayName.errorOf(value) == null) BusinessListCursor.Key.Name(value) else null
    }

    private const val PARTS = 5
}
