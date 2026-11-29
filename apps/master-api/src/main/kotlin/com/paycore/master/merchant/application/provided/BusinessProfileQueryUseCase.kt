package com.paycore.master.merchant.application.provided

import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessRegistrationNumber
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.SalesManagerRef
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 사업자 조회(BUSINESS-PROFILE-001 §6.2~§6.5·§6.7 — BIZ-2, CQRS 조회 측). 구현은 Application Query Service가 required `…Reader`(jOOQ `adapter.query`, 읽기 전용 TX)에
 * 위임한다 — web adapter는 이 Use Case만 부른다(r-2, ArchUnit `webAdapterUsesOnlyApplication`). 권한·감사·조회 창은 호출자(ADMIN — 서명 채널 뒤, BIZ-3)가 맡는다.
 *
 * 노출(§9, D-BIZ-006 ②): 사업자등록번호는 원문 10자리(BRN-UNMASK-001 — D-BIZ-007: 조회 응답 원문 10자리, 응답 필드 `registrationNumber`). 목록은 대표자 이름 **원문**을 담고
 * (ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ①: 역할별 마스킹·목록 조회 감사는 ADMIN), 번호 조회·중복 요약에는 개인정보가 없으며, 상세만 대표자·담당자 이름·전화·이메일·주소·법인등록번호 원문을 담는다.
 * 이력은 저장된 마스킹 값 그대로다(D-BIZ-007 — 감사·이력·로그는 마스킹 유지).
 */
interface BusinessProfileQueryUseCase {
    /** 목록·검색(§6.2 — BIZ-GUIDE-ALIGN-001 S2: 정렬 3기준 × 방향, 값 커서 keyset, 기본 최초 저장일 최신순). 가맹점 0개 사업자도 나온다. */
    fun search(filter: BusinessSearchFilter): BusinessDirectoryPage

    /**
     * 목록 내보내기 읽기(BIZ-GUIDE-ALIGN-001 §6.2 — 제안 BR-BIZ-461): 목록과 같은 조건·정렬로 **한 읽기 TX·한 판정 시각**에서 `limit + 1`행을 읽는다. 넘으면 `more = true`·항목 없음.
     * 항목은 MASTER에서 가린 내보내기 전용 모양([BusinessExportItem]). 감사·권한·한도는 ADMIN.
     */
    fun export(filter: BusinessExportFilter): BusinessExportPage

    /** 번호 정확 일치(§6.3 — 합친 MERCHANT-BIZ-LOOKUP-001, UNIQUE라 0/1). 찾음·못 찾음 같은 모양(목록 길이만 다르다). */
    fun lookup(number: BusinessRegistrationNumber): List<BusinessSummary>

    /**
     * MERCHANT-FLOW-001 FLOW-2d([rev 0.4f 후속] — Coordinator 결정 (a)): 번호 조회 결과에 싣는 최신 사업자 계약 상태(조회 시각 MASTER 시계로 Domain 계산 — 섹션과 같은 식).
     * 계약 없음 = null. **표시용 안내** — 가맹점 등록 판정은 등록 명령의 관문이 최종이다(§4B.8).
     */
    fun businessContractStatus(businessId: BusinessId): String?

    /** 상세(§6.4 — 현재 행만). 없으면 null. */
    fun detail(businessId: BusinessId): BusinessDetailView?

    /** 변경 이력 한 쪽(§6.5 — `afterSeq` 초과 오름차순, [BusinessHistoryPage.PAGE_SIZE]행). 사업자가 없으면 null. */
    fun history(businessId: BusinessId, afterSeq: Long): BusinessHistoryPage?

    /**
     * 중복 거절의 기존 사업자 요약(§6.7 D-BIZ-003·C-14 — 저장된 거절 reference로 TX 밖에서 읽는다). 없으면 null(삭제 경로가 없으므로 결함 — 호출자는 503, m-1).
     */
    fun existingSummary(businessId: BusinessId): BusinessSummary?

    /**
     * 사업자 상세 '계약 진행' 섹션(MERCHANT-FLOW-001 FLOW-1 — 읽기 전용). 사업자가 없으면 null. 열람 감사는 사업자 상세 열람 감사에 포함한다(ADMIN — D-FLOW-004 ④).
     */
    fun contractIntakes(businessId: BusinessId): ContractIntakeSectionView?
}

/**
 * 목록 검색 조건(§6.2 — 모두 선택). [displayNamePrefix]는 상호 **앞부분** 일치(C-5), [createdFrom]·[createdTo]는 KST 달력 날짜(양끝 포함 — [createdAtFrom]·[createdAtBefore]가
 * Asia/Seoul 00:00 경계의 순간). 번호 필드는 없다(번호 검색은 [BusinessProfileQueryUseCase.lookup]만 — C-6). `limit` 1..[MAX_LIMIT].
 *
 * BIZ-GUIDE-ALIGN-001 S2(D-GOV-030 ⑫ — BR-BIZ-432·433, 제안 BR-BIZ-444~448):
 * - 정렬 [sort]·[direction](기본 최초 저장일 최신순 = `(created_at, business_id) DESC` — 제안 BR-BIZ-445), keyset = 값 커서 [after](같은 정렬·방향의 커서만 — 다르면 생성 거부).
 * - [updatedFrom]·[updatedTo] = '수정일'(`business.updated_at`) KST 날짜 기간(최초 저장일과 같은 규칙 — 제안 BR-BIZ-447), [contractStatus] = 목록 '계약 상태' 칸 값 하나(제안 BR-BIZ-446),
 *   [salesManager] = 현재 배정(`effective_to IS NULL`)의 영업 담당자 참조 일치(제안 BR-BIZ-448 — 관리 채널 형식 `admin:adm_<ULID>`만).
 */
data class BusinessSearchFilter(
    val displayNamePrefix: DisplayName? = null,
    val businessType: BusinessType? = null,
    val registrationStatus: BusinessRegistrationStatus? = null,
    val createdFrom: LocalDate? = null,
    val createdTo: LocalDate? = null,
    val after: BusinessListCursor? = null,
    val limit: Int = DEFAULT_LIMIT,
    val sort: BusinessListSort = BusinessListSort.CREATED_AT,
    val direction: BusinessListSortDirection = BusinessListSortDirection.DESC,
    val updatedFrom: LocalDate? = null,
    val updatedTo: LocalDate? = null,
    val contractStatus: BusinessListContractStatus? = null,
    val salesManager: SalesManagerRef? = null,
) {
    init {
        require(limit in 1..MAX_LIMIT) { "limit must be within 1..$MAX_LIMIT" }
        require(createdFrom == null || createdTo == null || !createdFrom.isAfter(createdTo)) { "createdFrom must not be after createdTo" }
        require(updatedFrom == null || updatedTo == null || !updatedFrom.isAfter(updatedTo)) { "updatedFrom must not be after updatedTo" }
        require(after == null || (after.sort == sort && after.direction == direction)) { "the cursor belongs to another sort" }
        require(salesManager == null || SalesManagerReferenceFormat.ADMIN_ACCOUNT.matches(salesManager.value)) { "salesManager must be an ADMIN account reference" }
    }

    /** 조건·정렬 부분(BIZ-GUIDE-ALIGN-001 §6.2 — 내보내기와 같은 SQL 조건·정렬을 만든다). */
    val criteria: BusinessListCriteria
        get() = BusinessListCriteria(
            displayNamePrefix, businessType, registrationStatus, createdFrom, createdTo, sort, direction, updatedFrom, updatedTo, contractStatus, salesManager,
        )

    /** 포함 하한 = createdFrom의 KST 00:00. */
    val createdAtFrom: Instant? get() = createdFrom?.let(::startOf)

    /** 제외 상한 = createdTo 다음 날의 KST 00:00(그 날 끝 포함). */
    val createdAtBefore: Instant? get() = createdTo?.plusDays(1)?.let(::startOf)

    /** 포함 하한 = updatedFrom의 KST 00:00. */
    val updatedAtFrom: Instant? get() = updatedFrom?.let(::startOf)

    /** 제외 상한 = updatedTo 다음 날의 KST 00:00(그 날 끝 포함). */
    val updatedAtBefore: Instant? get() = updatedTo?.plusDays(1)?.let(::startOf)

    /** 로그에 상호 접두·커서 상호를 남기지 않는다(L-3 — 개인사업자 상호에 이름이 있을 수 있다). */
    override fun toString(): String =
        "BusinessSearchFilter(displayNamePrefix=${if (displayNamePrefix == null) "null" else "***"}, businessType=$businessType, registrationStatus=$registrationStatus, " +
            "createdFrom=$createdFrom, createdTo=$createdTo, after=$after, limit=$limit, sort=$sort, direction=$direction, updatedFrom=$updatedFrom, updatedTo=$updatedTo, " +
            "contractStatus=$contractStatus, salesManager=${salesManager?.value})"

    private fun startOf(date: LocalDate): Instant = date.atStartOfDay(KST).toInstant()

    companion object {
        const val DEFAULT_LIMIT = 20
        const val MAX_LIMIT = 50
        val KST: ZoneId = ZoneId.of("Asia/Seoul")
    }
}

/** 목록 한 쪽. [next] = 다음 쪽이 있을 때 마지막 항목 자리의 값 커서(BIZ-GUIDE-ALIGN-001 §4.2 — 요청과 같은 정렬·방향). */
data class BusinessDirectoryPage(val items: List<BusinessDirectoryItem>, val next: BusinessListCursor?)

/**
 * 목록 항목(§6.2). 등록번호 원문(D-BIZ-007), 연락처 없음 — [representativeName]은 현재 첫 순서 대표자 이름 **원문**(없으면 null — ADMIN-BIZ-UI-FB-001 B3, D-GOV-028 ①).
 * ADMIN-BIZ-UI-FB-001 B2: [contractSummary] = '계약 상태' 칸(표시용 — [BusinessContractSummary]), [createdAt] = '최초 저장일'(D-GOV-008 ② — `business.created_at`).
 */
data class BusinessDirectoryItem(
    val businessId: String,
    val businessName: String,
    val registrationNumber: String,
    val businessType: String?,
    val registrationStatus: String,
    val verificationStatus: String,
    val representativeName: String?,
    val representativeCount: Long,
    val merchantCount: Long,
    val contractSummary: BusinessContractSummary,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** 로그 마스킹 유지(D-BIZ-007·BR-BIZ-043) — 번호는 [registrationNumberLogText], 대표자 이름은 [representativeNameLogText]. */
    override fun toString(): String =
        "BusinessDirectoryItem(businessId=$businessId, businessName=$businessName, registrationNumber=${registrationNumberLogText(registrationNumber)}, " +
            "businessType=$businessType, registrationStatus=$registrationStatus, verificationStatus=$verificationStatus, representativeName=${representativeNameLogText(representativeName)}, " +
            "representativeCount=$representativeCount, merchantCount=$merchantCount, contractSummary=$contractSummary, createdAt=$createdAt, updatedAt=$updatedAt)"
}

/**
 * 번호 조회 항목·중복 요약(§6.3·§6.7 — 상호·원문 번호(D-BIZ-007)·내부 키(화면 미표시 — D-BIZLOOKUP-001)·등록 상태(D-BIZ-006 ③)).
 * BIZ-GUIDE-ALIGN-001 S3(D-GOV-030 ⑬ — BR-BIZ-436, 제안 BR-BIZ-450): [merchantCount] = 그 사업자의 가맹점 수(**종료 포함** — 목록 '가맹점 수'와 같은 식, BR-BIZ-312). 중복 `existing`은
 * 저장되지 않고 TX 밖에서 다시 읽으므로 재생에도 최신 수다(지문 불변).
 */
data class BusinessSummary(
    val businessId: String,
    val businessName: String,
    val registrationNumber: String,
    val registrationStatus: String,
    val merchantCount: Long,
) {
    init {
        require(merchantCount >= 0) { "merchantCount must not be negative" }
    }

    /** 로그 마스킹 유지(D-BIZ-007) — 번호는 [registrationNumberLogText]. */
    override fun toString(): String =
        "BusinessSummary(businessId=$businessId, businessName=$businessName, registrationNumber=${registrationNumberLogText(registrationNumber)}, " +
            "registrationStatus=$registrationStatus, merchantCount=$merchantCount)"
}
