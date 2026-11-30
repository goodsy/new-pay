package com.paycore.master.merchant.application.provided

import java.time.Instant
import java.time.LocalDate

/**
 * 사업자 상세(BUSINESS-PROFILE-001 §6.4 — 현재 행만, 표시 순서대로). **개인정보·법인등록번호는 원문**(D-BIZ-006 ② — 상세·수정 화면 전용, 열람 감사·조회 창은 ADMIN BIZ-3).
 * 사업자등록번호는 원문 10자리(BRN-UNMASK-001 — D-BIZ-007: 조회 응답 원문 10자리, 응답 필드 `registrationNumber` — v2 계약). [BusinessBlock.version]은 수정 요청의 기대값(낙관적 잠금).
 * 업태·종목은 업태 → 종목, 각 유형 안 순서. 주소는 사업장 → 실사업장.
 * ADMIN-BIZ-UI-FB-001 B4(§4.3·§4.7): [BusinessBlock.registeredBy] = 등록 담당자 원 참조(`business.created_by` — ADMIN이 화면 응답에서 계정 키를 지우고 표시명으로 바꾼다), [salesManager] =
 * 현재 영업 담당자(없으면 null — 원 참조·순번·시작 시각), [latestAssignmentSeq] = 종료 행 포함 최신 배정 순번(배정 명령의 `expectedCurrent` 값, 없으면 0), [salesManagerRequired] =
 * 새 등록 완료부터 필수 표시(해제 가능 여부 — BR-BIZ-423).
 */
data class BusinessDetailView(
    val business: BusinessBlock,
    val registration: RegistrationBlock,
    val representatives: List<Representative>,
    val categories: List<Category>,
    val addresses: List<Address>,
    val contacts: List<Contact>,
    val salesManager: SalesManager?,
    val latestAssignmentSeq: Int,
    val salesManagerRequired: Boolean,
) {
    data class BusinessBlock(
        val businessId: String,
        val businessName: String,
        val registrationNumber: String,
        val businessType: String?,
        val registrationStatus: String,
        val verificationStatus: String,
        val lifecycle: String,
        val version: Long,
        val createdAt: Instant,
        val updatedAt: Instant,
        val merchantCount: Long,
        val registeredBy: String,
    ) {
        /** 로그 마스킹 유지(D-BIZ-007) — 번호는 [registrationNumberLogText]. */
        override fun toString(): String =
            "BusinessBlock(businessId=$businessId, businessName=$businessName, registrationNumber=${registrationNumberLogText(registrationNumber)}, " +
                "businessType=$businessType, registrationStatus=$registrationStatus, verificationStatus=$verificationStatus, lifecycle=$lifecycle, version=$version, " +
                "createdAt=$createdAt, updatedAt=$updatedAt, merchantCount=$merchantCount, registeredBy=****)"
    }

    data class RegistrationBlock(
        val corporateRegistrationNumber: String?,
        val openingDate: LocalDate?,
        val countryCode: String,
        val englishName: String?,
        val phoneNumber: String?,
        val email: String?,
    )

    data class Representative(val name: String, val representativeType: String)

    data class Category(val categoryType: String, val name: String)

    data class Address(val addressType: String, val postalCode: String, val baseAddress: String, val detailAddress: String?)

    /** 업무 담당자(BIZ-KYC-CONTACT-001 S2): [roles] = 역할 이름(정규 순서 — 주 담당자·계약·정산·기술·보안), [primary] = 호환 파생(PRIMARY 포함). */
    data class Contact(val name: String, val email: String, val phoneNumber: String, val primary: Boolean, val roles: List<String>)

    /** 현재 영업 담당자(원 참조 — 계정 키는 ADMIN 투영에서만 제거, toString에 싣지 않는다). */
    data class SalesManager(val managerRef: String, val assignmentSeq: Int, val since: Instant) {
        override fun toString(): String = "SalesManager(assignmentSeq=$assignmentSeq, since=$since)"
    }

    /** 개인정보를 출력하지 않는다(로그·예외에 상세가 섞여도 원문이 나가지 않게). */
    override fun toString(): String = "BusinessDetailView(businessId=${business.businessId})"
}
