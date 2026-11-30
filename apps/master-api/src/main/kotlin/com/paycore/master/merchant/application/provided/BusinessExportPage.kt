package com.paycore.master.merchant.application.provided

import java.time.Instant

/**
 * 내보내기 읽기 결과(BIZ-GUIDE-ALIGN-001 §6.2): [more] = 조건에 맞는 행이 `limit`보다 많음. **[more]이면 [items]는 비어 있다**(MASTER는 초과 사실만 알린다 — 부분 파일 없음, E-2).
 * [evaluatedAt]은 읽기와 칸 계산에 쓴 판정 시각(ms)이다. ADMIN 감사가 이 값을 남긴다.
 */
data class BusinessExportPage(val items: List<BusinessExportItem>, val more: Boolean, val evaluatedAt: Instant) {
    init {
        require(!more || items.isEmpty()) { "an over-limit export carries no items" }
    }
}

/**
 * 내보내기 항목(§6.2 — 내보내기 전용 9키, 데이터 최소화 MINOR-B4): 상호 원문(E-3), 번호 [registrationNumberMasked] = `123-45-*****`(`BusinessRegistrationNumber.exportMasked`),
 * 대표자 [representativeNameMasked] = `BusinessPiiMask.name`(현재 첫 순서 대표자 — 없으면 null). **원문 번호·대표자 원문·내부 키·영업 담당자 키는 없다**(MASTER에서 가린다 — 제안 BR-BIZ-460).
 * 행별 키·digest는 싣지 않는다(D-GOV-035 — 내보내기 감사는 파일 키를 기록하지 않는다).
 */
data class BusinessExportItem(
    val businessName: String,
    val registrationNumberMasked: String,
    val representativeNameMasked: String?,
    val businessType: String?,
    val registrationStatus: String,
    val contractSummary: BusinessContractSummary,
    val merchantCount: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    init {
        require(MASKED_NUMBER.matches(registrationNumberMasked)) { "registrationNumberMasked must be the export mask" }
        require(merchantCount >= 0) { "merchantCount must not be negative" }
    }

    /** 로그·예외에 상호를 남기지 않는다(L-3 — 개인사업자 상호에 이름이 있을 수 있다). 마스크 값은 그대로. */
    override fun toString(): String =
        "BusinessExportItem(businessName=***, registrationNumberMasked=$registrationNumberMasked, representativeNameMasked=$representativeNameMasked, " +
            "businessType=$businessType, registrationStatus=$registrationStatus, contractSummary=$contractSummary, merchantCount=$merchantCount, createdAt=$createdAt, updatedAt=$updatedAt)"

    private companion object {
        val MASKED_NUMBER = Regex("^[0-9]{3}-[0-9]{2}-\\*{5}$")
    }
}
