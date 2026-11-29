package com.paycore.master.merchant.application

import com.paycore.master.MasterDbAccounts
import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.application.OnboardingFixture.concurrently
import com.paycore.master.merchant.application.OnboardingFixture.key
import com.paycore.master.merchant.application.OnboardingFixture.request
import com.paycore.master.merchant.application.OnboardingFixture.runtime
import com.paycore.master.merchant.application.OnboardingFixture.succeeded
import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.AdminIdempotencyKey
import com.paycore.master.merchant.application.provided.AssignBusinessSalesManagerCommand
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessProfileQueryUseCase
import com.paycore.master.merchant.application.provided.BusinessSalesManagerCommandUseCase
import com.paycore.master.merchant.application.provided.CompleteBusinessRegistrationCommand
import com.paycore.master.merchant.application.provided.CreateBusinessCommand
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessFixtures.individualProfile
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessProfile
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.DEMO_OPERATOR_REF
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.OTHER_OPERATOR_REF
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.MasterRejection
import com.paycore.master.merchant.domain.PhoneNumber
import com.paycore.master.merchant.domain.SalesManagerRef
import com.paycore.master.scalar
import com.paycore.master.update
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.testcontainers.mysql.MySQLContainer
import tools.jackson.databind.json.JsonMapper

/**
 * ADMIN-BIZ-UI-FB-001 B4-S2 Use Case 시험(실제 MySQL 8.4, runtime 계정 권한 — 명세 rev 0.3a §4.5·§4.6·§6.2):
 * - **T4-08** 지정·변경·해제(종료 행 보존 + 새 행), 거절 코드 표 1~6 전부(저장·같은 키 재생), 사업자 version 불변, 이력 1행(`BusinessSalesManagerAssigned` — before/after 원 참조), Outbox 0.
 * - **T4-09** 같은 `expectedCurrent` 동시 두 배정 → 1 성공·1 `BUSINESS_SALES_MANAGER_CHANGED`, 현재 행 1개, 해제 뒤 재지정의 기대값 = 종료 포함 최신 순번, 같은 키 재생·다른 내용 409.
 * - **T4-10** 승인 대기 제안이 있는 사업자에 배정 성공 → 제안 실행 성공(version 불변이라 제안이 무효가 되지 않는다 — BR-BIZ-420).
 * - **T4-16** 이력 쓰기 실패 주입 → 종료·새 행·`admin_request` 모두 rollback(재시도는 처음 실행).
 * - **T4-17** 등록 완료·REGISTERED 생성의 영업 담당자 판정(필수·같은 TX 배정·MINOR-A·경과 규정 사업자·필수 사업자 해제 거절·교체), 지문(같은 키·다른 담당자 409).
 * - **T4-20**(Application 이중 방어) 관리 행위자 + Demo seed 표시 → 결함(저장 없음).
 * - 상세 Reader(§4.7): `registeredBy`·현재 담당자·최신 순번·필수 표시.
 */
@MasterDbTest
class BusinessSalesManagerServiceSpec(
    private val salesManagers: BusinessSalesManagerCommandUseCase,
    private val businesses: BusinessProfileCommandUseCase,
    private val query: BusinessProfileQueryUseCase,
    private val changes: com.paycore.master.merchant.application.provided.BusinessCriticalChangeUseCase,
    private val container: MySQLContainer,
    private val faults: MasterFaultInjector,
) : BehaviorSpec({

    afterEach { faults.reset() }

    val json = JsonMapper.builder().build()
    fun count(sql: String, vararg args: Any?): Long = runtime(container).use { it.scalar(sql, *args).toString().toLong() }
    fun text(sql: String, vararg args: Any?): String? = runtime(container).use { it.scalar(sql, *args)?.toString() }
    fun root(sql: String, vararg args: Any?): Int = MasterDbAccounts.root(container).use { c ->
        c.createStatement().use { it.execute("USE paycore_master") }
        c.update(sql, *args)
    }
    fun rejected(result: AdminCommandResult): MasterRejection = result.shouldBeInstanceOf<AdminCommandResult.Rejected>().rejection

    fun registered(manager: SalesManagerRef? = DEMO_OPERATOR_REF, profile: BusinessProfile = individualProfile()): AdminCommandResult = businesses.create(
        CreateBusinessCommand(request(), BusinessRegistrationStatus.REGISTERED, BusinessType.INDIVIDUAL, BusinessFixtures.registrationNumber(), DisplayName("영업 담당 시험"), profile, manager),
    )
    fun draft(): String = succeeded(
        businesses.create(
            CreateBusinessCommand(request(), BusinessRegistrationStatus.DRAFT, BusinessType.INDIVIDUAL, BusinessFixtures.registrationNumber(), DisplayName("임시 상호"), individualProfile()),
        ),
    )

    /** 경과 규정 사업자(새 규칙 전 REGISTERED — 필수 표시 0, 배정 없음): 필수값을 채운 DRAFT를 root로 REGISTERED로만 바꾼 저장 행(이관 데이터와 같은 모양 — 앱 전이 경로가 아니다). */
    fun legacyRegistered(): String = draft().also { root("UPDATE business SET registration_status = 'REGISTERED' WHERE business_id = ?", it) shouldBe 1 }

    fun complete(id: String, manager: SalesManagerRef?, version: Long = 0, key: AdminIdempotencyKey = key(), evidence: String? = null) = businesses.completeRegistration(
        CompleteBusinessRegistrationCommand(
            request(key), BusinessId(id), version, null, BusinessType.INDIVIDUAL, DisplayName("임시 상호"), individualProfile(),
            evidence?.let { com.paycore.master.merchant.domain.EvidenceRef(it) }, manager,
        ),
    )

    fun assign(id: String, manager: SalesManagerRef?, expected: Int, key: AdminIdempotencyKey = key(), reason: String? = null, actor: ActorRef = OnboardingFixture.operator) =
        salesManagers.assign(AssignBusinessSalesManagerCommand(request(key, actor), BusinessId(id), manager, expected, reason?.let(::BusinessChangeReason)))

    fun version(id: String) = count("SELECT version FROM business WHERE business_id = ?", id)
    fun required(id: String) = text("SELECT CAST(sales_manager_required AS SIGNED) FROM business WHERE business_id = ?", id)
    fun status(id: String) = text("SELECT registration_status FROM business WHERE business_id = ?", id)
    fun assignments(id: String): List<String> = runtime(container).use { c ->
        c.prepareStatement(
            "SELECT CONCAT_WS('|', assignment_seq, manager_ref, IF(effective_to IS NULL, 'current', 'ended'), IFNULL(ended_by, '-')) FROM business_sales_manager " +
                "WHERE business_id = ? ORDER BY assignment_seq",
        ).use { ps -> ps.setString(1, id); ps.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } } }
    }
    fun salesHistory(id: String): List<Map<*, *>> = runtime(container).use { c ->
        c.prepareStatement("SELECT detail FROM master_change_history WHERE aggregate_id = ? AND change_type = 'BusinessSalesManagerAssigned' ORDER BY id").use { ps ->
            ps.setString(1, id)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(json.readValue(rs.getString(1), Map::class.java)) } }
        }
    }
    fun outbox(id: String) = count("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id = ?", id)
    fun requests(key: AdminIdempotencyKey) = count("SELECT COUNT(*) FROM admin_request WHERE idempotency_key = ?", key.value)

    Given("T4-17 REGISTERED creation (§4.6 — BR-BIZ-422)") {
        Then("without a sales manager → stored BUSINESS_SALES_MANAGER_REQUIRED (no business row); with one → business + assignment 1 + required = 1 + separate history row, one Outbox event (BusinessCreated only)") {
            val before = count("SELECT COUNT(*) FROM business")
            rejected(registered(manager = null)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_REQUIRED
            count("SELECT COUNT(*) FROM business") shouldBe before
            val id = succeeded(registered())
            required(id) shouldBe "1"
            assignments(id) shouldBe listOf("1|${DEMO_OPERATOR_REF.value}|current|-")
            salesHistory(id).single()["changes"] shouldBe listOf(mapOf("field" to "salesManager", "before" to null, "after" to DEMO_OPERATOR_REF.value))
            text("SELECT COUNT(DISTINCT request_record_id) FROM master_change_history WHERE aggregate_id = ?", id) shouldBe "1"
            text("SELECT GROUP_CONCAT(event_type) FROM outbox_event WHERE aggregate_id = ?", id) shouldBe "BusinessCreated"
            // §4.7 상세: 등록 담당자 원 참조·현재 담당자·최신 순번·필수 표시.
            query.detail(BusinessId(id))!!.let { d ->
                d.business.registeredBy shouldBe OnboardingFixture.operator.value
                listOf(d.salesManager!!.managerRef, d.salesManager.assignmentSeq, d.latestAssignmentSeq, d.salesManagerRequired) shouldBe
                    listOf(DEMO_OPERATOR_REF.value, 1, 1, true)
            }
        }
    }

    Given("T4-17 completing registration (§4.6 ①~④, MINOR-A)") {
        Then("① none requested and none assigned → stored REQUIRED, the business stays DRAFT; ② with a manager → REGISTERED + assignment + required in the same TX") {
            val id = draft()
            rejected(complete(id, null)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_REQUIRED
            listOf(status(id), required(id), version(id)) shouldBe listOf("DRAFT", "0", 0L)
            succeeded(complete(id, DEMO_OPERATOR_REF)) shouldBe id
            listOf(status(id), required(id), version(id)) shouldBe listOf("REGISTERED", "1", 1L)
            assignments(id) shouldBe listOf("1|${DEMO_OPERATOR_REF.value}|current|-")
            text("SELECT GROUP_CONCAT(change_type ORDER BY id) FROM master_change_history WHERE aggregate_id = ?", id) shouldBe
                "BusinessCreated,BusinessRegistrationCompleted,BusinessSalesManagerAssigned"
        }
        Then("④ already assigned on DRAFT → completion without a manager succeeds and keeps it; ③ the same manager is accepted (no new row), another → CHANGED (DRAFT and A kept)") {
            val kept = draft()
            succeeded(assign(kept, DEMO_OPERATOR_REF, 0))
            version(kept) shouldBe 0L
            succeeded(complete(kept, null))
            assignments(kept) shouldBe listOf("1|${DEMO_OPERATOR_REF.value}|current|-")
            required(kept) shouldBe "1"

            val same = draft()
            succeeded(assign(same, DEMO_OPERATOR_REF, 0))
            succeeded(complete(same, DEMO_OPERATOR_REF))
            assignments(same) shouldBe listOf("1|${DEMO_OPERATOR_REF.value}|current|-")
            salesHistory(same).size shouldBe 1

            val other = draft()
            succeeded(assign(other, DEMO_OPERATOR_REF, 0))
            rejected(complete(other, OTHER_OPERATOR_REF)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
            listOf(status(other), required(other)) shouldBe listOf("DRAFT", "0")
            assignments(other) shouldBe listOf("1|${DEMO_OPERATOR_REF.value}|current|-")
        }
        Then("T4-19 fingerprint: the same key with another manager → 409; the same key and body → replay") {
            val id = draft()
            val k = key()
            succeeded(complete(id, DEMO_OPERATOR_REF, key = k))
            complete(id, OTHER_OPERATOR_REF, key = k) shouldBe AdminCommandResult.IdempotencyKeyReused
            complete(id, null, key = k) shouldBe AdminCommandResult.IdempotencyKeyReused
            complete(id, DEMO_OPERATOR_REF, key = k) shouldBe AdminCommandResult.Succeeded(id, replayed = true)
            // MINOR-E: (근거 X, 담당자 없음)과 (근거 없음, 담당자 = 같은 문자열 자리)는 다른 요청이다.
            val e = draft()
            val ek = key()
            rejected(complete(e, null, key = ek, evidence = "DOC-1")) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_REQUIRED
            complete(e, DEMO_OPERATOR_REF, key = ek) shouldBe AdminCommandResult.IdempotencyKeyReused
        }
    }

    Given("T4-08 assign / change / release on a transitional REGISTERED business (required = 0)") {
        Then("each command keeps the business version, ends the old row, adds the new one, records one history row and no Outbox event") {
            val id = legacyRegistered()
            val outboxBefore = outbox(id)
            succeeded(assign(id, DEMO_OPERATOR_REF, 0, reason = "영업 담당 지정")) shouldBe id
            succeeded(assign(id, OTHER_OPERATOR_REF, 1))
            succeeded(assign(id, null, 2))
            version(id) shouldBe 0L
            assignments(id) shouldBe listOf(
                "1|${DEMO_OPERATOR_REF.value}|ended|${OnboardingFixture.operator.value}", "2|${OTHER_OPERATOR_REF.value}|ended|${OnboardingFixture.operator.value}",
            )
            salesHistory(id).map { it["changes"] } shouldBe listOf(
                listOf(mapOf("field" to "salesManager", "before" to null, "after" to DEMO_OPERATOR_REF.value)),
                listOf(mapOf("field" to "salesManager", "before" to DEMO_OPERATOR_REF.value, "after" to OTHER_OPERATOR_REF.value)),
                listOf(mapOf("field" to "salesManager", "before" to OTHER_OPERATOR_REF.value, "after" to null)),
            )
            salesHistory(id).first()["reason"] shouldBe "영업 담당 지정"
            outbox(id) shouldBe outboxBefore
            query.detail(BusinessId(id))!!.let { listOf(it.salesManager, it.latestAssignmentSeq, it.salesManagerRequired) } shouldBe listOf(null, 2, false)
            // T4-17 경과 규정: 필수 표시 0 사업자의 일반 수정은 담당자 없이 성공.
            succeeded(
                businesses.update(
                    UpdateBusinessCommand(
                        request(), BusinessId(id), 0, null, BusinessType.INDIVIDUAL, DisplayName("임시 상호"),
                        individualProfile().let { it.copy(registration = it.registration.copy(phoneNumber = PhoneNumber("0299990000"))) },
                    ),
                ),
            )
            required(id) shouldBe "0"
        }
        Then("rejection table 1~6 (stored, replayed on the same key): NOT_FOUND, NOT_ACTIVE, INACTIVE, CHANGED, UNCHANGED, REQUIRED") {
            rejected(assign("biz_" + com.paycore.master.merchant.domain.MasterFixture.ulid(), DEMO_OPERATOR_REF, 0)) shouldBe MasterRejection.BUSINESS_NOT_FOUND
            val terminated = legacyRegistered().also { root("UPDATE business SET lifecycle = 'TERMINATED' WHERE business_id = ?", it) }
            rejected(assign(terminated, DEMO_OPERATOR_REF, 0)) shouldBe MasterRejection.BUSINESS_NOT_ACTIVE
            val inactive = legacyRegistered().also { root("UPDATE business SET registration_status = 'INACTIVE' WHERE business_id = ?", it) }
            rejected(assign(inactive, DEMO_OPERATOR_REF, 0)) shouldBe MasterRejection.BUSINESS_INACTIVE
            val id = legacyRegistered()
            val k = key()
            rejected(assign(id, DEMO_OPERATOR_REF, 3, key = k)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
            assign(id, DEMO_OPERATOR_REF, 3, key = k) shouldBe AdminCommandResult.Rejected(MasterRejection.BUSINESS_SALES_MANAGER_CHANGED, null, replayed = true)
            rejected(assign(id, null, 0)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_UNCHANGED
            succeeded(assign(id, DEMO_OPERATOR_REF, 0))
            rejected(assign(id, DEMO_OPERATOR_REF, 1)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_UNCHANGED
            val requiredBusiness = succeeded(registered())
            rejected(assign(requiredBusiness, null, 1)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_REQUIRED
            succeeded(assign(requiredBusiness, OTHER_OPERATOR_REF, 1)) // 교체는 허용(BR-BIZ-423)
            assignments(requiredBusiness).last() shouldBe "2|${OTHER_OPERATOR_REF.value}|current|-"
            listOf(terminated, inactive, id, requiredBusiness).forEach { version(it) shouldBe 0L }
        }
    }

    Given("T4-09 concurrency (real MySQL connections)") {
        Then("two assignments with the same expectedCurrent → one succeeds, the other is BUSINESS_SALES_MANAGER_CHANGED; exactly one current row") {
            val id = legacyRegistered()
            val managers = listOf(DEMO_OPERATOR_REF, OTHER_OPERATOR_REF)
            val results = concurrently(2) { i -> assign(id, managers[i], 0) }.map { it.getOrThrow() }
            results.count { it is AdminCommandResult.Succeeded } shouldBe 1
            results.filterIsInstance<AdminCommandResult.Rejected>().single().rejection shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
            count("SELECT COUNT(*) FROM business_sales_manager WHERE business_id = ? AND effective_to IS NULL", id) shouldBe 1
            // 해제 뒤 재지정: 기대값 = 종료 포함 최신 순번.
            succeeded(assign(id, null, 1))
            rejected(assign(id, DEMO_OPERATOR_REF, 0)) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
            succeeded(assign(id, DEMO_OPERATOR_REF, 1))
            assignments(id).last() shouldBe "2|${DEMO_OPERATOR_REF.value}|current|-"
        }
        Then("the same key replays the stored result; the same key with other content → IdempotencyKeyReused") {
            val id = legacyRegistered()
            val k = key()
            succeeded(assign(id, DEMO_OPERATOR_REF, 0, key = k))
            assign(id, DEMO_OPERATOR_REF, 0, key = k) shouldBe AdminCommandResult.Succeeded(id, replayed = true)
            assign(id, OTHER_OPERATOR_REF, 0, key = k) shouldBe AdminCommandResult.IdempotencyKeyReused
            assign(id, DEMO_OPERATOR_REF, 0, key = k, reason = "다른 사유") shouldBe AdminCommandResult.IdempotencyKeyReused
            assignments(id).size shouldBe 1
        }
    }

    Given("T4-16 a history write failure") {
        Then("rolls back the ended row, the new row and the admin_request; a retry with the same key runs for the first time") {
            val id = legacyRegistered()
            succeeded(assign(id, DEMO_OPERATOR_REF, 0))
            val k = key()
            faults.after(MasterFaultPoint.CHANGE_LOG_APPEND) { throw IllegalStateException("injected history failure") }
            shouldThrow<IllegalStateException> { assign(id, OTHER_OPERATOR_REF, 1, key = k) }
            faults.reset()
            assignments(id) shouldBe listOf("1|${DEMO_OPERATOR_REF.value}|current|-")
            requests(k) shouldBe 0
            salesHistory(id).size shouldBe 1
            assign(id, OTHER_OPERATOR_REF, 1, key = k) shouldBe AdminCommandResult.Succeeded(id, replayed = false)
        }
    }

    Given("T4-10 a pending critical-change proposal") {
        Then("an assignment does not change the business version, so the pending proposal still executes") {
            val corp = BusinessFixtures.corporationProfile()
            val id = succeeded(
                businesses.create(
                    CreateBusinessCommand(
                        request(), BusinessRegistrationStatus.REGISTERED, BusinessType.CORPORATION, BusinessFixtures.registrationNumber(), DisplayName("법인 상호"), corp, DEMO_OPERATOR_REF,
                    ),
                ),
            )
            val pid = succeeded(changes.propose(BusinessCriticalChangeCommandFixture.propose(id, 0, "새 법인 상호", corp)))
            succeeded(assign(id, OTHER_OPERATOR_REF, 1))
            version(id) shouldBe 0L
            val digest = text("SELECT content_digest FROM business_change_proposal WHERE proposal_id = ?", pid)!!
            succeeded(changes.applyWithEvidence(BusinessCriticalChangeCommandFixture.apply(id, 0, pid, digest))) shouldBe id
            text("SELECT display_name FROM business WHERE business_id = ?", id) shouldBe "새 법인 상호"
            version(id) shouldBe 1L
            assignments(id).last() shouldBe "2|${OTHER_OPERATOR_REF.value}|current|-"
        }
    }

    Given("T4-20 Application double guard (§4.11)") {
        Then("an admin actor with the Demo seed marker is a defect (no rows, no admin_request); the Demo seed actor may write it") {
            val id = legacyRegistered()
            val k = key()
            shouldThrow<IllegalArgumentException> { assign(id, BusinessSalesManagerRefs.DEMO_SEED, 0, key = k, actor = ActorRef("admin:adm_01JCBZ0000000000000000SM01")) }
            listOf(assignments(id).size.toLong(), requests(k)) shouldBe listOf(0L, 0L)
            succeeded(assign(id, BusinessSalesManagerRefs.DEMO_SEED, 0, actor = ActorRef(BusinessSalesManagerRefs.DEMO_SEED_VALUE)))
            assignments(id) shouldBe listOf("1|system:demo-seed|current|-")
        }
    }

    Given("review m-2: REGISTERED creation / completion roll back together with their assignment and its history row") {
        /** 두 번째 이력 append(= BusinessSalesManagerAssigned — 생성·등록 완료 이력 뒤)에서만 실패를 주입한다. */
        fun failOnSecondHistoryAppend() {
            val appends = java.util.concurrent.atomic.AtomicInteger()
            faults.after(MasterFaultPoint.CHANGE_LOG_APPEND) { if (appends.incrementAndGet() == 2) throw IllegalStateException("injected sales manager history failure") }
        }
        Then("REGISTERED create: no business, no assignment, no history, no admin_request; the same key then succeeds with assignment 1 and required = 1") {
            val number = BusinessFixtures.registrationNumber()
            val k = key()
            fun command() = CreateBusinessCommand(
                request(k), BusinessRegistrationStatus.REGISTERED, BusinessType.INDIVIDUAL, number, DisplayName("롤백 시험"), individualProfile(), DEMO_OPERATOR_REF,
            )
            failOnSecondHistoryAppend()
            shouldThrow<IllegalStateException> { businesses.create(command()) }
            faults.reset()
            listOf(
                count("SELECT COUNT(*) FROM business WHERE registration_number = ?", number.value),
                count("SELECT COUNT(*) FROM business_sales_manager s JOIN business b ON b.business_id = s.business_id WHERE b.registration_number = ?", number.value),
                requests(k),
            ) shouldBe listOf(0L, 0L, 0L)
            val id = succeeded(businesses.create(command()))
            listOf(required(id), assignments(id).size.toString(), salesHistory(id).size.toString()) shouldBe listOf("1", "1", "1")
        }
        Then("complete-registration: the business stays DRAFT with required = 0, no assignment, no admin_request; the same key then succeeds") {
            val id = draft()
            val k = key()
            failOnSecondHistoryAppend()
            shouldThrow<IllegalStateException> { complete(id, DEMO_OPERATOR_REF, key = k) }
            faults.reset()
            listOf(status(id), required(id), version(id).toString(), assignments(id).size.toString(), requests(k).toString(), salesHistory(id).size.toString()) shouldBe
                listOf("DRAFT", "0", "0", "0", "0", "0")
            succeeded(complete(id, DEMO_OPERATOR_REF, key = k)) shouldBe id
            listOf(status(id), required(id), assignments(id).size) shouldBe listOf("REGISTERED", "1", 1)
        }
    }

    Given("review m-3 (T4-09): the business-row lock serializes two assignments with the same expectedCurrent") {
        fun lockWaiters(): Int = MasterDbAccounts.root(container).use { c ->
            c.createStatement().use { st -> st.executeQuery("SELECT COUNT(DISTINCT REQUESTING_ENGINE_TRANSACTION_ID) FROM performance_schema.data_lock_waits").use { rs -> rs.next(); rs.getInt(1) } }
        }
        Then("the first holds the lock until the second really waits on it; the second then sees the committed sequence → BUSINESS_SALES_MANAGER_CHANGED (no 1062, one current row)") {
            repeat(3) { round ->
                val id = legacyRegistered()
                val locked = java.util.concurrent.CountDownLatch(1)
                val release = java.util.concurrent.CountDownLatch(1)
                faults.after(MasterFaultPoint.BUSINESS_LOCK) {
                    if (locked.count > 0) {
                        locked.countDown()
                        release.await(20, java.util.concurrent.TimeUnit.SECONDS)
                    }
                }
                val managers = listOf(DEMO_OPERATOR_REF, OTHER_OPERATOR_REF)
                val all = concurrently(3) { i ->
                    when (i) {
                        2 -> {
                            locked.await(20, java.util.concurrent.TimeUnit.SECONDS)
                            val deadline = System.nanoTime() + 10_000_000_000L
                            while (lockWaiters() < 1) {
                                check(System.nanoTime() < deadline) { "the second assignment never waited on the business row lock" }
                                Thread.sleep(10)
                            }
                            release.countDown()
                            null
                        }
                        else -> {
                            if (i == 1) locked.await(20, java.util.concurrent.TimeUnit.SECONDS)
                            assign(id, managers[i], 0)
                        }
                    }
                }
                faults.reset()
                all[2].getOrThrow()
                val results = all.take(2).map { it.getOrThrow()!! }
                io.kotest.assertions.withClue("round=$round $results") {
                    results[0].shouldBeInstanceOf<AdminCommandResult.Succeeded>()
                    rejected(results[1]) shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
                    count("SELECT COUNT(*) FROM business_sales_manager WHERE business_id = ? AND effective_to IS NULL", id) shouldBe 1
                    assignments(id) shouldBe listOf("1|${DEMO_OPERATOR_REF.value}|current|-")
                    version(id) shouldBe 0L
                }
            }
        }
    }
})
