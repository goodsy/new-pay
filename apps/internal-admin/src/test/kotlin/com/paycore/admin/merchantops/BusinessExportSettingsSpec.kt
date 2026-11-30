package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.adapter.integration.BusinessExportSettings
import com.paycore.admin.merchantops.adapter.integration.BusinessOpsSettings
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.core.io.FileSystemResource
import java.io.File
import java.time.Duration

/**
 * BIZ-GUIDE-ALIGN-001 §6.2·§6.3 내려받기 설정의 기동 검사(실제 Spring 바인딩): 키가 없거나 범위 밖이면 기동 실패, Demo 값(1,000행·3회·15초)은 기동된다.
 * 사업자 조회 설정은 같은 접두어의 `business-export` 블록을 무시한다.
 */
class BusinessExportSettingsSpec : BehaviorSpec({

    val prefix = "paycore.admin.merchant-ops.business-export"
    val demo = arrayOf("$prefix.max-rows=1000", "$prefix.per-minute=3", "$prefix.read-timeout=15s", "paycore.admin.merchant-ops.business-reads-per-minute=30")
    fun runner() = ApplicationContextRunner().withUserConfiguration(BusinessExportSettingsTestConfiguration::class.java)
    fun failure(vararg properties: String): String? {
        var messages: String? = null
        runner().withPropertyValues(*properties).run { context ->
            messages = context.startupFailure?.let { f -> generateSequence<Throwable>(f) { it.cause }.joinToString(" | ") { it.message.orEmpty() } }
        }
        return messages
    }
    fun without(key: String) = demo.filterNot { it.startsWith("$prefix.$key=") }.toTypedArray()
    fun with(key: String, value: String) = (without(key) + "$prefix.$key=$value")

    Given("the business-export block through real Spring binding") {
        Then("each missing key fails startup naming the key") {
            listOf("max-rows", "per-minute", "read-timeout").forEach { key ->
                withClue(key) {
                    val messages = failure(*without(key))
                    messages shouldNotBe null
                    messages!! shouldContain "$prefix.$key is required"
                }
            }
        }
        Then("out-of-range values fail startup naming the range") {
            listOf("0", "1001").forEach { failure(*with("max-rows", it))!! shouldContain "$prefix.max-rows 1..1000" }
            listOf("0", "61").forEach { failure(*with("per-minute", it))!! shouldContain "$prefix.per-minute 1..60" }
            listOf("999ms", "61s").forEach { failure(*with("read-timeout", it))!! shouldContain "$prefix.read-timeout 1s..60s" }
        }
        Then("control: the Demo values start and bind; the business read setting ignores the export block") {
            runner().withPropertyValues(*demo).run { context ->
                context.startupFailure shouldBe null
                context.getBean(BusinessExportSettings::class.java).let { listOf(it.maxRows, it.perMinute, it.readTimeout) } shouldBe listOf(1000, 3, Duration.ofSeconds(15))
                context.getBean(BusinessOpsSettings::class.java).businessReadsPerMinute shouldBe 30
            }
        }
        Then("the main application.yml carries the Demo values (read timeout 15s — longer than the MASTER read budget 12s + 1s)") {
            val main = File(System.getProperty("user.dir")).resolve("src/main/resources/application.yml")
            val source = YamlPropertySourceLoader().load("main", FileSystemResource(main)).single()
            listOf("max-rows" to 1000, "per-minute" to 3, "read-timeout" to "15s").forEach { (key, value) -> withClue(key) { source.getProperty("$prefix.$key") shouldBe value } }
        }
    }
})

/** @TestConfiguration — 앱 컴포넌트 스캔에서 빠진다. */
@TestConfiguration(proxyBeanMethods = false)
@EnableConfigurationProperties(BusinessExportSettings::class, BusinessOpsSettings::class)
class BusinessExportSettingsTestConfiguration
