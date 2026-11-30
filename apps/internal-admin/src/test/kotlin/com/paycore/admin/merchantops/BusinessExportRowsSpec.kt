package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.application.BusinessExportLabels
import com.paycore.admin.merchantops.application.BusinessExportRows
import com.paycore.admin.merchantops.application.BusinessListProjection
import com.paycore.admin.merchantops.application.SpreadsheetCellText
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import java.io.File
import java.security.MessageDigest
import java.util.HexFormat

/**
 * BIZ-GUIDE-ALIGN-001 S4(명세 rev 0.3b §6.5 — ADMIN 순수 함수, POI 무관):
 * - **T4-03** 수식 주입 방어(`=`·`+`·`-`·`@`·탭·CR·전각 4자 시작 → `'` 접두, 중간 문자·숫자/한글 시작·빈 문자열 그대로), MASTER 마스크 값을 조회자 역할과 무관하게 그대로 씀.
 * - **T4-08 일부(마스크 모양 — rev 0.3b NIT-R2 경계)**: 번호 `^[0-9]{3}-[0-9]{2}-\*{5}$`, 대표자 첫 code point(`*` 허용) + `*` 1~49. 원문처럼 보이는 값 거절(fail-closed).
 *   정확 키 집합·`more`·상한 검사는 MASTER 응답 모양(S4-3 — `BUSINESS_EXPORT` 정확 키 고정은 Q-GUIDE-18 답 뒤).
 * - **T4-16** 표기 복제 목록 SHA-256 = 화면 시험(`businessExportLabels.test.ts`)과 같은 상수, 모르는 열거 값 → 거절(빈 칸 아님). 머리글 = 화면 `SEARCH_COLUMNS`에서 '상세' 제외.
 * 기대값은 명세 리터럴(구현 상수와 독립). 값은 시험 값이다.
 */
class BusinessExportRowsSpec : BehaviorSpec({

    fun sha256(text: String) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)))
    fun item(
        number: Any? = "123-45-*****", name: Any? = "DEMO 상호", representative: Any? = "홍**", type: Any? = "INDIVIDUAL", status: Any? = "REGISTERED",
        summary: Any? = mapOf("kind" to "INTAKE", "status" to "CONSULTING"), merchants: Any? = 3, created: Any? = "2026-11-29T15:00:00.000Z", updated: Any? = "2026-11-30T01:02:03.456Z",
    ): Map<String, Any?> = linkedMapOf(
        "businessName" to name, "registrationNumberMasked" to number, "representativeNameMasked" to representative, "businessType" to type,
        "registrationStatus" to status, "contractSummary" to summary, "merchantCount" to merchants, "createdAt" to created, "updatedAt" to updated,
    )

    Given("T4-03 formula injection guard (every string cell)") {
        Then("values starting with = + - @ TAB CR or the full-width ＝＋－＠ get a leading apostrophe") {
            listOf("=1+1", "+82", "-3", "@SUM(A1)", "\tx", "\rx", "＝1", "＋1", "－1", "＠x", "=").forEach { v ->
                withClue(v) { SpreadsheetCellText.guard(v) shouldBe "'$v" }
            }
        }
        Then("the same characters in the middle, digit/Korean starts, an apostrophe start and the empty string stay as they are") {
            listOf("a=1", "상호+1", "123-45-*****", "홍**", "2026-11-30 10:00:00", "", "'=x", " =x", "\n=x").forEach { v ->
                withClue(v) { SpreadsheetCellText.guard(v) shouldBe v }
            }
        }
        Then("the row keeps the MASTER masks whatever the viewer role (no raw value comes back for OPERATOR or APPROVER)") {
            val row = BusinessExportRows.row(item())
            row.registrationNumberMasked shouldBe "123-45-*****"
            row.representativeNameMasked shouldBe "홍**"
            // 목록 화면은 OPERATOR·APPROVER에게 원문(BR-BIZ-401)이지만 파일 행 변환에는 역할 입력이 없다 — MASTER 마스크를 그대로 쓴다.
            BusinessListProjection.view(setOf("OPERATOR")) shouldBe BusinessListProjection.RAW
            row.toString() shouldNotContain "DEMO 상호"
        }
    }

    Given("T4-08 (part) mask shape boundaries — NIT-R2") {
        Then("number: only ^[0-9]{3}-[0-9]{2}-\\*{5}$") {
            listOf("1234567891", "123-45-67891", "123456****", "123-45-****", "123-45-******", "12-345-*****", "１２３-45-*****").forEach { v ->
                withClue(v) { shouldThrow<BusinessExportRows.Rejected> { BusinessExportRows.row(item(number = v)) }.key shouldBe "registrationNumberMasked" }
            }
        }
        Then("representative: ** (name '*'), ***** (name '*가나다라'), a 4-byte first letter + *, and 50 code points pass; null → empty cell") {
            listOf("**", "*****", "홍*", "😀*", "홍" + "*".repeat(49)).forEach { v -> withClue(v) { BusinessExportRows.row(item(representative = v)).representativeNameMasked shouldBe v } }
            BusinessExportRows.row(item(representative = null)).representativeNameMasked shouldBe ""
        }
        Then("representative: '*' alone (empty name only), *김, 김*김, 홍길동 (raw), 51 code points, a control first char, a lone surrogate, a non-string are rejected") {
            listOf("*", "*김", "김*김", "홍길동", "홍" + "*".repeat(50), "\u0001*", "\uD83D*", "").forEach { v ->
                withClue(v) { shouldThrow<BusinessExportRows.Rejected> { BusinessExportRows.row(item(representative = v)) }.key shouldBe "representativeNameMasked" }
            }
            shouldThrow<BusinessExportRows.Rejected> { BusinessExportRows.row(item(representative = 1)) }
        }
    }

    Given("T4-16 labels replicate the screen and unknown values fail closed") {
        Then("the serialized label list hashes to the constant shared with the screen test") {
            sha256(BusinessExportLabels.serialized()) shouldBe EXPORT_LABELS_SHA256
            BusinessExportLabels.serialized().endsWith("\n") shouldBe false
        }
        Then("columns are rendered with the screen labels and KST yyyy-MM-dd HH:mm:ss; merchantCount stays a number") {
            val row = BusinessExportRows.row(item())
            row.businessType shouldBe "개인"
            row.registrationStatus shouldBe "등록 완료"
            row.contractStatus shouldBe "상담 중"
            row.createdAt shouldBe "2026-11-30 00:00:00"
            row.updatedAt shouldBe "2026-11-30 10:02:03"
            row.merchantCount shouldBe 3L
            BusinessExportRows.row(item(type = null)).businessType shouldBe "미입력"
            BusinessExportRows.row(item(summary = mapOf("kind" to "CONTRACT", "status" to "SUSPENDED"))).contractStatus shouldBe "정지"
            BusinessExportRows.row(item(summary = mapOf("kind" to "NONE", "status" to null))).contractStatus shouldBe "없음"
            BusinessExportRows.row(item(merchants = 3_000_000_000L)).merchantCount shouldBe 3_000_000_000L
        }
        Then("unknown enum values, a malformed summary, a bad time, a missing value or a negative count are rejected (no empty cell)") {
            listOf(
                item(type = "FOREIGN") to "businessType", item(status = "DELETED") to "registrationStatus", item(status = null) to "registrationStatus",
                item(summary = mapOf("kind" to "CONTRACT", "status" to "APPROVED")) to "contractSummary", item(summary = mapOf("kind" to "INTAKE", "status" to "ACTIVE")) to "contractSummary",
                item(summary = mapOf("kind" to "NONE", "status" to "ACTIVE")) to "contractSummary", item(summary = mapOf("kind" to "OTHER", "status" to null)) to "contractSummary",
                item(summary = "NONE") to "contractSummary", item(created = "2026-11-30") to "createdAt", item(updated = null) to "updatedAt", item(name = null) to "businessName",
                item(merchants = -1) to "merchantCount", item(merchants = "3") to "merchantCount", item(merchants = 1.5) to "merchantCount",
            ).forEach { (bad, key) -> withClue(key) { shouldThrow<BusinessExportRows.Rejected> { BusinessExportRows.row(bad) }.key shouldBe key } }
            // 거절 예외에는 값이 없다(키 이름만).
            shouldThrow<BusinessExportRows.Rejected> { BusinessExportRows.row(item(type = "SECRET-VALUE")) }.message!! shouldNotContain "SECRET-VALUE"
        }
        Then("the header is the screen SEARCH_COLUMNS without '상세' (same order)") {
            val screen = File("frontend/src/screens/BusinessesScreen.tsx").readText(Charsets.UTF_8)
            val columns = Regex("const SEARCH_COLUMNS = \\[([^\\]]*)\\]").find(screen)!!.groupValues[1].split(',').map { it.trim().trim('\'') }
            BusinessExportRows.HEADER shouldBe columns.filter { it != "상세" }
            BusinessExportRows.HEADER shouldBe listOf("사업자등록번호", "상호", "대표자", "사업체 구분", "등록 상태", "계약 상태", "가맹점 수", "최초 저장일", "수정일")
        }
    }
}) {
    companion object {
        /** 화면 `frontend/src/lib/businessExportLabels.test.ts`와 같은 값(한쪽만 바꾸면 RED). */
        // 기대값 변경(2026-11-30 사용자 요청 — 접수 상태 표기에서 '계약 진행 · ' 접두 제거, BR-BIZ-467에 따라 화면과 함께 바꿈): 새 상수.
        const val EXPORT_LABELS_SHA256 = "e33e391cf476a1f7cbcf1a5e857dc82bc542b8c05bfb2639b9a3654b42cd2904"
    }
}
