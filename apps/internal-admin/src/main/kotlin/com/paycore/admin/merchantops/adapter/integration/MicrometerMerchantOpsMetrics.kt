package com.paycore.admin.merchantops.adapter.integration

import com.paycore.admin.merchantops.application.required.BusinessExportMetrics
import com.paycore.admin.merchantops.application.required.BusinessOpsMetrics
import com.paycore.admin.merchantops.application.required.MerchantOpsMetrics
import com.paycore.admin.merchantops.application.required.MerchantTargetLabelMetrics
import io.micrometer.core.instrument.DistributionSummary
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.stereotype.Component

/**
 * [MerchantOpsMetrics] Micrometer 구현: `paycore.admin.merchant_ops.rate_limited{kind}`(kind = LOOKUP·REGISTRATION_NUMBER·REGISTRATION — 값·actor 없음),
 * `…command{operation,result}`·`…command_unknown{operation}`(MERCHANT-OPS-002 §7).
 * [MerchantTargetLabelMetrics](MERCHANT-CODE-001 MC-3b): `paycore.admin.ops.merchant_target_labels{result}` — label 값은 고정 분류 6개뿐(그 밖 값은 거부 — 키·상호가 label로 새지 않게).
 */
@Component
class MicrometerMerchantOpsMetrics(private val registry: MeterRegistry) : MerchantOpsMetrics, MerchantTargetLabelMetrics, BusinessOpsMetrics, BusinessExportMetrics {
    /** BUSINESS-PROFILE-001 §11: 번호 조회 결과(고정 분류만 — 그 밖 값은 거부). */
    override fun lookup(result: String) {
        require(result in BUSINESS_LOOKUP_RESULTS) { "business lookup result class" }
        registry.counter(BUSINESS_LOOKUP, "result", result).increment()
    }

    /** BUSINESS-PROFILE-001 §7.2: ADMIN 복제 규칙 불일치 신호(operation = 고정 MASTER operation 이름). */
    override fun ruleDrift(operation: String) {
        require(operation in BUSINESS_OPERATIONS) { "business operation" }
        registry.counter(BUSINESS_RULE_DRIFT, "operation", operation).increment()
    }

    /** ADMIN-BIZ-UI-FB-001 B3 §3.7: 목록 원문 대표자 반환 수(label 없음 — 이름·ID·actor 없음). */
    override fun listRawNamesReturned(count: Int) {
        require(count >= 0) { "raw name count" }
        registry.counter(BUSINESS_LIST_RAW_NAMES).increment(count.toDouble())
    }

    override fun exported(result: String) {
        require(result in BUSINESS_EXPORT_RESULTS) { "business export result class" }
        registry.counter(BUSINESS_LIST_EXPORT, "result", result).increment()
    }

    override fun exportedRows(rows: Int) {
        require(rows >= 0) { "business export rows" }
        DistributionSummary.builder(BUSINESS_LIST_EXPORT_ROWS).register(registry).record(rows.toDouble())
    }

    override fun rateLimited(kind: String) {
        registry.counter(RATE_LIMITED, "kind", kind).increment()
    }

    override fun command(operation: String, result: String) {
        registry.counter(COMMAND, "operation", operation, "result", result).increment()
    }

    override fun commandUnknown(operation: String) {
        registry.counter(COMMAND_UNKNOWN, "operation", operation).increment()
    }

    /** BIZ-GUIDE-ALIGN-001 §3.1: 번호 정규화 횟수(path 고정 3값만 — 그 밖 값은 거부, 값·길이 label 없음). */
    override fun registrationNumberNormalized(path: String) {
        require(path in NORMALIZED_PATHS) { "registration number normalization path" }
        registry.counter(REGISTRATION_NUMBER_NORMALIZED, "path", path).increment()
    }

    override fun targetLabels(result: String) {
        require(result in TARGET_LABEL_RESULTS) { "target label result class" }
        registry.counter(TARGET_LABELS, "result", result).increment()
    }

    companion object {
        const val RATE_LIMITED = "paycore.admin.merchant_ops.rate_limited"
        const val COMMAND = "paycore.admin.merchant_ops.command"
        const val COMMAND_UNKNOWN = "paycore.admin.merchant_ops.command_unknown"
        const val TARGET_LABELS = "paycore.admin.ops.merchant_target_labels"
        const val BUSINESS_LOOKUP = "paycore.admin.merchant_ops.business_lookup"
        const val BUSINESS_RULE_DRIFT = "paycore.admin.merchant_ops.business_rule_drift"
        const val BUSINESS_LIST_RAW_NAMES = "paycore.admin.ops.business_list_raw_names_returned"
        const val BUSINESS_LIST_EXPORT = "paycore.admin.ops.business_list_export"
        const val BUSINESS_LIST_EXPORT_ROWS = "paycore.admin.ops.business_list_export_rows"
        val BUSINESS_EXPORT_RESULTS = setOf("OK", "FORBIDDEN_FRONT", "FORBIDDEN", "INVALID_INPUT", "RATE_LIMITED", "LIMIT_EXCEEDED", "UNAVAILABLE", "AUDIT_UNAVAILABLE")
        const val REGISTRATION_NUMBER_NORMALIZED = "paycore.admin.ops.registration_number_normalized"
        val NORMALIZED_PATHS = setOf("create", "lookup", "merchant_search")
        val BUSINESS_LOOKUP_RESULTS = setOf("FORBIDDEN_FRONT", "FORBIDDEN", "INVALID_INPUT", "RATE_LIMITED", "OK", "UNAVAILABLE", "AUDIT_UNAVAILABLE")
        // MERCHANT-FLOW-001 FLOW-2b: 계약 접수 건 명령 3개(MASTER operation 이름 — ContractIntakeOperation.masterOperation).
        val BUSINESS_OPERATIONS = setOf(
            "CreateBusiness", "UpdateBusiness", "CompleteBusinessRegistration", "OpenContractIntake", "MoveContractIntake", "CompleteContractIntake",
        )

        /** 허용 분류. SKIPPED: 이 API는 0개 요청이 400이라 내보내지 않음(TXN-LIST-ENRICH-001 분류 집합과 맞추려고 남겨 둔다). */
        val TARGET_LABEL_RESULTS = setOf("OK", "SKIPPED", "BUSY", "UNAVAILABLE", "UNREADABLE", "RATE_LIMITED")
    }
}
