package com.paycore.admin.merchantops.application.required

/**
 * 사업자 목록 xlsx 생성 Port(BIZ-GUIDE-ALIGN-001 §6.5 — 제안 BR-BIZ-464·466). Application은 POI 타입을 모른다: 입력 = 마스킹(MASTER)·표기(ADMIN `BusinessExportRows`)가 끝난 행,
 * 출력 = 파일 바이트(메모리 — 임시 파일·저장 없음). 구현은 모든 문자열 셀에 수식 주입 방어를 적용하고 수식 셀을 만들지 않는다. 실패는 예외(호출자가 503 `file=FAILED`).
 */
interface BusinessListWorkbookWriter {
    fun write(header: List<String>, rows: List<BusinessListWorkbookRow>): ByteArray
}

/**
 * 파일 한 행(목록 화면 칸 순서 — `BusinessesScreen.tsx` `SEARCH_COLUMNS`에서 '상세' 제외). [merchantCount]만 숫자 셀, 나머지는 문자열 셀. 값은 화면 표기 그대로(번호·대표자는 MASTER 마스크).
 * [toString]은 상호를 가린다(L-3 — 개인사업자 상호에 이름이 있을 수 있다).
 */
data class BusinessListWorkbookRow(
    val registrationNumberMasked: String,
    val businessName: String,
    val representativeNameMasked: String,
    val businessType: String,
    val registrationStatus: String,
    val contractStatus: String,
    val merchantCount: Long,
    val createdAt: String,
    val updatedAt: String,
) {
    /** 문자열 셀 값(열 순서 — 가맹점 수 자리 제외). */
    fun textCells(): List<String> = listOf(registrationNumberMasked, businessName, representativeNameMasked, businessType, registrationStatus, contractStatus)

    override fun toString(): String =
        "BusinessListWorkbookRow(registrationNumberMasked=$registrationNumberMasked, businessName=***, representativeNameMasked=$representativeNameMasked, " +
            "businessType=$businessType, registrationStatus=$registrationStatus, contractStatus=$contractStatus, merchantCount=$merchantCount, createdAt=$createdAt, updatedAt=$updatedAt)"
}
