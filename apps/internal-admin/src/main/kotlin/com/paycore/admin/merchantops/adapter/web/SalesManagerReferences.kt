package com.paycore.admin.merchantops.adapter.web

import jakarta.servlet.http.HttpSession
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import java.time.Clock

/**
 * 영업 담당자 **불투명 참조**(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, D-GOV-024 방식 [구현 관례]): 공용 [OperatorReferenceTable] 규칙(무작위 참조 `smg_` + 22자·세션 대응표·TTL 30분).
 * 계약 담당자와 다른 세션 속성이고, B4 리뷰 MINOR-2(Coordinator 결정)로 **쓰임새([Purpose])마다 대응표가 따로**다 — 같은 상세 화면의 임시저장 폼(등록 완료용)과 '등록·영업 담당자'
 * 묶음(배정용)이 목록을 각각 받아도 서로의 참조를 무효화하지 않는다(결과 불명 재전송이 NOT_ALLOWED에 막히지 않게). 한 쓰임새의 참조는 다른 쓰임새로 풀리지 않는다.
 * 같은 쓰임새의 새 목록은 그 쓰임새의 옛 참조만 무효화한다(D-GOV-024 의미 유지). 계정 키는 응답·DOM에 없다.
 */
@Component
class SalesManagerReferences(clock: Clock) {

    @Autowired
    constructor() : this(Clock.systemUTC())

    /**
     * 참조 쓰임새: [REGISTRATION] = 사업자 등록(REGISTERED 생성)·등록 완료 본문 `salesManagerRef`, [ASSIGN] = 영업 담당자 지정·변경 명령 `managerRef`,
     * [LIST_FILTER] = 사업자 목록 '영업 담당자' 검색 조건(BIZ-GUIDE-ALIGN-001 §4.3 — 제안 BR-BIZ-448, 별도 대응표라 등록 폼의 참조를 무효화하지 않는다).
     */
    enum class Purpose(val attribute: String) {
        REGISTRATION("paycore.merchantops.salesManagerRefs.registration"),
        ASSIGN("paycore.merchantops.salesManagerRefs.assign"),
        LIST_FILTER("paycore.merchantops.salesManagerRefs.listFilter"),
    }

    private val tables: Map<Purpose, OperatorReferenceTable> = Purpose.entries.associateWith { OperatorReferenceTable(clock, it.attribute, PREFIX) }

    /** [purpose] 대응표에 [actorIds] 순서대로 새 참조를 발급한다(그 쓰임새의 옛 참조만 무효). */
    fun issue(session: HttpSession, purpose: Purpose, actorIds: List<String>): List<String> = tables.getValue(purpose).issue(session, actorIds)

    /** [purpose] 대응표에서만 푼다(다른 쓰임새·계약 담당자 참조·만료·옛 목록 → null). */
    fun resolve(session: HttpSession?, purpose: Purpose, reference: String): String? = tables.getValue(purpose).resolve(session, reference)

    companion object {
        private const val PREFIX = "smg_"
        val REF = Regex("^smg_[A-Za-z0-9_-]{22}$")
    }
}
