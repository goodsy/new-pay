package com.paycore.master.merchant.application

import com.paycore.master.MasterDbAccounts
import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.application.OnboardingFixture.request
import com.paycore.master.merchant.application.OnboardingFixture.runtime
import com.paycore.master.merchant.application.OnboardingFixture.succeeded
import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.BusinessCriticalChangeUseCase
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.application.provided.CreateBusinessCommand
import com.paycore.master.merchant.application.required.RequestFingerprintDigester
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeProposal
import com.paycore.master.merchant.domain.BusinessChangeProposalId
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessContent
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.DEMO_OPERATOR_REF
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.EvidenceRef
import com.paycore.master.merchant.domain.MasterRejection
import com.paycore.master.scalar
import com.paycore.master.update
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.micrometer.core.instrument.MeterRegistry
import org.testcontainers.mysql.MySQLContainer
import java.io.File
import java.time.Instant
import java.util.HexFormat

/**
 * ADMIN-BIZ-UI-FB-001 B4-S1 **T4-05b / T4-05(MASTER 실행 부분)** — 명세 rev 0.3a §4.4 MAJOR-1 (가): 새 규칙 전에 저장된 대기 제안(원문 담당자 2명 — 저장 행만 Invalid Fixture로 바꾼다)이
 * 있는 사업자에서 V28(운영 migration 파일 그대로, root로 같은 DB에 실행)이 version + 1·`changes: []` 이력을 남기고, 그 제안 실행은 **업무 거절 `BUSINESS_VERSION_CONFLICT`**(저장된 거절)로
 * 닫힌다 — `integrity_defect` 지표 증가 없음. 대조: 규칙에 맞는 대기 제안의 사업자는 version 불변·실행 성공.
 * 공유 DB에서 V28을 **한 번만** 실행한다(새 규칙 뒤 DB라 다른 시험 사업자는 대상이 아니다 — 현재 담당자 2명 이상은 V29 UNIQUE가 막고, 위반 대기 제안은 이 시험만 만든다).
 */
@MasterDbTest
class BusinessContactConsolidationExecutionSpec(
    private val businesses: BusinessProfileCommandUseCase,
    private val changes: BusinessCriticalChangeUseCase,
    private val container: MySQLContainer,
    private val digester: RequestFingerprintDigester,
    private val registry: MeterRegistry,
) : BehaviorSpec({

    fun text(sql: String, vararg args: Any?): String? = runtime(container).use { it.scalar(sql, *args)?.toString() }
    fun version(id: String) = text("SELECT version FROM business WHERE business_id = ?", id)!!.toLong()
    val corp = BusinessFixtures.corporationProfile()

    fun created(): String = succeeded(
        businesses.create(
            CreateBusinessCommand(request(), BusinessRegistrationStatus.REGISTERED, BusinessType.CORPORATION, BusinessFixtures.registrationNumber(), DisplayName("법인 상호"), corp, DEMO_OPERATOR_REF),
        ),
    )
    fun proposed(id: String): String = succeeded(changes.propose(BusinessCriticalChangeCommandFixture.propose(id, 0, "새 법인 상호", corp)))
    fun digestOf(pid: String) = text("SELECT content_digest FROM business_change_proposal WHERE proposal_id = ?", pid)!!
    fun defects() = registry.find("paycore.master.admin.integrity_defect").tags("operation", "ApplyBusinessCriticalChange").counter()?.count() ?: 0.0

    /** 저장 행을 새 규칙 전 원문(담당자 2명)으로 바꾸고 digest를 MASTER 키로 다시 맞춘다(실행 때 digest 대조를 통과하는 옛 제안 모양 — root 시험 준비 전용). */
    fun asOldTwoContactProposal(id: String, pid: String): String {
        val content = BusinessContent(
            BusinessType.CORPORATION, DisplayName("새 법인 상호"),
            corp.copy(contacts = listOf(BusinessFixtures.contact(), BusinessFixtures.contact("최보조", primary = false, email = "sub@example.test", phone = "0298765432"))),
        )
        val old = BusinessChangeProposal.reconstitute(
            BusinessChangeProposalId(pid), BusinessId(id), 0, content,
            listOf(com.paycore.master.merchant.domain.BusinessChangeEntry.Value("displayName", "법인 상호", "새 법인 상호")), listOf("displayName"), false, false, BusinessChangeReason("상호 변경 신고"),
            EvidenceRef(BusinessCriticalChangeCommandFixture.EVIDENCE), ActorRef(BusinessCriticalChangeCommandFixture.REQUESTER.value), Instant.EPOCH,
        )
        val digest = "h1:" + HexFormat.of().formatHex(digester.digest(old.digestInput().toByteArray(Charsets.UTF_8)))
        MasterDbAccounts.root(container).use { c ->
            c.createStatement().use { it.execute("USE paycore_master") }
            c.update("UPDATE business_change_proposal SET content = ?, content_digest = ? WHERE proposal_id = ?", old.contentJson(), digest, pid) shouldBe 1
        }
        return digest
    }

    /** 운영 V28 파일을 root로 같은 DB에 실행(문장 순서 그대로, time_zone UTC — Flyway initSql과 같은 세션 조건). */
    fun runV28() {
        val sql = File(requireNotNull(javaClass.getResource("/db/migration/master/V28__business_contact_consolidation.sql")).toURI()).readText()
        val statements = sql.lines().filterNot { it.trim().startsWith("--") }.joinToString("\n").split(Regex(";[ \\t]*(\\r?\\n|$)")).map { it.trim() }.filter { it.isNotEmpty() }
        MasterDbAccounts.root(container).use { c ->
            c.autoCommit = false
            c.createStatement().use { it.execute("SET time_zone = '+00:00'") }
            c.createStatement().use { it.execute("USE paycore_master") }
            statements.forEach { s -> c.createStatement().use { it.execute(s) } }
            // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤): V32 뒤 공유 DB에는 다른 시험이 만든 복수 담당자 사업자가 있을 수 있어(옛 V29 UNIQUE 삭제) V28이 그 사업자도 정리한다.
            // 실제 순서(V28 → … → V33)와 같게 V33 백필(현재 기본 행 PRIMARY 역할)을 이어 실행해 '현재 행 역할 ≥ 1' 불변식을 지킨다(다른 시험 사업자의 뒤 읽기가 저장 결함이 되지 않게).
            c.createStatement().use {
                it.execute(
                    "INSERT INTO business_contact_role (contact_id, role) SELECT c.contact_id, 'PRIMARY' FROM business_contact c WHERE c.effective_to IS NULL AND c.is_primary = 1 " +
                        "AND NOT EXISTS (SELECT 1 FROM business_contact_role r WHERE r.contact_id = c.contact_id)",
                )
            }
            c.commit()
        }
    }

    Given("T4-05b an old pending proposal with two contacts on a business whose current contact is a normal one") {
        Then("V28 bumps the version with an empty-change history row; executing the proposal is a stored BUSINESS_VERSION_CONFLICT, not an integrity defect; the compliant control still executes") {
            val violating = created()
            val violatingPid = proposed(violating)
            val violatingDigest = asOldTwoContactProposal(violating, violatingPid)
            val control = created()
            val controlPid = proposed(control)

            runV28()

            listOf(version(violating), version(control)) shouldBe listOf(1L, 0L)
            text("SELECT JSON_LENGTH(detail, '$.changes') FROM master_change_history WHERE request_record_id = ?", "migration:V28:$violating") shouldBe "0"
            text("SELECT COUNT(*) FROM master_change_history WHERE request_record_id = ?", "migration:V28:$control") shouldBe "0"
            // 리뷰 NIT-4: 이 시험의 두 사업자 중 V28 이력 행 = 정확히 {violating}. 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤): V32 뒤 공유 DB의 다른 시험 사업자(복수 담당자 허용)는
            // V28 대상일 수 있어 집합을 이 시험 사업자로 한정한다.
            runtime(container).use { c ->
                c.prepareStatement("SELECT aggregate_id FROM master_change_history WHERE request_record_id LIKE 'migration:V28:%' AND aggregate_id IN (?, ?) ORDER BY aggregate_id").use { ps ->
                    ps.setString(1, violating)
                    ps.setString(2, control)
                    ps.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } }
                }
            } shouldBe listOf(violating)
            text("SELECT COUNT(*) FROM business_contact WHERE business_id = ? AND effective_to IS NULL", violating) shouldBe "1"

            val before = defects()
            changes.applyWithEvidence(BusinessCriticalChangeCommandFixture.apply(violating, 0, violatingPid, violatingDigest)) shouldBe
                AdminCommandResult.Rejected(MasterRejection.BUSINESS_VERSION_CONFLICT, null, replayed = false)
            defects() shouldBe before
            text("SELECT display_name FROM business WHERE business_id = ?", violating) shouldBe "법인 상호"

            succeeded(changes.applyWithEvidence(BusinessCriticalChangeCommandFixture.apply(control, 0, controlPid, digestOf(controlPid)))) shouldBe control
            version(control) shouldBe 1L
        }
    }
})
