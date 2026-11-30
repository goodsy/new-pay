package com.paycore.master.merchant.application

import com.paycore.master.MasterDbAccounts
import com.paycore.master.MasterDbTest
import com.paycore.master.errorCodeOfUpdate
import com.paycore.master.merchant.application.BusinessCriticalChangeCommandFixture.apply
import com.paycore.master.merchant.application.BusinessCriticalChangeCommandFixture.propose
import com.paycore.master.merchant.application.OnboardingFixture.request
import com.paycore.master.merchant.application.OnboardingFixture.runtime
import com.paycore.master.merchant.application.OnboardingFixture.succeeded
import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.BusinessCriticalChangeUseCase
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessProfileQueryUseCase
import com.paycore.master.merchant.application.provided.CreateBusinessCommand
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.application.required.RequestFingerprintDigester
import com.paycore.master.merchant.domain.BusinessContact
import com.paycore.master.merchant.domain.BusinessFieldError
import com.paycore.master.merchant.domain.BusinessFieldErrorCode
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessProfile
import com.paycore.master.merchant.domain.BusinessProfileRuleViolation
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContactRole
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.scalar
import com.paycore.master.update
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.testcontainers.mysql.MySQLContainer
import tools.jackson.databind.json.JsonMapper
import java.util.HexFormat

/**
 * BIZ-KYC-CONTACT-001 S2 MASTER 통합 시험(실제 MySQL 8.4, runtime 계정 — 명세 rev 0.3a §4.2·§5.3·§5.7·§6.1·§13):
 *  - T2-06(Application 부분): 업무 담당자 2명·역할 복수 저장 → 역할 행(정규 순서)·`is_primary` 파생·상세 Reader 역할. REGISTERED 주 담당자 없음 = 규칙 400(저장 없음).
 *  - T2-03(저장 부분): 역할만 바뀜 = 담당자 행 종료 + 새 행(역할 행도 새로), version +1, 이력 `roles` 문자열(enum 순서).
 *  - T2-11: `roles` 없는 본문 — 같은 현재 행 역할 유지(SETTLEMENT 보존)·주 담당자 여부 불일치는 같은 행 아님(ROLE_REQUIRED 400)·새 행은 primary에서.
 *  - T2-07: runtime `business_contact_role` UPDATE·DELETE → 1142(INSERT 전용).
 *  - T2-09: S2 전 코드가 쓴 제안 행(옛 content 고정 리터럴 — `roles` 키 없음) → Mapper 복원 → digest 재계산 = 저장 digest(실행 성공).
 *  - T2-10: 역할 {PRIMARY, SETTLEMENT} 제안 → content `roles` 배열·changes `roles` 문자열, 복원 digest = 저장 digest(실행 성공 — 역할 반영).
 * 기대값은 명세 리터럴. 공유 DB라 시험마다 새 사업자·키.
 */
@MasterDbTest
class BusinessContactRolesServiceSpec(
    private val businesses: BusinessProfileCommandUseCase,
    private val changes: BusinessCriticalChangeUseCase,
    private val queries: BusinessProfileQueryUseCase,
    private val container: MySQLContainer,
    private val digester: RequestFingerprintDigester,
) : BehaviorSpec({

    val json = JsonMapper.builder().build()
    fun count(sql: String, vararg args: Any?): Long = runtime(container).use { it.scalar(sql, *args).toString().toLong() }
    fun text(sql: String, vararg args: Any?): String? = runtime(container).use { it.scalar(sql, *args)?.toString() }
    fun version(id: String) = count("SELECT version FROM business WHERE business_id = ?", id)

    val primarySettlement = BusinessFixtures.aContactWithRoles(ContactRole.SETTLEMENT, ContactRole.PRIMARY)
    val technical = BusinessFixtures.aContactWithRoles(ContactRole.TECHNICAL, ContactRole.SECURITY, name = "이기술", email = "tech@example.test", phone = "0298765432")
    fun profile(vararg contacts: BusinessContact) = BusinessFixtures.individualProfile().copy(contacts = contacts.toList())

    fun created(p: BusinessProfile, given: List<Boolean> = p.contacts.map { true }): String = succeeded(
        businesses.create(
            CreateBusinessCommand(
                request(), BusinessRegistrationStatus.REGISTERED, BusinessType.INDIVIDUAL, BusinessFixtures.registrationNumber(), DisplayName("개인 상호"), p,
                BusinessSalesManagerFixtures.DEMO_OPERATOR_REF, given,
            ),
        ),
    )
    fun update(id: String, p: BusinessProfile, given: List<Boolean>) =
        businesses.update(UpdateBusinessCommand(request(), BusinessId(id), version(id), null, BusinessType.INDIVIDUAL, DisplayName("개인 상호"), p, null, given))

    /** 현재 담당자 행의 역할(표시 순서 → 역할 정규 순서 — DB 원천 그대로). */
    fun storedRoles(id: String): List<List<String>> = runtime(container).use { c ->
        c.prepareStatement(
            "SELECT c.display_order, r.role FROM business_contact c JOIN business_contact_role r ON r.contact_id = c.contact_id " +
                "WHERE c.business_id = ? AND c.effective_to IS NULL ORDER BY c.display_order",
        ).use { ps ->
            ps.setString(1, id)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.getInt(1) to rs.getString(2)) } }
        }
    }.groupBy({ it.first }, { it.second }).toSortedMap().values.map { roles -> roles.sortedBy { ContactRole.valueOf(it).ordinal } }

    Given("T2-06 several business contacts with role sets") {
        Then("two contacts with roles are stored as role rows; is_primary is derived; the detail reader returns roles in enum order") {
            val id = created(profile(primarySettlement, technical))
            storedRoles(id) shouldBe listOf(listOf("PRIMARY", "SETTLEMENT"), listOf("TECHNICAL", "SECURITY"))
            text("SELECT GROUP_CONCAT(is_primary ORDER BY display_order) FROM business_contact WHERE business_id = ? AND effective_to IS NULL", id) shouldBe "1,0"
            val detail = checkNotNull(queries.detail(BusinessId(id)))
            detail.contacts.map { it.roles to it.primary } shouldBe listOf(listOf("PRIMARY", "SETTLEMENT") to true, listOf("TECHNICAL", "SECURITY") to false)
        }
        Then("REGISTERED without any PRIMARY contact is the rule 400 (BusinessProfileRuleViolation — nothing stored)") {
            val id = created(profile(primarySettlement))
            val before = version(id)
            shouldThrow<BusinessProfileRuleViolation> { update(id, profile(technical), listOf(true)) }.errors shouldBe
                listOf(BusinessFieldError("contacts", BusinessFieldErrorCode.PRIMARY_CONTACT_REQUIRED))
            version(id) shouldBe before
            storedRoles(id) shouldBe listOf(listOf("PRIMARY", "SETTLEMENT"))
        }
    }

    Given("T2-03 a roles-only change") {
        Then("ends the contact row and adds a new one with new role rows; version +1; history row map carries roles as enum-order text (omitted for {PRIMARY})") {
            val id = created(profile(BusinessFixtures.contact()))
            val before = version(id)
            succeeded(update(id, profile(primarySettlement), listOf(true)))
            version(id) shouldBe before + 1
            count("SELECT COUNT(*) FROM business_contact WHERE business_id = ? AND effective_to IS NOT NULL", id) shouldBe 1L
            storedRoles(id) shouldBe listOf(listOf("PRIMARY", "SETTLEMENT"))
            val detail = text("SELECT detail FROM master_change_history WHERE aggregate_id = ? ORDER BY id DESC LIMIT 1", id)!!
            val contacts = (json.readValue(detail, Map::class.java)["changes"] as List<*>).map { it as Map<*, *> }.single { it["field"] == "contacts" }
            (contacts["ended"] as List<*>).map { (it as Map<*, *>).containsKey("roles") } shouldBe listOf(false)
            (contacts["added"] as List<*>).map { (it as Map<*, *>)["roles"] } shouldBe listOf("PRIMARY,SETTLEMENT")
            detail shouldNotContain "김담당"
        }
    }

    Given("T2-11 a body without the roles key (old ADMIN body — §6.1, rev 0.3a MINOR-5)") {
        Then("the same current row (person, order, primary flag) keeps its stored roles (SETTLEMENT preserved); a new row takes roles from primary") {
            val id = created(profile(primarySettlement))
            // 같은 사람·같은 순서·primary true(현재 PRIMARY 포함) + 영문 상호만 바꿈 → 역할 유지, 담당자 행 불변.
            val p = profile(BusinessFixtures.contact()) // 해석기 임시 역할 {PRIMARY}(roles 없음)
            val withEnglish = p.copy(registration = p.registration.copy(englishName = com.paycore.master.merchant.domain.EnglishBusinessName("Kept Roles")))
            succeeded(update(id, withEnglish, listOf(false)))
            storedRoles(id) shouldBe listOf(listOf("PRIMARY", "SETTLEMENT"))
            count("SELECT COUNT(*) FROM business_contact WHERE business_id = ? AND effective_to IS NOT NULL", id) shouldBe 0L
            // 새 사람(roles 없음, primary true) 추가 → {PRIMARY}.
            succeeded(update(id, withEnglish.copy(contacts = withEnglish.contacts + BusinessFixtures.contact("새담당", email = "new@example.test", phone = "0211112222")), listOf(false, false)))
            storedRoles(id) shouldBe listOf(listOf("PRIMARY", "SETTLEMENT"), listOf("PRIMARY"))
        }
        Then("primary flag differs from the stored row → not the same row: roles from primary (false → ROLE_REQUIRED 400, nothing stored)") {
            val id = created(profile(primarySettlement))
            val before = version(id)
            shouldThrow<BusinessProfileRuleViolation> { update(id, profile(BusinessFixtures.contact(primary = false)), listOf(false)) }.errors shouldBe listOf(
                BusinessFieldError("contacts", BusinessFieldErrorCode.PRIMARY_CONTACT_REQUIRED), BusinessFieldError("contacts[0].roles", BusinessFieldErrorCode.ROLE_REQUIRED),
            )
            version(id) shouldBe before
        }
    }

    Given("T2-07 V34 runtime privileges on business_contact_role") {
        Then("runtime account cannot UPDATE or DELETE role rows (1142 — INSERT only)") {
            val id = created(profile(primarySettlement))
            val contactId = count("SELECT contact_id FROM business_contact WHERE business_id = ? AND effective_to IS NULL", id)
            runtime(container).use { c ->
                listOf(
                    c.errorCodeOfUpdate("UPDATE business_contact_role SET role = 'TECHNICAL' WHERE contact_id = ? AND role = 'SETTLEMENT'", contactId),
                    c.errorCodeOfUpdate("DELETE FROM business_contact_role WHERE contact_id = ?", contactId),
                )
            } shouldBe listOf(1142, 1142)
        }
    }

    Given("T2-09 / T2-10 two-person proposal digests") {
        Then("T2-09 a pre-S2 proposal row (fixed old content literal, no roles key) restores to the same digest input; executing it succeeds") {
            val id = created(profile(BusinessFixtures.contact()), given = emptyList())
            val pid = succeeded(changes.propose(propose(id, 0, "새 상호", profile(BusinessFixtures.contact()), type = BusinessType.INDIVIDUAL)))
            // S2 전 코드(contentMap — contacts는 name·email·phoneNumber·primary만)가 쓴 정규 JSON 리터럴. 저장 digest는 그 digest 입력의 MASTER 키 HMAC.
            val oldContent = "{\"addresses\":[{\"baseAddress\":\"서울특별시 강남구 테헤란로 1\",\"detailAddress\":\"101호\",\"postalCode\":\"06236\",\"type\":\"REGISTERED\"}]," +
                "\"businessType\":\"INDIVIDUAL\",\"categories\":[{\"name\":\"서비스업\",\"type\":\"BUSINESS_TYPE\"},{\"name\":\"전자상거래\",\"type\":\"BUSINESS_ITEM\"}]," +
                "\"contacts\":[{\"email\":\"contact@example.test\",\"name\":\"김담당\",\"phoneNumber\":\"01012345678\",\"primary\":true}],\"displayName\":\"새 상호\"," +
                "\"registration\":{\"corporateRegistrationNumber\":null,\"countryCode\":\"KR\",\"email\":\"office@example.test\",\"englishName\":null,\"openingDate\":\"2026-01-01\"," +
                "\"phoneNumber\":\"0212345678\"},\"representatives\":[{\"name\":\"홍길동\",\"type\":\"SOLE\"}]}"
            val oldDigestInput = "{\"baseVersion\":0,\"businessId\":\"$id\",\"content\":$oldContent}"
            val oldDigest = "h1:" + HexFormat.of().formatHex(digester.digest(oldDigestInput.toByteArray(Charsets.UTF_8)))
            MasterDbAccounts.root(container).use { c ->
                c.createStatement().use { it.execute("USE paycore_master") }
                c.update("UPDATE business_change_proposal SET content = ?, content_digest = ? WHERE proposal_id = ?", oldContent, oldDigest, pid) shouldBe 1
            }
            // 새 코드가 같은 내용으로 계산한 digest도 옛 digest와 같다(기본값 {PRIMARY}이면 roles 키를 내지 않음 — §5.7 (b)(c)).
            text("SELECT content_digest FROM business_change_proposal WHERE proposal_id = ?", pid) shouldBe oldDigest
            succeeded(changes.applyWithEvidence(apply(id, 0, pid, oldDigest))) shouldBe id
            text("SELECT display_name FROM business WHERE business_id = ?", id) shouldBe "새 상호"
            storedRoles(id) shouldBe listOf(listOf("PRIMARY"))
        }
        Then("T2-10 a proposal with roles {PRIMARY, SETTLEMENT} stores roles in content (array) and changes (text); the restored digest equals the stored one and executes") {
            val id = created(profile(BusinessFixtures.contact()))
            val result = changes.propose(propose(id, 0, "새 상호", profile(primarySettlement), type = BusinessType.INDIVIDUAL).copy(contactRolesGiven = listOf(true)))
            val pid = succeeded(result)
            val content = text("SELECT content FROM business_change_proposal WHERE proposal_id = ?", pid)!!
            json.readTree(content).get("contacts").get(0).get("roles").let { a -> (0 until a.size()).map { a.get(it).asString() } } shouldBe listOf("PRIMARY", "SETTLEMENT")
            val added = json.readTree(text("SELECT changes FROM business_change_proposal WHERE proposal_id = ?", pid)!!).let { a ->
                (0 until a.size()).map { a.get(it) }.single { it.get("field").asString() == "contacts" }.get("added").get(0)
            }
            added.get("roles").asString() shouldBe "PRIMARY,SETTLEMENT"
            val digest = text("SELECT content_digest FROM business_change_proposal WHERE proposal_id = ?", pid)!!
            changes.applyWithEvidence(apply(id, 0, pid, digest)).shouldBeInstanceOf<AdminCommandResult.Succeeded>()
            storedRoles(id) shouldBe listOf(listOf("PRIMARY", "SETTLEMENT"))
        }
    }
})
