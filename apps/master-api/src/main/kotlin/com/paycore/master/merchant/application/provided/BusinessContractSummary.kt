package com.paycore.master.merchant.application.provided

import com.paycore.master.merchant.domain.BusinessContract
import com.paycore.master.merchant.domain.ContractIntakeStatus
import java.time.Instant

/**
 * ADMIN-BIZ-UI-FB-001 B2(사용자 Demo 검토 2026-11-29): 사업자 목록 '계약 상태' 칸 — **표시용**(판정 아님 — 새 가맹점 등록 관문은 등록 명령의 잠금 뒤 판정이 최종, §4B.8).
 * - [Kind.CONTRACT]: 최신 사업자 계약(계약 순번 최대)이 있으면 그 계약의 상태 — 판정 시각(MASTER 시계, ms)에 Domain [BusinessContract.statusAt]이 계산한 값
 *   (`NOT_YET_EFFECTIVE`·`ACTIVE`·`SUSPENDED`·`TERMINATED`·`EXPIRED`). 상태는 저장 열이 없다(§4B.4). 칸 값은 Domain 계산, 검색 조건은 같은 판정의 SQL
 *   (대조 시험 고정 — BIZ-GUIDE-ALIGN-001 §4.4, [BusinessListContractStatus]).
 * - [Kind.INTAKE]: 사업자 계약이 없으면 최신 계약 접수 건(접수 순번 최대)의 상태(`CONSULTING`·`DOCUMENT_RECEIVED`·`COMPLETED`·`REJECTED` — BR-BIZ-338, '계약 승인'이라 부르지 않는다 — D-GOV-008 ⑥).
 * - [Kind.NONE]: 둘 다 없음(`status` = null).
 * 계약이 있으면(해지·만료 포함) 그 뒤 열린 접수 건보다 계약 상태를 보인다(접수 진행은 상세 '계약 진행' 섹션).
 */
data class BusinessContractSummary(val kind: Kind, val status: String?) {
    enum class Kind { CONTRACT, INTAKE, NONE }

    init {
        require((kind == Kind.NONE) == (status == null)) { "only NONE has no status" }
    }

    companion object {
        val NONE = BusinessContractSummary(Kind.NONE, null)

        /** [latestContract]가 있으면 [at]의 Domain 계산 상태, 없으면 [latestIntake], 둘 다 없으면 [NONE]. */
        fun of(latestContract: BusinessContract?, latestIntake: ContractIntakeStatus?, at: Instant): BusinessContractSummary = when {
            latestContract != null -> BusinessContractSummary(Kind.CONTRACT, latestContract.statusAt(at).name)
            latestIntake != null -> BusinessContractSummary(Kind.INTAKE, latestIntake.name)
            else -> NONE
        }
    }
}
