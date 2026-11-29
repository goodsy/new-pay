package com.paycore.admin.merchantops.adapter.web

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration

/**
 * 계약 담당자 **불투명 참조**(MERCHANT-FLOW-001 FLOW-2d — D-GOV-024 Q-FLOW-40 사용자 결정: 세션에 묶인 무작위 참조, 목록 응답마다 발급, 서버 세션 대응표, 세션 종료 시 무효).
 * 규칙은 공용 [OperatorReferenceTable](ADMIN-BIZ-UI-FB-001 B4에서 일반화 — 동작 불변): 참조 `mgr_` + 22자, 세션 속성 [ATTRIBUTE] 하나, TTL 30분, 새 목록이 이 대응표만 바꾼다
 * (영업 담당자 대응표 [SalesManagerReferences]와 속성이 달라 서로 무효화하지 않는다).
 */
@Component
class ContractManagerReferences(clock: Clock) : OperatorReferenceTable(clock, ATTRIBUTE, PREFIX) {

    @Autowired
    constructor() : this(Clock.systemUTC())

    companion object {
        const val ATTRIBUTE = "paycore.merchantops.contractManagerRefs"
        private const val PREFIX = "mgr_"
        const val MAX_ENTRIES = OperatorReferenceTable.MAX_ENTRIES
        val TTL: Duration = OperatorReferenceTable.TTL
        val REF = Regex("^mgr_[A-Za-z0-9_-]{22}$")
    }
}
