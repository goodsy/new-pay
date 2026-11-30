package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.CompleteBusinessRegistrationCommand
import com.paycore.master.merchant.application.provided.CreateBusinessCommand
import com.paycore.master.merchant.application.provided.ProposeBusinessCriticalChangeCommand
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.domain.BusinessProfile

/**
 * 사업자 명령의 멱등 지문 필드 평탄화(BUSINESS-PROFILE-001 §6.7·C-9 — `AdminCommandExecutor.fingerprintOf`의 canonical 입력). 고정 순서:
 * 공통(멱등키·행위자·상관 ID) 제외 명령 필드 → 등록정보 6필드 → 목록마다 **개수** + 행별 필드(요청 순서 그대로). null은 그대로 null(`~`).
 * 개수 접두라 목록 경계가 모호하지 않다(대표자 1행 vs 2행이 같은 연결 문자열이 되지 않는다). 같은 내용·다른 목록 순서는 다른 지문(같은 키 → 409).
 * 이 입력에는 번호·개인정보가 들어간다 — SEC-BIZ-001(D-MOPS-010 ②·D-GOV-001 ②)부터 저장 지문은 canonical 전체의 MASTER 비밀 키 HMAC(`h1:`)이라 키 없이 DB 행만으로 대입 확인을
 * 할 수 없다(L-13 해소 — 키 보관·교체는 LIVE Gate L-23). HMAC 전 `m1:` 행은 Demo에서만 호환 비교(L-25). 지문은 로그·응답에 나가지 않는다.
 */
internal object BusinessCommandFingerprintFields {

    /**
     * ADMIN-BIZ-UI-FB-001 B4(§4.6 MINOR-B·MINOR-E — 지문 호환): 영업 담당자가 **있을 때만** 끝에 붙인다(생성에는 다른 선택 필드가 없다) — 없는 요청은 배포 전과 바이트가 같은 canonical 입력
     * (배포를 건너 같은 키 재전송 = 재생), 있는 요청은 필드가 하나 더 있어 다르다(같은 키·다른 담당자 = 409).
     */
    fun of(command: CreateBusinessCommand): List<String?> {
        val body = listOf(command.registrationStatus.name, command.businessType.name, command.registrationNumber.value, command.displayName.value) + profile(command.profile)
        if (!extended(command.contactRolesGiven)) return body + listOfNotNull(command.salesManager?.value)
        return body + listOf(command.salesManager?.value) + extension(command.profile, command.contactRolesGiven)
    }

    /**
     * BIZ-CRIT-APPROVAL-001 BR-BIZ-391: 선택 근거 참조는 **있을 때만** 끝에 붙인다 — 근거 없는 요청의 지문은 이전과 같은 바이트(이미 저장된 `admin_request` 재생 호환), 근거 있는 요청은
     * 필드가 하나 더 있어 다르다(목록 개수 접두가 경계를 정하므로 모호하지 않다). 같은 키·다른 근거 = 409.
     */
    fun of(command: UpdateBusinessCommand): List<String?> {
        val body = listOf(command.businessId.value, command.version.toString(), command.reason?.value, command.businessType.name, command.displayName.value) +
            profile(command.profile)
        if (!extended(command.contactRolesGiven)) return body + listOfNotNull(command.evidenceRef?.value)
        return body + listOf(command.evidenceRef?.value) + extension(command.profile, command.contactRolesGiven)
    }

    /**
     * 등록 완료: 영업 담당자가 없으면 수정과 같은 꼴(근거가 있을 때만 끝에 — 배포 전 바이트 그대로). 담당자가 있으면(ADMIN-BIZ-UI-FB-001 B4 MINOR-E) **근거 자리를 항상 먼저 내고**
     * (없으면 null `~`) 그다음 담당자 — `(근거 X, 담당자 없음)`과 `(근거 없음, 담당자 X와 같은 문자열 자리)`가 같은 canonical 바이트가 되지 않는다(필드 수·`~` 자리가 다르다).
     */
    fun of(command: CompleteBusinessRegistrationCommand): List<String?> {
        val base = listOf(command.businessId.value, command.version.toString(), command.reason?.value, command.businessType.name, command.displayName.value) +
            profile(command.profile)
        if (extended(command.contactRolesGiven)) {
            return base + listOf(command.evidenceRef?.value, command.salesManager?.value) + extension(command.profile, command.contactRolesGiven)
        }
        val manager = command.salesManager ?: return base + listOfNotNull(command.evidenceRef?.value)
        return base + listOf(command.evidenceRef?.value, manager.value)
    }

    /** BIZ-CRIT-APPROVAL-001 §5.1 제안: 대상·version·사유·근거 참조(필수 — 본체 4번째 자리)·내용. 선택 꼬리가 없다 → 확장 형식이면 본체 바로 뒤에 표지(rev 0.3a MINOR-2). */
    fun of(command: ProposeBusinessCriticalChangeCommand): List<String?> {
        val body = listOf(
            command.businessId.value, command.version.toString(), command.reason?.value, command.evidenceRef.value, command.businessType.name, command.displayName.value,
        ) + profile(command.profile)
        return if (extended(command.contactRolesGiven)) body + extension(command.profile, command.contactRolesGiven) else body
    }

    /** 확장 표지(§6.9 1번). */
    const val EXTENSION_MARKER = "fp2"
    private const val KEY_ABSENT = "A"
    private const val KEY_PRESENT = "P"

    /** S2 확장 형식을 쓰는가: 새 key(`roles`)가 하나라도 있으면. 없으면 옛 목록 그대로(옛 바이트 — 배포를 건넌 재전송 = 재생). */
    private fun extended(rolesGiven: List<Boolean>): Boolean = rolesGiven.any { it }

    /**
     * BIZ-KYC-CONTACT-001 §6.9 확장 구역(rev 0.3a MINOR-2 — 꼬리 고정 자리는 호출자가 앞에 낸다): 표지 → 업종 4자리 → 대표자 수 + 행마다 9자리 → 담당자 수 + 행마다 `rolesKey`·`roleCount` + 역할.
     * **S2부터 모든 자리를 낸다** — 업종·대표자 새 key는 아직 받지 않으므로 업종 = `A ~ ~ ~`, 대표자 행 = `A` + `~` 8개(S3·S4가 key 없는 본문에 같은 자리를 내면 바이트 불변).
     * 대표자 수·담당자 수는 본체 수와 같다. 역할은 정규 순서(enum 선언 순서 — 집합이라 입력 순서 무관).
     */
    private fun extension(p: BusinessProfile, rolesGiven: List<Boolean>): List<String?> = buildList {
        add(EXTENSION_MARKER)
        add(KEY_ABSENT); add(null); add(null); add(null)
        add(p.representatives.size.toString())
        repeat(p.representatives.size) { add(KEY_ABSENT); repeat(REPRESENTATIVE_SLOTS - 1) { add(null) } }
        add(p.contacts.size.toString())
        p.contacts.forEachIndexed { i, c ->
            if (rolesGiven.getOrElse(i) { false }) {
                add(KEY_PRESENT)
                add(c.roles.size.toString())
                c.orderedRoles.forEach { add(it.name) }
            } else {
                add(KEY_ABSENT)
                add(null)
            }
        }
    }

    /** 대표자 행 확장 자리 수(§6.9 3번 — `detailsKey`·key·영문 이름·휴대전화·지분율·생년월일 op/값·성별 op/값). */
    private const val REPRESENTATIVE_SLOTS = 9

    private fun profile(p: BusinessProfile): List<String?> = buildList {
        val r = p.registration
        add(r.corporateRegistrationNumber?.value)
        add(r.openingDate?.toString())
        add(r.countryCode)
        add(r.englishName?.value)
        add(r.phoneNumber?.value)
        add(r.email?.value)
        add(p.representatives.size.toString())
        p.representatives.forEach { add(it.name.value); add(it.type.name) }
        add(p.categories.size.toString())
        p.categories.forEach { add(it.type.name); add(it.name.value) }
        add(p.addresses.size.toString())
        p.addresses.forEach { add(it.type.name); add(it.postalCode.value); add(it.baseAddress.value); add(it.detailAddress?.value) }
        add(p.contacts.size.toString())
        p.contacts.forEach { add(it.name.value); add(it.email.value); add(it.phoneNumber.value); add(it.primary.toString()) }
    }
}