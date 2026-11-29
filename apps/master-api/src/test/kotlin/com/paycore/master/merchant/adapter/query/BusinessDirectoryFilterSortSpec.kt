package com.paycore.master.merchant.adapter.query

import com.paycore.master.MasterDbAccounts
import com.paycore.master.MasterDbTest
import com.paycore.master.jooq.generated.Tables.BUSINESS
import com.paycore.master.merchant.application.BusinessCommandFixture
import com.paycore.master.merchant.application.MutableMasterClock
import com.paycore.master.merchant.application.OnboardingFixture.request
import com.paycore.master.merchant.application.OnboardingFixture.succeeded
import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.AssignBusinessSalesManagerCommand
import com.paycore.master.merchant.application.provided.BusinessContractCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessContractEventCommand
import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessDirectoryItem
import com.paycore.master.merchant.application.provided.BusinessListContractStatus
import com.paycore.master.merchant.application.provided.BusinessListCursor
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessProfileQueryUseCase
import com.paycore.master.merchant.application.provided.BusinessSalesManagerCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import com.paycore.master.merchant.application.provided.CompleteContractIntakeCommand
import com.paycore.master.merchant.application.provided.ContractIntakeCommandUseCase
import com.paycore.master.merchant.application.provided.MoveContractIntakeCommand
import com.paycore.master.merchant.application.provided.OpenContractIntakeCommand
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.application.required.BusinessDirectoryReader
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessContractTerms
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessProfile
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContractDocumentRef
import com.paycore.master.merchant.domain.ContractIntakeChannel
import com.paycore.master.merchant.domain.ContractIntakeItems
import com.paycore.master.merchant.domain.ContractIntakeKind
import com.paycore.master.merchant.domain.ContractIntakeStatus
import com.paycore.master.merchant.domain.DesiredService
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.SalesManagerRef
import com.paycore.master.merchant.domain.SeoulMidnight
import com.paycore.master.merchant.domain.ServiceKind
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.jooq.DSLContext
import org.testcontainers.mysql.MySQLContainer
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * BIZ-GUIDE-ALIGN-001 S2-1(명세 rev 0.2a §4.1~§4.4·§8.2 — 실제 MySQL 8.4, 데이터는 공식 Use Case로만 만든다):
 * - **T2-02** 정렬 6가지(최초 저장일·수정일·상호 × 오름·내림) × 동률(같은 최초 저장일·같은 수정일·같은 상호) → 사업자 키로 가름, 쪽 크기 2로 끝까지 읽어도 중복·누락 0.
 * - **T2-03(DB)** 값 커서로 이어 읽기 — 최장에 가까운 4바이트 상호, 쪽 경계 동률.
 * - **T2-04** 수정일 기간 KST 경계(00:00 포함·다음 날 00:00 제외), 영업 담당자 배정은 `updated_at`을 바꾸지 않는다(제안 BR-BIZ-447).
 * - **T2-05** 영업 담당자: 현재 배정만, 종료(변경)·해제 배정 제외.
 * - **T2-06** 계약 상태 SQL 판정 = Domain `BusinessContractSummary.of`(같은 판정 시각): 효력 전/유효/정지/정지 해제/해지/만료(경계 ±1ms)/판정 시각보다 늦은 사건(`judgedAt`)/
 *   계약 없음 + 접수 상태/둘 다 없음 — 사업자마다 10개 조건 중 **정확히 하나**에만 걸리고 그것이 Domain 칸 값이다. DB 세션 시간대(+00:00·+09:00·-05:00)를 바꿔도 같은 결과(고정 +09:00 식).
 *   조건 조회(Use Case) 결과 행의 칸 값 = 조건 값. `INTAKE_COMPLETED`는 공식 경로로 만들 수 없다(완료하면 계약이 생긴다) — 10개 판정 중 아무도 걸리지 않음으로만 확인한다.
 * 공유 DB이므로 시험마다 고유 상호 접두를 쓴다. 모든 값은 시험 값이다(운영값 아님).
 */
@MasterDbTest
class BusinessDirectoryFilterSortSpec(
    private val query: BusinessProfileQueryUseCase,
    private val directory: BusinessDirectoryReader,
    private val businesses: BusinessProfileCommandUseCase,
    private val intakes: ContractIntakeCommandUseCase,
    private val contracts: BusinessContractCommandUseCase,
    private val salesManagers: BusinessSalesManagerCommandUseCase,
    private val clock: MutableMasterClock,
    private val dsl: DSLContext,
    private val container: MySQLContainer,
) : BehaviorSpec({

    afterAny { clock.reset() }

    val manager = ActorRef("admin:adm_01JCFL0000000000000000OP01")
    val reason = BusinessChangeReason("목록 정렬 시험")
    fun prefix() = "L" + UUID.randomUUID().toString().take(8) + "-"
    fun ok(result: AdminCommandResult) = succeeded(result)
    fun today(): LocalDate = clock.now().atZone(SeoulMidnight.ZONE).toLocalDate()

    /** 임시저장(DRAFT) 사업자 — 수정이 중요정보 승인 대상이 아니라 수정일만 움직일 수 있다. */
    fun draft(name: String): BusinessId =
        BusinessCommandFixture.withoutMerchants(businesses, name = name, status = BusinessRegistrationStatus.DRAFT).businessId

    fun rename(id: BusinessId, version: Long, name: String) =
        ok(businesses.update(UpdateBusinessCommand(request(), id, version, reason, BusinessType.INDIVIDUAL, DisplayName(name), BusinessProfile.EMPTY)))

    fun walk(filter: BusinessSearchFilter): List<String> = buildList {
        var f = filter
        while (true) {
            val page = query.search(f)
            addAll(page.items.map { it.businessId })
            val next = page.next ?: break
            next.sort shouldBe filter.sort
            next.direction shouldBe filter.direction
            f = f.copy(after = next)
        }
    }

    /** `utf8mb4_0900_bin` 문자 코드 순(code point 비교 — UTF-16 단위 비교와 보충 문자에서 다르다). */
    val byCodePoint = Comparator<String> { a, b ->
        val x = a.codePoints().toArray()
        val y = b.codePoints().toArray()
        (0 until minOf(x.size, y.size)).firstOrNull { x[it] != y[it] }?.let { x[it].compareTo(y[it]) } ?: x.size.compareTo(y.size)
    }

    Given("T2-02 six sort orders with ties, walked two rows per page") {
        Then("each (sort, direction) returns (sort value, business_id) in that direction; ties fall back to business_id; no duplicate or missing row across pages") {
            val p = prefix()
            val t1 = Instant.parse("2026-11-20T01:00:00.000Z")
            val t2 = Instant.parse("2026-11-20T02:00:00.000Z")
            clock.set(t1)
            val a = draft("${p}나0")
            val b = draft("${p}가0") // a와 같은 최초 저장일
            val c = draft("${p}나") // a와 같은 최초 저장일(아래 수정 뒤 a와 같은 상호)
            clock.set(t2)
            val d = draft("${p}B0")
            val e = draft("${p}a") // 영문 대문자가 소문자 앞(문자 코드 순)
            val f = draft("${p}다")
            // 수정일: a·d를 같은 시각에 수정(동률), b는 더 늦게. 수정은 내용이 바뀌어야 한다(같은 내용은 BUSINESS_PROFILE_UNCHANGED).
            clock.set(Instant.parse("2026-11-21T00:00:00.000Z"))
            rename(a, 0, "${p}나")
            rename(d, 0, "${p}B")
            clock.set(Instant.parse("2026-11-22T00:00:00.000Z"))
            rename(b, 0, "${p}가")
            val ids = listOf(a, b, c, d, e, f).map { it.value }
            val items: Map<String, BusinessDirectoryItem> = query.search(BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = 50)).items.associateBy { it.businessId }
            items.keys shouldBe ids.toSet()

            BusinessListSort.entries.forEach { sort ->
                BusinessListSortDirection.entries.forEach { direction ->
                    val value: Comparator<String> = when (sort) {
                        BusinessListSort.CREATED_AT -> compareBy { items.getValue(it).createdAt }
                        BusinessListSort.UPDATED_AT -> compareBy { items.getValue(it).updatedAt }
                        BusinessListSort.DISPLAY_NAME -> Comparator { x, y -> byCodePoint.compare(items.getValue(x).businessName, items.getValue(y).businessName) }
                    }
                    val ascending = value.thenComparing(Comparator.naturalOrder())
                    val expected = ids.sortedWith(if (direction == BusinessListSortDirection.ASC) ascending else ascending.reversed())
                    withClue("$sort/$direction") {
                        val walked = walk(BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = 2, sort = sort, direction = direction))
                        walked shouldBe expected
                        walked.toSet().size shouldBe walked.size
                    }
                }
            }
            // 기본 정렬(제안 BR-BIZ-445 — 사용자 이의 시 되돌림): 최초 저장일 최신순, 동률은 사업자 키 내림차순.
            walk(BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = 2)) shouldBe
                ids.sortedWith(compareByDescending<String> { items.getValue(it).createdAt }.thenByDescending { it })
            // 상호 문자 코드 순: 'B'(U+0042) < 'a'(U+0061) < 한글.
            walk(BusinessSearchFilter(displayNamePrefix = DisplayName(p), sort = BusinessListSort.DISPLAY_NAME, direction = BusinessListSortDirection.ASC)).take(2) shouldBe
                listOf(d.value, e.value)
        }

        Then("T2-03 a name cursor carries the long 4-byte name and continues after a tie at the page boundary") {
            val p = prefix()
            val long = p + "😀".repeat(100 - p.length)
            val x = draft(long)
            val y = draft(long)
            val z = draft("$p😀")
            val first = query.search(BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = 1, sort = BusinessListSort.DISPLAY_NAME, direction = BusinessListSortDirection.DESC))
            first.next!!.key shouldBe BusinessListCursor.Key.Name(long)
            walk(BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = 1, sort = BusinessListSort.DISPLAY_NAME, direction = BusinessListSortDirection.DESC)) shouldBe
                listOf(x.value, y.value).sortedDescending() + z.value
        }
    }

    Given("T2-04 '수정일' (updated_at) KST date range") {
        Then("updatedFrom starts at KST 00:00 and updatedTo covers the whole KST day; a sales manager assignment does not move updated_at (BR-BIZ-447)") {
            val p = prefix()
            clock.set(Instant.parse("2026-10-01T00:00:00.000Z"))
            val late = draft("${p}늦은0")
            val next = draft("${p}다음날0")
            clock.set(Instant.parse("2026-10-09T14:59:59.999Z")) // KST 2026-10-09 23:59:59.999
            rename(late, 0, "${p}늦은")
            clock.set(Instant.parse("2026-10-09T15:00:00.000Z")) // KST 2026-10-10 00:00
            rename(next, 0, "${p}다음날")
            fun range(from: String?, to: String?) = walk(
                BusinessSearchFilter(displayNamePrefix = DisplayName(p), updatedFrom = from?.let(LocalDate::parse), updatedTo = to?.let(LocalDate::parse)),
            )
            range("2026-10-09", "2026-10-09") shouldBe listOf(late.value)
            range("2026-10-10", null) shouldBe listOf(next.value)
            range(null, "2026-10-09") shouldBe listOf(late.value)
            range("2026-10-09", "2026-10-10").toSet() shouldBe setOf(late.value, next.value)
            range("2026-10-01", "2026-10-08").shouldBeEmpty()

            // 배정(사업자 version 불변 — BR-BIZ-419)은 수정일을 바꾸지 않는다.
            clock.set(Instant.parse("2026-10-20T00:00:00.000Z"))
            ok(salesManagers.assign(AssignBusinessSalesManagerCommand(request(), late, BusinessSalesManagerFixtures.OTHER_OPERATOR_REF, 0, null)))
            query.search(BusinessSearchFilter(displayNamePrefix = DisplayName("${p}늦은"))).items.single().updatedAt shouldBe Instant.parse("2026-10-09T14:59:59.999Z")
            range("2026-10-20", null).shouldBeEmpty()
        }
    }

    Given("T2-05 sales manager condition (current assignment only)") {
        Then("the current manager matches; a changed (ended) or released assignment does not") {
            val p = prefix()
            val a = SalesManagerRef("admin:adm_01JCFS0000000000000000SMA1")
            val b = SalesManagerRef("admin:adm_01JCFS0000000000000000SMB1")
            val c = SalesManagerRef("admin:adm_01JCFS0000000000000000SMC1")
            fun assign(id: BusinessId, ref: SalesManagerRef?, expected: Int) = ok(salesManagers.assign(AssignBusinessSalesManagerCommand(request(), id, ref, expected, null)))
            val current = draft("${p}현재").also { assign(it, a, 0) }
            val changed = draft("${p}변경").also { assign(it, b, 0); assign(it, c, 1) }
            val released = draft("${p}해제").also { assign(it, a, 0); assign(it, null, 1) }
            draft("${p}없음")
            fun by(ref: SalesManagerRef) = walk(BusinessSearchFilter(displayNamePrefix = DisplayName(p), salesManager = ref))
            by(a) shouldBe listOf(current.value)
            by(b).shouldBeEmpty()
            by(c) shouldBe listOf(changed.value)
            (released.value in by(a)) shouldBe false
            // BIZ-GUIDE-ALIGN-001 S3-3(D-GOV-032 ③): 영업 담당자 조건은 좁히기만 한다 — 같은 다른 조건의 무조건 결과의 부분집합.
            val unfiltered = walk(BusinessSearchFilter(displayNamePrefix = DisplayName(p))).toSet()
            listOf(a, b, c).forEach { ref -> unfiltered.containsAll(by(ref)) shouldBe true }
        }
    }

    Given("T2-06 contract status: SQL judgement equals the domain judgement at the same instant") {
        Then("every business matches exactly one of the 10 conditions, and it is the domain column value — at several instants incl. ±1 ms boundaries, events later than the instant, any session time zone") {
            val p = prefix()
            val base = Instant.parse("2026-11-26T01:00:00Z") // KST 2026-11-26 10:00
            clock.set(base)
            fun business(name: String) = BusinessCommandFixture.withoutMerchants(businesses, name = "$p$name").businessId
            fun open(id: BusinessId, kind: ContractIntakeKind = ContractIntakeKind.NEW) =
                ok(intakes.open(OpenContractIntakeCommand(request(), id, kind, ContractIntakeItems(today(), ContractIntakeChannel.PHONE, manager, setOf(DesiredService.CARD_AUTH)), null)))
            fun move(id: BusinessId, seq: Int, version: Long, to: ContractIntakeStatus, why: BusinessChangeReason? = null) =
                ok(intakes.move(MoveContractIntakeCommand(request(), id, seq, version, to, why)))
            fun contracted(id: BusinessId, start: LocalDate, end: LocalDate? = null) {
                open(id)
                move(id, 1, 0, ContractIntakeStatus.DOCUMENT_RECEIVED)
                ok(
                    intakes.complete(
                        CompleteContractIntakeCommand(request(), id, 1, 1, ContractDocumentRef("DOC-S2"), BusinessContractTerms(start, end, setOf(ServiceKind.CARD_PG_PAYMENT)), null),
                    ),
                )
            }
            fun completeIntake(id: BusinessId, seq: Int, start: LocalDate, end: LocalDate?) {
                move(id, seq, 0, ContractIntakeStatus.DOCUMENT_RECEIVED)
                ok(
                    intakes.complete(
                        CompleteContractIntakeCommand(request(), id, seq, 1, ContractDocumentRef("DOC-S2"), BusinessContractTerms(start, end, setOf(ServiceKind.CARD_PG_PAYMENT)), null),
                    ),
                )
            }
            fun event(id: BusinessId, expected: Int, kind: String, contractSeq: Int = 1) {
                val command = BusinessContractEventCommand(request(), id, contractSeq, expected, reason, null)
                ok(
                    when (kind) {
                        "suspend" -> contracts.suspend(command)
                        "resume" -> contracts.resume(command)
                        else -> contracts.terminate(command)
                    },
                )
            }
            val start = LocalDate.parse("2026-11-28")
            val startsAt = Instant.parse("2026-11-27T15:00:00Z") // 2026-11-28 00:00 KST
            val end = LocalDate.parse("2026-11-26")
            val expiresAt = Instant.parse("2026-11-26T15:00:00Z") // 2026-11-27 00:00 KST(고정 +09:00)

            business("없음")
            business("상담").also { open(it) }
            business("서류").also { open(it); move(it, 1, 0, ContractIntakeStatus.DOCUMENT_RECEIVED) }
            business("불가").also { open(it); move(it, 1, 0, ContractIntakeStatus.REJECTED, reason) }
            business("유효").also { contracted(it, today()) }
            business("효력전").also { contracted(it, start) }
            business("만료").also { contracted(it, today(), end) }
            business("정지").also { contracted(it, today()); event(it, 0, "suspend") }
            business("효력전정지").also { contracted(it, start); event(it, 0, "suspend") }
            business("해제").also { contracted(it, today()); event(it, 0, "suspend"); event(it, 1, "resume") }
            business("해지").also { contracted(it, today()); event(it, 0, "terminate") }
            business("정지해지").also { contracted(it, today()); event(it, 0, "suspend"); event(it, 1, "terminate") }
            business("변경접수").also { contracted(it, today()); open(it, ContractIntakeKind.CHANGE) }
            // 판정 시각보다 늦은 사건(judgedAt): 효력 전 계약을 정지했다가 효력 시작 5ms 뒤에 해제 — 그보다 이른 판정 시각에도 Domain은 사건 시각으로 판정(유효).
            business("늦은해제").also {
                contracted(it, start)
                event(it, 0, "suspend")
                clock.set(startsAt.plusMillis(5))
                event(it, 1, "resume")
                clock.set(base)
            }
            // 판정 시각보다 늦게 기록된 정지(r1 MINOR-8 — at 뒤·스냅샷 전 커밋 사건): 아래 판정 시각 중 base는 이 정지 시각보다 이르다.
            business("늦은정지").also {
                contracted(it, today())
                clock.set(base.plusSeconds(3_600))
                event(it, 0, "suspend")
                clock.set(base)
            }

            // 리뷰 요청(T2-06 추가 사례 — 공식 Use Case로): (a) 버전 2의 다른 종료일이 만료를 정한다(버전 1 종료일은 먼 미래), (b) 해지된 계약 1 뒤 유효한 계약 2,
            // (c) 정지 중 종료일 지남 → 만료(만료가 정지보다 앞), (d) 해지 + 종료일 지남 → 해지(해지가 만료보다 앞).
            val v2End = LocalDate.parse("2026-11-27")
            val v2ExpiresAt = Instant.parse("2026-11-27T15:00:00Z") // 2026-11-28 00:00 KST
            business("버전2만료").also {
                contracted(it, today(), LocalDate.parse("2026-12-31"))
                open(it, ContractIntakeKind.CHANGE)
                completeIntake(it, 2, LocalDate.parse("2026-11-27"), v2End)
            }
            business("해지후재계약").also {
                contracted(it, today())
                event(it, 0, "terminate")
                open(it)
                completeIntake(it, 2, today(), null)
            }
            business("정지만료").also { contracted(it, today(), end); event(it, 0, "suspend") }
            business("해지만료").also { contracted(it, today(), end); event(it, 0, "terminate") }

            val instants = listOf(
                base, expiresAt.minusMillis(1), expiresAt, expiresAt.plusMillis(1), startsAt.minusMillis(1), startsAt, startsAt.plusMillis(1),
                startsAt.minusSeconds(3_600), v2ExpiresAt.minusMillis(1), v2ExpiresAt,
            )
            val all = BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = 50)
            val seen = mutableSetOf<BusinessListContractStatus>()
            instants.forEach { at ->
                val snapshot = directory.search(all, at)
                snapshot.rows.size shouldBe 19
                val domain = snapshot.rows.associate { row ->
                    val id = BusinessId(row.businessId)
                    row.businessId to BusinessListContractStatus.of(BusinessContractSummary.of(snapshot.latestContracts[id], snapshot.latestIntakeStatuses[id], at))
                }
                val matched = BusinessListContractStatus.entries.associateWith { status -> directory.search(all.copy(contractStatus = status), at).rows.map { it.businessId }.toSet() }
                domain.forEach { (id, expected) ->
                    val hits = matched.filterValues { id in it }.keys
                    withClue("at=$at business=${snapshot.rows.single { it.businessId == id }.businessName.removePrefix(p)}") { hits shouldBe setOf(expected) }
                }
                seen += domain.values
                matched.getValue(BusinessListContractStatus.INTAKE_COMPLETED).shouldBeEmpty()

                // 같은 판정을 DB 세션 시간대만 바꿔 다시 실행 — 고정 +09:00 식이라 결과가 같다(CONVERT_TZ 없음).
                listOf("+00:00", "+09:00", "-05:00").forEach { zone ->
                    MasterDbAccounts.root(container).use { c ->
                        c.createStatement().use { it.execute("USE paycore_master") }
                        c.createStatement().use { it.execute("SET time_zone = '$zone'") }
                        BusinessListContractStatus.entries.forEach { status ->
                            val sql = dsl.renderInlined(
                                dsl.select(BUSINESS.BUSINESS_ID).from(BUSINESS)
                                    .where(BUSINESS.DISPLAY_NAME.like(MasterSqlText.likePrefix(p), MasterSqlText.ESCAPE))
                                    .and(JooqBusinessContractStatusCondition.of(status, at)),
                            )
                            val ids = c.createStatement().use { st -> st.executeQuery(sql).use { rs -> buildSet { while (rs.next()) add(rs.getString(1)) } } }
                            withClue("zone=$zone at=$at status=$status") { ids shouldBe matched.getValue(status) }
                        }
                    }
                }
            }
            // 덮은 경우: 계약 없음 + 접수 3상태, 사업자 계약 5상태(만료 경계·효력 전 경계 포함).
            seen shouldBe BusinessListContractStatus.entries.toSet() - BusinessListContractStatus.INTAKE_COMPLETED

            // 경계 단언(대표 사례): 만료는 종료일 다음 날 00:00 KST부터, 효력 전은 시작일 00:00 KST 전까지, 늦은 해제는 이른 판정 시각에도 유효.
            fun statusOf(name: String, at: Instant) = directory.search(all.copy(displayNamePrefix = DisplayName("$p$name")), at).let { s ->
                val row = s.rows.single { it.businessName == "$p$name" }
                BusinessListContractStatus.of(BusinessContractSummary.of(s.latestContracts[BusinessId(row.businessId)], s.latestIntakeStatuses[BusinessId(row.businessId)], at))
            }
            statusOf("만료", expiresAt.minusMillis(1)) shouldBe BusinessListContractStatus.CONTRACT_ACTIVE
            statusOf("만료", expiresAt) shouldBe BusinessListContractStatus.CONTRACT_EXPIRED
            statusOf("효력전", startsAt.minusMillis(1)) shouldBe BusinessListContractStatus.CONTRACT_NOT_YET_EFFECTIVE
            statusOf("효력전", startsAt) shouldBe BusinessListContractStatus.CONTRACT_ACTIVE
            statusOf("늦은해제", startsAt.minusSeconds(3_600)) shouldBe BusinessListContractStatus.CONTRACT_ACTIVE
            statusOf("늦은정지", base) shouldBe BusinessListContractStatus.CONTRACT_SUSPENDED
            statusOf("버전2만료", v2ExpiresAt.minusMillis(1)) shouldBe BusinessListContractStatus.CONTRACT_ACTIVE
            statusOf("버전2만료", v2ExpiresAt) shouldBe BusinessListContractStatus.CONTRACT_EXPIRED
            statusOf("해지후재계약", base) shouldBe BusinessListContractStatus.CONTRACT_ACTIVE
            statusOf("정지만료", expiresAt.minusMillis(1)) shouldBe BusinessListContractStatus.CONTRACT_SUSPENDED
            statusOf("정지만료", expiresAt) shouldBe BusinessListContractStatus.CONTRACT_EXPIRED
            statusOf("해지만료", expiresAt) shouldBe BusinessListContractStatus.CONTRACT_TERMINATED
        }

        Then("the Use Case: rows found by a contract status condition carry that status in their column (same instant before the query)") {
            val p = prefix()
            clock.set(Instant.parse("2026-11-26T01:00:00Z"))
            val active = BusinessCommandFixture.withoutMerchants(businesses, name = "${p}유효").businessId.also { id ->
                ok(intakes.open(OpenContractIntakeCommand(request(), id, ContractIntakeKind.NEW, ContractIntakeItems(today(), ContractIntakeChannel.PHONE, manager, setOf(DesiredService.CARD_AUTH)), null)))
                ok(intakes.move(MoveContractIntakeCommand(request(), id, 1, 0, ContractIntakeStatus.DOCUMENT_RECEIVED, null)))
                ok(
                    intakes.complete(
                        CompleteContractIntakeCommand(request(), id, 1, 1, ContractDocumentRef("DOC-S2"), BusinessContractTerms(today(), null, setOf(ServiceKind.CARD_PG_PAYMENT)), null),
                    ),
                )
            }
            val none = BusinessCommandFixture.withoutMerchants(businesses, name = "${p}없음").businessId
            BusinessListContractStatus.entries.forEach { status ->
                val page = query.search(BusinessSearchFilter(displayNamePrefix = DisplayName(p), contractStatus = status))
                withClue(status) {
                    page.items.forEach { status.matches(it.contractSummary) shouldBe true }
                    page.items.map { it.businessId } shouldContainExactlyInAnyOrder when (status) {
                        BusinessListContractStatus.CONTRACT_ACTIVE -> listOf(active.value)
                        BusinessListContractStatus.NONE -> listOf(none.value)
                        else -> emptyList()
                    }
                }
            }
        }
    }
})
