package com.paycore.admin.merchantops.application.provided

import java.time.Instant

/** 내려받기 결과. 오류 결과에는 조건·사유·행 값이 없다. */
sealed interface BusinessExportResult {
    /** xlsx 파일. [createdAt]은 파일 이름에 쓰는 생성 시각이다. */
    class File(val bytes: ByteArray, val createdAt: Instant, val rows: Int) : BusinessExportResult {
        override fun toString(): String = "File(bytes=${bytes.size}, createdAt=$createdAt, rows=$rows)"
    }

    data class InvalidInput(val fieldErrors: List<BusinessFieldError> = emptyList()) : BusinessExportResult

    data object Forbidden : BusinessExportResult

    /** [window]는 찬 창, [perMinute]는 그 창의 설정 값이다. */
    data class RateLimited(val window: Window, val perMinute: Int) : BusinessExportResult

    /** 조건에 맞는 행이 [maxRows]보다 많아 파일을 만들지 않았다. */
    data class TooLarge(val maxRows: Int) : BusinessExportResult

    data class Unavailable(val reason: String) : BusinessExportResult

    data object AuditUnavailable : BusinessExportResult

    enum class Window { EXPORT, BUSINESS_READ }
}
