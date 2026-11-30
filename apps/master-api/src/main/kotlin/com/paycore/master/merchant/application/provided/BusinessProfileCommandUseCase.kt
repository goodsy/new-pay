package com.paycore.master.merchant.application.provided

import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessProfile
import com.paycore.master.merchant.domain.BusinessRegistrationNumber
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.EvidenceRef
import com.paycore.master.merchant.domain.SalesManagerRef

/**
 * 사업자 기본정보 명령(BUSINESS-PROFILE-001 §6.7 — BIZ-1 Application, web은 BIZ-2). 각 명령은 MASTER 로컬 TX 하나(`admin_request` 멱등·업무 변경·`master_change_history`·Outbox).
 * 결과는 기존 [AdminCommandResult] 틀: 성공 reference = businessId, 거절은 저장·재생(중복 거절만 reference = 기존 businessId — D-BIZ-003 응답 요약의 근거).
 * 값 규칙 위반은 저장된 거절이 아니라 `BusinessProfileRuleViolation`(TX 전체 rollback — `admin_request` 0행)이다(C-16).
 */
interface BusinessProfileCommandUseCase {
    /** DRAFT(D-BIZ-002 최소) 또는 REGISTERED로 생성. 같은 번호가 있으면 `BUSINESS_REGISTRATION_NUMBER_DUPLICATE`(reference = 기존 ID). */
    fun create(command: CreateBusinessCommand): AdminCommandResult

    /** 같은 상태 안 수정(전체 교체 — 번호·상태 없음). */
    fun update(command: UpdateBusinessCommand): AdminCommandResult

    /** DRAFT → REGISTERED(보낸 전체 내용 기준 — 같은 내용도 성공, M-1). */
    fun completeRegistration(command: CompleteBusinessRegistrationCommand): AdminCommandResult
}

/**
 * [registrationStatus] = 생성 목표(DRAFT|REGISTERED). [profile]은 요청 순서 그대로(지문은 이 순서 — 저장은 정규 순서).
 * ADMIN-BIZ-UI-FB-001 B4(§4.6 — BR-BIZ-407·422): [salesManager] = REGISTERED 생성의 영업 담당자(필수 — 없으면 저장된 `BUSINESS_SALES_MANAGER_REQUIRED`). DRAFT 생성에는 없다.
 */
data class CreateBusinessCommand(
    val request: AdminRequest,
    val registrationStatus: BusinessRegistrationStatus,
    val businessType: BusinessType,
    val registrationNumber: BusinessRegistrationNumber,
    val displayName: DisplayName,
    val profile: BusinessProfile,
    val salesManager: SalesManagerRef? = null,
    /**
     * BIZ-KYC-CONTACT-001 S2(§6.1·§6.9): 담당자 행마다 본문에 `roles` key가 있었는가(요청 순서, 없는 자리 = false). false 행의 역할은 해석기가 `primary`에서 임시로 정한 값이며
     * TX 안에서 같은 현재 행의 역할을 유지한다([com.paycore.master.merchant.domain.BusinessContact.keepStoredRoles]). 하나라도 true면 지문은 확장 형식(`fp2`). 빈 목록 = 옛 본문.
     */
    val contactRolesGiven: List<Boolean> = emptyList(),
) {
    init {
        require(registrationStatus == BusinessRegistrationStatus.DRAFT || registrationStatus == BusinessRegistrationStatus.REGISTERED) {
            "a business is created as DRAFT or REGISTERED"
        }
        require(salesManager == null || registrationStatus == BusinessRegistrationStatus.REGISTERED) { "a DRAFT creation carries no sales manager" }
    }
}

/** [version] = 상세에서 읽은 기대 version(낙관적 잠금 — 다르면 `BUSINESS_VERSION_CONFLICT`). [reason] = 중요정보 변경 사유(§4.5 — 없으면 null). */
data class UpdateBusinessCommand(
    val request: AdminRequest,
    val businessId: BusinessId,
    val version: Long,
    val reason: BusinessChangeReason?,
    val businessType: BusinessType,
    val displayName: DisplayName,
    val profile: BusinessProfile,
    /** BIZ-CRIT-APPROVAL-001 BR-BIZ-391(R3-m2): 1인 경로 선택 근거 참조. 원문은 `business_change_evidence`에만, 이력 detail은 `evidence=PRESENT|ABSENT`. */
    val evidenceRef: EvidenceRef? = null,
    /**
     * BIZ-KYC-CONTACT-001 S2(§6.1·§6.9): 담당자 행마다 본문에 `roles` key가 있었는가(요청 순서, 없는 자리 = false). false 행의 역할은 해석기가 `primary`에서 임시로 정한 값이며
     * TX 안에서 같은 현재 행의 역할을 유지한다([com.paycore.master.merchant.domain.BusinessContact.keepStoredRoles]). 하나라도 true면 지문은 확장 형식(`fp2`). 빈 목록 = 옛 본문.
     */
    val contactRolesGiven: List<Boolean> = emptyList(),
) {
    init {
        require(version >= 0) { "version must not be negative" }
    }
}

/** 등록 완료(update와 같은 필드 — 목표 = REGISTERED). */
data class CompleteBusinessRegistrationCommand(
    val request: AdminRequest,
    val businessId: BusinessId,
    val version: Long,
    val reason: BusinessChangeReason?,
    val businessType: BusinessType,
    val displayName: DisplayName,
    val profile: BusinessProfile,
    /** BIZ-CRIT-APPROVAL-001 BR-BIZ-391(R3-m2): 1인 경로 선택 근거 참조. 원문은 `business_change_evidence`에만, 이력 detail은 `evidence=PRESENT|ABSENT`. */
    val evidenceRef: EvidenceRef? = null,
    /**
     * ADMIN-BIZ-UI-FB-001 B4(§4.6): 영업 담당자. 없고 현재 배정도 없으면 저장된 `BUSINESS_SALES_MANAGER_REQUIRED`, 있고 현재 배정이 없으면 같은 TX에 배정, 현재 배정과 다르면
     * `BUSINESS_SALES_MANAGER_CHANGED`(교체는 배정 명령으로 — MINOR-A).
     */
    val salesManager: SalesManagerRef? = null,
    /**
     * BIZ-KYC-CONTACT-001 S2(§6.1·§6.9): 담당자 행마다 본문에 `roles` key가 있었는가(요청 순서, 없는 자리 = false). false 행의 역할은 해석기가 `primary`에서 임시로 정한 값이며
     * TX 안에서 같은 현재 행의 역할을 유지한다([com.paycore.master.merchant.domain.BusinessContact.keepStoredRoles]). 하나라도 true면 지문은 확장 형식(`fp2`). 빈 목록 = 옛 본문.
     */
    val contactRolesGiven: List<Boolean> = emptyList(),
) {
    init {
        require(version >= 0) { "version must not be negative" }
    }
}