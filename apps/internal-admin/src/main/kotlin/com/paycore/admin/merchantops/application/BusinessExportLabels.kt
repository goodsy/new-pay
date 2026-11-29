package com.paycore.admin.merchantops.application

/**
 * 내보내기 파일 표기 대응표(BIZ-GUIDE-ALIGN-001 §6.5 — 제안 BR-BIZ-467): 화면 상수의 **ADMIN 복제 목록**. 화면 원본 = F/`lib/businessProfile.ts` `BUSINESS_TYPE_LABELS`·
 * `REGISTRATION_STATUS_LABELS`·`labelIn` 빈 값 '미입력', F/`lib/contractProgress.ts` `BUSINESS_CONTRACT_STATUS_LABELS`·`CONTRACT_STATUS_LABELS`·`intakeProgressLabel`('계약 진행 · …')·
 * `contractSummaryLabel` '없음'. [serialized]의 SHA-256을 ADMIN 시험과 화면 시험이 **같은 상수**로 대조한다(한쪽만 바뀌면 RED — §3.2 체크섬 벡터 선례). 모르는 값은 표기하지 않는다(호출자가 파일 실패).
 */
object BusinessExportLabels {
    val BUSINESS_TYPE: Map<String, String> = linkedMapOf("INDIVIDUAL" to "개인", "CORPORATION" to "법인")
    const val BUSINESS_TYPE_EMPTY = "미입력"
    val REGISTRATION_STATUS: Map<String, String> = linkedMapOf("DRAFT" to "임시저장", "REGISTERED" to "등록 완료", "INACTIVE" to "사용중지")
    val CONTRACT_STATUS: Map<String, String> =
        linkedMapOf("NOT_YET_EFFECTIVE" to "효력 전", "ACTIVE" to "유효", "SUSPENDED" to "정지", "TERMINATED" to "해지", "EXPIRED" to "만료")
    val INTAKE_STATUS: Map<String, String> = linkedMapOf("CONSULTING" to "상담 중", "DOCUMENT_RECEIVED" to "계약서 접수", "COMPLETED" to "계약 완료", "REJECTED" to "계약 불가")
    const val CONTRACT_PROGRESS_PREFIX = "계약 진행"
    const val CONTRACT_NONE = "없음"

    fun intakeProgress(label: String): String = "$CONTRACT_PROGRESS_PREFIX · $label"

    /**
     * 대조용 직렬화(고정 순서, `\n` 이음, 끝 줄바꿈 없음, UTF-8): `type|<code>|<표기>`…, `type|-|미입력`, `registration|…`, `contract|…`, `intake|<code>|계약 진행 · <표기>`…, `none|-|없음`.
     */
    fun serialized(): String = buildList {
        BUSINESS_TYPE.forEach { (k, v) -> add("type|$k|$v") }
        add("type|-|$BUSINESS_TYPE_EMPTY")
        REGISTRATION_STATUS.forEach { (k, v) -> add("registration|$k|$v") }
        CONTRACT_STATUS.forEach { (k, v) -> add("contract|$k|$v") }
        INTAKE_STATUS.forEach { (k, v) -> add("intake|$k|${intakeProgress(v)}") }
        add("none|-|$CONTRACT_NONE")
    }.joinToString("\n")
}
