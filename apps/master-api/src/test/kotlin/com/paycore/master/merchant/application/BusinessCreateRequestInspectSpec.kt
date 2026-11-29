package com.paycore.master.merchant.application

import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.application.OnboardingFixture.key
import com.paycore.master.merchant.application.OnboardingFixture.request
import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.application.provided.CreateBusinessCommand
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessRegistrationNumber
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.TestRegistrationNumbers
import com.paycore.master.update
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.testcontainers.mysql.MySQLContainer
import java.sql.Connection

/**
 * BIZ-GUIDE-ALIGN-001 T1-18(§3.7 ② — r2 ⑦): 배포 전 점검 SQL ② MASTER `db/recovery/master/business-create-request-inspect.sql`(읽기 전용, runtime 계정으로 실행 — SELECT만)을
 * 고정 데이터로 단언한다. 입력 멱등키 목록(@keys) 순서대로 `CreateBusiness` `admin_request` 행 유무를 ROW_PRESENT(SUCCESS·REJECTED — 재전송 재생 가능) / NO_ROW(미도달·rollback)로 나눈다.
 * 다른 operation의 같은 키는 대상이 아니다. 공유 DB라 시험마다 새 키·번호.
 */
@MasterDbTest
class BusinessCreateRequestInspectSpec(
    private val businesses: BusinessProfileCommandUseCase,
    private val container: MySQLContainer,
) : BehaviorSpec({

    fun create(k: com.paycore.master.merchant.application.provided.AdminIdempotencyKey, number: String): AdminCommandResult = businesses.create(
        CreateBusinessCommand(
            request(k), BusinessRegistrationStatus.DRAFT, BusinessType.INDIVIDUAL, BusinessRegistrationNumber(number), DisplayName("점검 상호"), BusinessFixtures.individualProfile(), null,
        ),
    )

    fun inspect(c: Connection, keys: List<String>): List<List<String?>> {
        c.prepareStatement("SET @keys = ?").use { it.setString(1, keys.joinToString(",")); it.execute() }
        val text = javaClass.getResource("/db/recovery/master/business-create-request-inspect.sql")!!.readText()
        val statements = text.lines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n").split(';').map { it.trim() }.filter { it.isNotEmpty() }
        var rows: List<List<String?>> = emptyList()
        statements.forEach { sql ->
            c.createStatement().use { st ->
                if (st.execute(sql)) st.resultSet.use { rs -> rows = buildList { while (rs.next()) add((1..5).map { rs.getString(it) }) } }
            }
        }
        return rows
    }

    Given("T1-18 MASTER admin_request rows for business creations") {
        Then("SUCCESS and REJECTED keys are ROW_PRESENT (with kind, code, reference); unknown keys are NO_ROW; input order is kept") {
            val number = TestRegistrationNumbers.random()
            val succeededKey = key()
            val rejectedKey = key()
            val missingKey = key()
            val reference = create(succeededKey, number).shouldBeInstanceOf<AdminCommandResult.Succeeded>().reference
            create(rejectedKey, number).shouldBeInstanceOf<AdminCommandResult.Rejected>() // 같은 번호 — 중복 저장 거절(BR-BIZ-003)
            OnboardingFixture.runtime(container).use { c ->
                // 리뷰 MINOR-7: 같은 키가 다른 operation(UpdateBusiness) 행으로만 있으면 대상이 아니다(NO_ROW 그대로) — 고정 Invalid Fixture 행(SQL).
                c.update(
                    "INSERT INTO admin_request (operation, idempotency_key, request_record_id, request_fingerprint, actor_ref, result_kind, result_code, result_reference, " +
                        "created_at, updated_at, version) VALUES ('UpdateBusiness', ?, ?, 'h1:inspect-other-operation', 'admin:adm_01JC00000000000000000INSP1', 'SUCCESS', NULL, ?, " +
                        "UTC_TIMESTAMP(3), UTC_TIMESTAMP(3), 0)",
                    missingKey.value, "rr-" + missingKey.value.takeLast(20), reference,
                )
                inspect(c, listOf(missingKey.value, succeededKey.value, rejectedKey.value)) shouldBe listOf(
                    listOf(missingKey.value, "NO_ROW", null, null, null),
                    listOf(succeededKey.value, "ROW_PRESENT", "SUCCESS", null, reference),
                    listOf(rejectedKey.value, "ROW_PRESENT", "REJECTED", "BUSINESS_REGISTRATION_NUMBER_DUPLICATE", reference), // 중복 거절은 기존 사업자 키를 담는다
                )
                inspect(c, emptyList()) shouldBe emptyList()
            }
        }
    }
})
