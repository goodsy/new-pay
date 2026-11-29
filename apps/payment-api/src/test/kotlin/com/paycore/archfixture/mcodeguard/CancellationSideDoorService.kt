package com.paycore.archfixture.mcodeguard

import com.paycore.payment.payment.application.required.EntitlementHeadLockPort

/**
 * MerchantCodeGuardArchitectureSpec 위반 fixture(시험 전용): 취소 서비스가 권리 head 잠금(판정)에 의존하는 모양. 그러면 G-4 막힘(새 결제 생성 fail-closed) 동안
 * 취소도 막힐 수 있다 — `cancellationIndependentOfEntitlement`가 잡아야 한다(MCODE-SNAPSHOT-GUARD-001 T-21, BR-PAY-138 "취소는 계속").
 */
@Suppress("unused")
class CancellationSideDoorService(private val heads: EntitlementHeadLockPort) {
    fun cancel() = heads.toString()
}
