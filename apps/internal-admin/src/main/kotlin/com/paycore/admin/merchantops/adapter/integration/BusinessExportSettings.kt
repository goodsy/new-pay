package com.paycore.admin.merchantops.adapter.integration

import com.paycore.admin.merchantops.application.required.BusinessExportLimits
import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * 사업자 목록 내려받기 설정(`paycore.admin.merchant-ops.business-export` — Demo 값, 운영값 아님, LIVE Gate). 기본값이 없어 키가 빠지거나 범위 밖이면 기동이 실패한다.
 *
 * - [maxRows]: 한 파일 행 상한 1..1,000(MASTER `BusinessExportFilter.MAX_LIMIT`). Demo 1,000.
 * - [perMinute]: actor별 분당 내려받기 1..60. Demo 3.
 * - [readTimeout]: MASTER 내보내기 읽기 전용 timeout 1..60초. Demo 15초(MASTER 읽기 예산 12초 + 1초보다 길다).
 */
@ConfigurationProperties(prefix = "paycore.admin.merchant-ops.business-export")
class BusinessExportSettings(maxRows: Int?, perMinute: Int?, readTimeout: Duration?) : BusinessExportLimits {
    override val maxRows: Int = requireNotNull(maxRows) { "$PREFIX.max-rows is required" }
    override val perMinute: Int = requireNotNull(perMinute) { "$PREFIX.per-minute is required" }
    val readTimeout: Duration = requireNotNull(readTimeout) { "$PREFIX.read-timeout is required" }

    init {
        require(this.maxRows in 1..MAX_ROWS) { "$PREFIX.max-rows 1..$MAX_ROWS" }
        require(this.perMinute in 1..MAX_PER_MINUTE) { "$PREFIX.per-minute 1..$MAX_PER_MINUTE" }
        require(this.readTimeout in MIN_READ_TIMEOUT..MAX_READ_TIMEOUT) { "$PREFIX.read-timeout 1s..60s" }
    }

    override fun toString(): String = "BusinessExportSettings(maxRows=$maxRows, perMinute=$perMinute, readTimeout=$readTimeout)"

    companion object {
        const val MAX_ROWS = 1_000
        const val MAX_PER_MINUTE = 60
        private const val PREFIX = "paycore.admin.merchant-ops.business-export"
        private val MIN_READ_TIMEOUT: Duration = Duration.ofSeconds(1)
        private val MAX_READ_TIMEOUT: Duration = Duration.ofSeconds(60)
    }
}
