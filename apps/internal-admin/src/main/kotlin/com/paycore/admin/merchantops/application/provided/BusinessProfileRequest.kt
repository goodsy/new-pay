package com.paycore.admin.merchantops.application.provided

/**
 * 화면 → ADMIN 사업자 명령 입력(BUSINESS-PROFILE-001 §7.1 — MASTER §6.6 본문과 같은 필드 + `submissionId`, "모든 key 필수·선택 null"). 구조(key 집합·자료형·목록 전체 상한)는 adapter가
 * 엄격 해석했고, 값 규칙(§4.2·§4.3)은 Use Case가 `BusinessProfileInputRules`로 검사한다(즉시 안내용 복제 — 권위는 MASTER, C-10 선례).
 * 모든 toString은 값을 가린다(개인정보·사업자등록번호 — 로그·예외 비노출).
 */
sealed interface BusinessProfileRequest {
    val operation: BusinessProfileOperation
    val submissionId: String
    val content: BusinessProfileContent

    /** 생성 — 목표 상태 [registrationStatus](DRAFT·REGISTERED만 — 그 밖은 adapter가 구조 위반으로 거절). */
    class Create(
        override val submissionId: String,
        val registrationStatus: String,
        val registrationNumber: String,
        override val content: BusinessProfileContent,
        /** ADMIN-BIZ-UI-FB-001 B4(§4.6): REGISTERED 생성의 영업 담당자(화면 불투명 참조를 푼 결과 — 없으면 null, DRAFT 생성은 항상 null). */
        val salesManager: SalesManagerChoice? = null,
    ) : BusinessProfileRequest {
        init {
            require(salesManager == null || registrationStatus == "REGISTERED") { "a sales manager is sent only with a REGISTERED creation" }
            require(salesManager != SalesManagerChoice.Release) { "a creation cannot release a sales manager" }
        }

        override val operation: BusinessProfileOperation get() = BusinessProfileOperation.CREATE

        override fun toString(): String = "BusinessProfileRequest.Create(status=$registrationStatus, ***)"

        /** BIZ-GUIDE-ALIGN-001 §3.1: 번호만 바꾼 사본(ADMIN 입구 정규화 — 그 밖 값은 그대로). */
        fun withRegistrationNumber(number: String): Create = Create(submissionId, registrationStatus, number, content, salesManager)
    }

    /** 수정·등록 완료 — 대상 [businessId]는 경로, [version]은 상세의 기대값(JSON 정수 ≥ 0), [reason]은 변경 사유(선택 — 중요정보 변경이면 MASTER가 필수로 판정). */
    class Change(
        override val operation: BusinessProfileOperation,
        val businessId: String,
        override val submissionId: String,
        val version: Long,
        val reason: String?,
        override val content: BusinessProfileContent,
        /** BIZ-CRIT-APPROVAL-001 BR-BIZ-391: 1인 경로 선택 근거 참조(없으면 null — MASTER 본문에 key를 보내지 않는다). 감사에는 있음 표시만. */
        val evidenceRef: String? = null,
        /** ADMIN-BIZ-UI-FB-001 B4(§4.6): 등록 완료의 영업 담당자(없으면 null — MASTER 본문에 key를 보내지 않아 지문이 배포 전과 같다, MINOR-B). 수정에는 없다. */
        val salesManager: SalesManagerChoice? = null,
    ) : BusinessProfileRequest {
        init {
            require(operation != BusinessProfileOperation.CREATE) { "a change is an update or a registration completion" }
            require(salesManager == null || operation == BusinessProfileOperation.COMPLETE_REGISTRATION) { "a sales manager is sent only with a registration completion" }
            require(salesManager != SalesManagerChoice.Release) { "a registration completion cannot release a sales manager" }
        }

        override fun toString(): String = "BusinessProfileRequest.Change(operation=$operation, version=$version, ***)"
    }
}

/** 사업자 내용(구분·상호·등록정보·네 목록 — 요청 순서 그대로). */
class BusinessProfileContent(
    val businessType: String,
    val displayName: String,
    val registration: BusinessRegistrationInput,
    val representatives: List<BusinessRepresentativeInput>,
    val categories: List<BusinessCategoryInput>,
    val addresses: List<BusinessAddressInput>,
    val contacts: List<BusinessContactInput>,
) {
    override fun toString(): String = "BusinessProfileContent(***)"
}

class BusinessRegistrationInput(
    val corporateRegistrationNumber: String?,
    val openingDate: String?,
    val countryCode: String,
    val englishName: String?,
    val phoneNumber: String?,
    val email: String?,
) {
    override fun toString(): String = "BusinessRegistrationInput(***)"
}

class BusinessRepresentativeInput(val name: String, val representativeType: String) {
    override fun toString(): String = "BusinessRepresentativeInput(***)"
}

class BusinessCategoryInput(val categoryType: String, val name: String) {
    override fun toString(): String = "BusinessCategoryInput(***)"
}

class BusinessAddressInput(val addressType: String, val postalCode: String, val baseAddress: String, val detailAddress: String?) {
    override fun toString(): String = "BusinessAddressInput(***)"
}

/**
 * 업무 담당자 입력(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤⑥). [roles] = 본문 `roles`(역할 이름 — 집합, 순서 무관) 또는 null(key 없음 — 옛 본문: MASTER가 같은 현재 행의 역할을 유지하거나
 * `primary`에서 정한다, §6.1). MASTER 본문에는 [roles]가 있을 때만 `roles` key를 보낸다.
 */
class BusinessContactInput(val name: String, val email: String, val phoneNumber: String, val primary: Boolean, val roles: List<String>? = null) {
    override fun toString(): String = "BusinessContactInput(***)"
}

/**
 * ADMIN-BIZ-UI-FB-001 B4(§4.5·§4.6): 화면이 고른 영업 담당자(불투명 참조 — D-GOV-024 방식)를 웹 adapter가 이 세션 대응표로 푼 결과. 계정 키는 서버 안에서만 쓴다.
 * - [Account]: 풀린 계정 키(`adm_<ULID>`) — Use Case가 ACTIVE + OPERATOR를 다시 본다(아니면 `salesManager NOT_ALLOWED`).
 * - [Unresolved]: 참조를 풀지 못함(세션·만료·옛 목록·형식) → `salesManager NOT_ALLOWED`(MASTER 미호출, fail-closed).
 * - [Release]: 해제(배정 명령만 — JSON null).
 */
sealed interface SalesManagerChoice {
    data class Account(val actorId: String) : SalesManagerChoice {
        override fun toString(): String = "Account(***)"
    }

    data object Unresolved : SalesManagerChoice

    data object Release : SalesManagerChoice
}

/**
 * 영업 담당자 배정 명령 입력(§4.5 — 화면 → ADMIN). [expectedCurrent]는 상세의 `latestAssignmentSeq`(종료 포함 최신 순번 — 0 이상), [reason]은 '사유 및 비고'(선택),
 * [submissionId]는 멱등 키 재료(같은 값 재전송 = 같은 MASTER 키 → 저장 결과 재생). toString은 값을 가린다.
 */
class SalesManagerAssignRequest(
    val businessId: String,
    val submissionId: String,
    val manager: SalesManagerChoice,
    val expectedCurrent: Long,
    val reason: String?,
) {
    override fun toString(): String = "SalesManagerAssignRequest(expectedCurrent=$expectedCurrent, ***)"
}
