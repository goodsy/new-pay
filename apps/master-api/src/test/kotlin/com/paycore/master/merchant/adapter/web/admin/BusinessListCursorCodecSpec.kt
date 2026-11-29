package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessListCursor
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.domain.BusinessId
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import java.time.Instant
import java.util.Base64

/**
 * BIZ-GUIDE-ALIGN-001 §4.2 T2-03(값 커서 글자 모양 — r1 MAJOR-1·r2 ④): 왕복(시각·상호·최장 상호 571자), 해독 **전** 길이 상한 1,024자, 조각 형식·`v`·정렬/방향 조각, 정규형 base64url
 * (패딩·길이 mod 4 = 1·남는 비트), 엄격 UTF-8(잘못된 바이트·서로게이트 조각 — 대체 문자 없음), 시각 앞자리 0·범위·숫자 밖 문자, 상호 규칙(`DisplayName.errorOf`). 값은 시험 값이다.
 */
class BusinessListCursorCodecSpec : BehaviorSpec({

    val id = BusinessId("biz_01JC0000000000000000000001")
    val b64 = Base64.getUrlEncoder().withoutPadding()
    fun raw(key: ByteArray, s: Char = 'N', d: Char = 'A', v: String = "1") = "${id.value}.$v.$s.$d.${b64.encodeToString(key)}"

    Given("a cursor written by MASTER") {
        Then("time cursors (created / updated × asc / desc) and name cursors round-trip; the time key is epoch ms ASCII and the name key raw UTF-8 bytes") {
            listOf(BusinessListSort.CREATED_AT, BusinessListSort.UPDATED_AT).forEach { sort ->
                BusinessListSortDirection.entries.forEach { direction ->
                    val cursor = BusinessListCursor(id, sort, direction, BusinessListCursor.Key.At(Instant.parse("2026-10-09T02:00:00.123Z")))
                    withClue("$sort/$direction") { BusinessListCursorCodec.decode(BusinessListCursorCodec.encode(cursor)) shouldBe cursor }
                }
            }
            BusinessListCursorCodec.encode(BusinessListCursor(id, BusinessListSort.CREATED_AT, BusinessListSortDirection.DESC, BusinessListCursor.Key.At(Instant.parse("2026-10-09T02:00:00Z")))) shouldBe
                "biz_01JC0000000000000000000001.1.C.D.MTc5MTUxMTIwMDAwMA"
            listOf("가", "DEMO 사업자 (운영값 아님)", "50%_!.점", "😀상호").forEach { name ->
                val cursor = BusinessListCursor(id, BusinessListSort.DISPLAY_NAME, BusinessListSortDirection.DESC, BusinessListCursor.Key.Name(name))
                withClue(name) {
                    BusinessListCursorCodec.encode(cursor).substringAfterLast('.') shouldBe b64.encodeToString(name.toByteArray(Charsets.UTF_8))
                    BusinessListCursorCodec.decode(BusinessListCursorCodec.encode(cursor)) shouldBe cursor
                }
            }
            BusinessListCursorCodec.decode(raw("0".toByteArray(), 'C', 'A'))!!.key shouldBe BusinessListCursor.Key.At(Instant.EPOCH)
            BusinessListCursorCodec.decode(raw("253402300799999".toByteArray(), 'U', 'D'))!!.key shouldBe BusinessListCursor.Key.At(Instant.parse("9999-12-31T23:59:59.999Z"))
        }

        Then("r1 MAJOR-1: the longest name (100 four-byte characters) gives a 571-character cursor that round-trips, and the cursor text never shows the name in toString") {
            val longest = "😀".repeat(100)
            val cursor = BusinessListCursor(id, BusinessListSort.DISPLAY_NAME, BusinessListSortDirection.ASC, BusinessListCursor.Key.Name(longest))
            val text = BusinessListCursorCodec.encode(cursor)
            text.length shouldBe 571
            text.length shouldBeLessThanOrEqual BusinessListCursorCodec.MAX_LENGTH
            BusinessListCursorCodec.decode(text) shouldBe cursor
            cursor.toString() shouldNotContain "😀"
        }
    }

    Given("a cursor that is not exactly what MASTER writes") {
        Then("over 1,024 characters is rejected before decoding; 1,024 characters of well-formed pieces still reach the value check") {
            val tooLong = "${id.value}.1.N.A." + "A".repeat(BusinessListCursorCodec.MAX_LENGTH - 37 + 1)
            tooLong.length shouldBe 1_025
            BusinessListCursorCodec.decode(tooLong).shouldBeNull()
            // 1,024자(고정부 37 + 987): 조각 형식은 맞지만 값(상호 100 code point 초과)이 규칙 밖 → 거부.
            BusinessListCursorCodec.decode("${id.value}.1.N.A." + "QUFB".repeat(246) + "QUE").shouldBeNull()
        }

        Then("piece format: missing / extra pieces, another id kind, unknown version, sort or direction, empty key, characters outside base64url") {
            val good = raw("가나".toByteArray())
            BusinessListCursorCodec.decode(good)!!.key shouldBe BusinessListCursor.Key.Name("가나")
            listOf(
                id.value, "${id.value}.1.N.A", "${id.value}.1.N.A.6rCA.x", "mer_01JC0000000000000000000001.1.N.A.6rCA", "biz_01jc0000000000000000000001.1.N.A.6rCA",
                raw("가".toByteArray(), v = "2"), raw("가".toByteArray(), v = "01"), raw("가".toByteArray(), s = 'X'), raw("가".toByteArray(), s = 'n'),
                raw("가".toByteArray(), d = 'Z'), "${id.value}.1.NN.A.6rCA", "${id.value}.1.N.AD.6rCA", "${id.value}.1.N.A.", "${id.value}.1.N.A.6rC+", "${id.value}.1.N.A.6rC/",
                " $good", "$good ", "${id.value}..N.A.6rCA",
            ).forEach { withClue(it) { BusinessListCursorCodec.decode(it).shouldBeNull() } }
        }

        Then("r2 ④ canonical base64url only: padding, length mod 4 = 1 and non-zero leftover bits are rejected") {
            val name = b64.encodeToString("가".toByteArray()) // 3바이트 → 4자(패딩 없음)
            BusinessListCursorCodec.decode("${id.value}.1.N.A.$name").shouldNotBeNullKey()
            val twoBytes = b64.encodeToString(byteArrayOf(0x41, 0x42)) // "QUI" — 마지막 문자 남는 비트 0
            BusinessListCursorCodec.decode("${id.value}.1.N.A.$twoBytes")!!.key shouldBe BusinessListCursor.Key.Name("AB")
            listOf("QUI=", "QUJ", "QUK", "Q", "QUJDR", "QUJD=").forEach { k -> withClue(k) { BusinessListCursorCodec.decode("${id.value}.1.N.A.$k").shouldBeNull() } }
        }

        Then("r2 ④ strict UTF-8 (no replacement character) and the display-name rule for name keys") {
            listOf(
                byteArrayOf(0xC3.toByte()), byteArrayOf(0xFF.toByte(), 0x41), byteArrayOf(0xED.toByte(), 0xA0.toByte(), 0x80.toByte()), // 잘린 2바이트·잘못된 바이트·서로게이트 조각(U+D800)
                byteArrayOf(0xC0.toByte(), 0xAF.toByte()), // 과잉 길이 인코딩
                " 가".toByteArray(), "가 ".toByteArray(), "가\u0000".toByteArray(), "".toByteArray(), "가".repeat(101).toByteArray(),
            ).forEach { k -> withClue(k.toList()) { BusinessListCursorCodec.decode(raw(k)).shouldBeNull() } }
        }

        Then("r2 ④ time keys: ASCII digits without leading zeros, 0..253402300799999; a name on a time sort (and a time on a name sort if not a valid name) fails") {
            listOf("01", "00", "-1", "+1", "1.0", " 1", "1e3", "253402300800000", "99999999999999999999", "１２", "").forEach { k ->
                withClue(k) {
                    BusinessListCursorCodec.decode(raw(k.toByteArray(), 'C', 'D')).shouldBeNull()
                    BusinessListCursorCodec.decode(raw(k.toByteArray(), 'U', 'A')).shouldBeNull()
                }
            }
            BusinessListCursorCodec.decode(raw("가나".toByteArray(), 'C', 'D')).shouldBeNull()
            // 숫자 문자열은 상호로도 유효(문자 규칙만) — 상호 정렬이면 상호 값으로 해석된다(정렬 조각이 해석을 정한다).
            BusinessListCursorCodec.decode(raw("123".toByteArray(), 'N', 'D'))!!.key shouldBe BusinessListCursor.Key.Name("123")
        }
    }
})

private fun BusinessListCursor?.shouldNotBeNullKey() {
    (this != null) shouldBe true
}
