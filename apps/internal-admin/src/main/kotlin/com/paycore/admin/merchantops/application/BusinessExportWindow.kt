package com.paycore.admin.merchantops.application

import com.paycore.admin.merchantops.application.required.BusinessExportLimits
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component

/** 내려받기 전용 actor별 분 단위 창(인스턴스 메모리 — 다중 인스턴스 합산은 LIVE Gate). 사업자 조회 창과 별개다. */
@Component
class BusinessExportWindow internal constructor(limits: BusinessExportLimits, clock: () -> Long) {

    @Autowired
    constructor(limits: BusinessExportLimits) : this(limits, System::currentTimeMillis)

    private val windows = ActorMinuteWindows({ limits.perMinute }, clock)

    /** 1회 사용(환불 없음). 남은 횟수가 없으면 false. */
    fun admit(actorId: String): Boolean = windows.tryReserve(actorId) != null
}
