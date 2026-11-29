package com.paycore.archfixture.mcodeguard

import com.paycore.payment.entitlement.application.required.EntitlementProjectionStore
import com.paycore.payment.entitlement.domain.EntitlementHead
import java.time.Instant

/**
 * MerchantCodeGuardArchitectureSpec 위반 fixture(시험 전용 — 운영 classpath에 없음): Inbox 적용 규칙을 거치지 않고 head 코드를 정해 바로 쓰는 옆문
 * (운영자 직접 수정 경로의 모양 — MCODE-SNAPSHOT-GUARD-001 P-10·T-23). `copy`로 코드를 바꾸는 것과 `updateHead` 호출 둘 다 잡혀야 한다.
 */
@Suppress("unused")
class SideDoorHeadCodeWriter(private val store: EntitlementProjectionStore) {
    fun overwrite(head: EntitlementHead) {
        store.updateHead(head.copy(merchantCode = "sidedoor01"), Instant.EPOCH)
    }
}
