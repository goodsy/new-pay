package com.paycore.admin.merchantops.application.required

/**
 * 내려받기 설정(`paycore.admin.merchant-ops.business-export` — Demo 값, 운영값 아님, LIVE Gate).
 * [maxRows]는 한 파일의 행 상한(1..1,000), [perMinute]는 actor별 분당 내려받기 횟수(1..60)다.
 */
interface BusinessExportLimits {
    val maxRows: Int
    val perMinute: Int
}
