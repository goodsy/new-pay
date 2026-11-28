package com.paycore.admin.approval

import com.paycore.admin.approval.application.BUSINESS_CHANGE_VIEW_ROLES
import com.paycore.admin.merchantops.application.BusinessPermissions
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * BIZ-CRIT-APPROVAL-001 S5 R-6(S4 재리뷰 R-1 후속): 승인 상세 전→후 조회 역할(approval `BUSINESS_CHANGE_VIEW_ROLES`)은 사업자 조회 역할(merchantops `BusinessPermissions.VIEW` —
 * 사용자 결정 D-BIZ-006 ①)과 같은 집합이어야 한다. approval main 코드는 merchantops.application을 참조하지 않아 값을 따로 두므로, 한쪽만 바뀌면 이 시험이 실패한다.
 */
class BusinessChangeViewRolesSpec : FunSpec({
    test("BUSINESS_CHANGE_VIEW_ROLES equals BusinessPermissions.VIEW (OPERATOR·APPROVER)") {
        BUSINESS_CHANGE_VIEW_ROLES shouldBe BusinessPermissions.VIEW
        BUSINESS_CHANGE_VIEW_ROLES shouldBe setOf("OPERATOR", "APPROVER")
    }
})
