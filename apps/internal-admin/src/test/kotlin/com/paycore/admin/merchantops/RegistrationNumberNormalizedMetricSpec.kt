package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.adapter.integration.MicrometerMerchantOpsMetrics
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.micrometer.core.instrument.simple.SimpleMeterRegistry

/**
 * BIZ-GUIDE-ALIGN-001 §3.1(리뷰 MINOR-4): 번호 정규화 지표 `paycore.admin.ops.registration_number_normalized{path}` — 고정 3경로만 세고(label 키는 path 하나, 값·길이 없음),
 * 그 밖 path는 거부한다(번호·입력이 label로 새지 않게).
 */
class RegistrationNumberNormalizedMetricSpec : FunSpec({

    test("the three allowed paths increment their own counter; any other path is rejected without registering a meter") {
        val registry = SimpleMeterRegistry()
        val metrics = MicrometerMerchantOpsMetrics(registry)
        metrics.registrationNumberNormalized("create")
        metrics.registrationNumberNormalized("lookup")
        metrics.registrationNumberNormalized("lookup")
        metrics.registrationNumberNormalized("merchant_search")
        listOf("other", "", "CREATE", "1234567891").forEach { path -> shouldThrow<IllegalArgumentException> { metrics.registrationNumberNormalized(path) } }
        val meters = registry.meters.filter { it.id.name == "paycore.admin.ops.registration_number_normalized" }
        meters.associate { m -> m.id.getTag("path") to (m as io.micrometer.core.instrument.Counter).count() } shouldBe
            mapOf("create" to 1.0, "lookup" to 2.0, "merchant_search" to 1.0)
        meters.map { m -> m.id.tags.map { it.key } }.toSet() shouldBe setOf(listOf("path"))
    }
})
