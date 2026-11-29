package com.paycore.archfixture.mcodeguard

import com.paycore.payment.entitlement.adapter.persistence.JpaEntitlementHeadEntity

/** MerchantCodeGuardArchitectureSpec 위반 fixture(시험 전용): JPA Entity의 코드 열을 Store 밖에서 바꾸는 옆문(T-23). */
@Suppress("unused")
class SideDoorEntityCodeWriter {
    fun overwrite(row: JpaEntitlementHeadEntity) {
        row.merchantCode = "sidedoor01"
    }
}
