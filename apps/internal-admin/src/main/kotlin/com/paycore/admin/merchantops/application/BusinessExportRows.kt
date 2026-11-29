package com.paycore.admin.merchantops.application

import com.paycore.admin.merchantops.application.required.BusinessListWorkbookRow
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * MASTER 내보내기 항목 → 파일 행 표기 변환(BIZ-GUIDE-ALIGN-001 §6.5 — 순수 함수, POI 무관). 마스킹은 MASTER가 끝냈다(§6.2 — 제안 BR-BIZ-460): 번호·대표자 값은 **모양만 다시 보고**
 * 그대로 쓴다(조회자 역할과 무관 — 파일은 모든 역할 마스킹, E-3). 구분·등록 상태·계약 상태는 [BusinessExportLabels](화면 표기 복제), 시각은 KST `yyyy-MM-dd HH:mm:ss`(화면 `formatKst`와 같은
 * 고정 +09:00). **모르는 열거 값·마스크 모양 위반·빠진 값 → [Rejected]**(값 없는 예외 — 호출자가 503 `file=FAILED`, 빈 칸으로 내보내지 않음 — fail-closed).
 */
object BusinessExportRows {
    /** 머리글 = 화면 `SEARCH_COLUMNS`에서 '상세' 제외(순서 그대로). */
    val HEADER: List<String> = listOf("사업자등록번호", "상호", "대표자", "사업체 구분", "등록 상태", "계약 상태", "가맹점 수", "최초 저장일", "수정일")

    /** 내보내기 번호 마스크 `123-45-*****`(MASTER `exportMasked`). 10자리 원문 등은 거절. */
    val MASKED_NUMBER = Regex("^[0-9]{3}-[0-9]{2}-\\*{5}$")

    /**
     * 대표자 마스크(MASTER `BusinessPiiMask.name`, rev 0.3b NIT-R2): 첫 code point(제어문자·짝 없는 서로게이트 아님 — `*`도 허용: 이름 첫 글자 `*`는 MASTER `PersonName`이 금지하지 않는다) +
     * `*` 1~49개(합 2~50 code point). 1 code point `*`(빈 이름에서만 나옴 — `PersonName` 금지)·둘째부터 `*` 아닌 값은 거절.
     */
    val MASKED_NAME = Regex("^[^\\p{Cc}\\p{Cs}]\\*{1,49}$")

    private val KST_TEXT: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withZone(ZoneOffset.ofHours(9))

    /** 값 없는 거절(어느 키인지만). */
    class Rejected(val key: String) : RuntimeException("business export item rejected: $key")

    fun row(item: Map<String, Any?>): BusinessListWorkbookRow {
        val number = text(item, "registrationNumberMasked").also { if (!MASKED_NUMBER.matches(it)) throw Rejected("registrationNumberMasked") }
        val representative = item["representativeNameMasked"]?.let { v ->
            (v as? String)?.takeIf { MASKED_NAME.matches(it) } ?: throw Rejected("representativeNameMasked")
        }
        val type = item["businessType"]?.let { label(BusinessExportLabels.BUSINESS_TYPE, it, "businessType") } ?: BusinessExportLabels.BUSINESS_TYPE_EMPTY
        val summary = item["contractSummary"] as? Map<*, *> ?: throw Rejected("contractSummary")
        val contract = when (summary["kind"]) {
            "CONTRACT" -> label(BusinessExportLabels.CONTRACT_STATUS, summary["status"], "contractSummary")
            "INTAKE" -> BusinessExportLabels.intakeProgress(label(BusinessExportLabels.INTAKE_STATUS, summary["status"], "contractSummary"))
            "NONE" -> BusinessExportLabels.CONTRACT_NONE.also { if (summary["status"] != null) throw Rejected("contractSummary") }
            else -> throw Rejected("contractSummary")
        }
        val merchantCount = when (val v = item["merchantCount"]) {
            is Int -> v.toLong()
            is Long -> v
            else -> throw Rejected("merchantCount")
        }.also { if (it < 0) throw Rejected("merchantCount") }
        return BusinessListWorkbookRow(
            registrationNumberMasked = number,
            businessName = text(item, "businessName"),
            representativeNameMasked = representative ?: "",
            businessType = type,
            registrationStatus = label(BusinessExportLabels.REGISTRATION_STATUS, item["registrationStatus"], "registrationStatus"),
            contractStatus = contract,
            merchantCount = merchantCount,
            createdAt = kst(item, "createdAt"),
            updatedAt = kst(item, "updatedAt"),
        )
    }

    private fun text(item: Map<String, Any?>, key: String): String = item[key] as? String ?: throw Rejected(key)

    private fun label(labels: Map<String, String>, code: Any?, key: String): String = labels[code as? String] ?: throw Rejected(key)

    private fun kst(item: Map<String, Any?>, key: String): String =
        runCatching { KST_TEXT.format(Instant.parse(text(item, key))) }.getOrElse { throw Rejected(key) }
}
