package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.SalesManagerReferenceFormat
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.SalesManagerRef

/**
 * 영업 담당자 참조의 application 관문(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5·§4.11, BR-BIZ-426 — 행위자 종류 판단은 application, domain은 이름을 모른다):
 * - 받는 참조: ADMIN 정규형 `admin:adm_<ULID>`([ADMIN_ACCOUNT] — 관리 채널 parser가 받는 유일한 형식) 또는 Demo seed 표시 [DEMO_SEED](Demo seed 경로만). 다른 `system:*`·옛 형식은 결함.
 * - **이중 방어**: Demo seed 표시는 요청 행위자도 정확히 Demo seed일 때만 쓸 수 있다(관리 채널은 parser가 먼저 400 FORMAT으로 막는다).
 * 위반은 업무 거절이 아니라 결함([IllegalArgumentException] — 실행기 TX 전체 rollback, `admin_request` 0행, 관리 채널은 503).
 */
object BusinessSalesManagerRefs {
    const val DEMO_SEED_VALUE = "system:demo-seed"
    val DEMO_SEED = SalesManagerRef(DEMO_SEED_VALUE)
    /** 관리 채널 형식(공개 경계 [SalesManagerReferenceFormat] — 리뷰 NIT-2). */
    val ADMIN_ACCOUNT: Regex get() = SalesManagerReferenceFormat.ADMIN_ACCOUNT

    fun requireWritable(manager: SalesManagerRef?, actor: ActorRef) {
        if (manager == null) return
        require(ADMIN_ACCOUNT.matches(manager.value) || manager == DEMO_SEED) { "the sales manager must be an ADMIN account reference or the Demo seed marker" }
        require(manager != DEMO_SEED || actor.value == DEMO_SEED_VALUE) { "the Demo seed sales manager is written only by the Demo seed" }
    }
}
