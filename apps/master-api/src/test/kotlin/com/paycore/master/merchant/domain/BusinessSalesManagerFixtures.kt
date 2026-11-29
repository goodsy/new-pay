package com.paycore.master.merchant.domain

import java.time.Instant

/**
 * ADMIN-BIZ-UI-FB-001 B4 Named Test Fixture(Test Fixture Policy — src/test 전용, 명세 rev 0.3a §6.2 끝 "Named Fixture 갱신"): 새 규칙 뒤 REGISTERED를 만드는 시험 도우미는 영업 담당자를
 * 넘긴다(규칙 우회 없음 — Domain 규칙을 만족하는 값만). 업무 의미가 드러나는 고정 참조:
 * - [DEMO_OPERATOR_REF]: 영업 담당자로 지정된 시험 운영자(ADMIN 정규형 — 시험 값, 실제 계정 아님).
 * - [OTHER_OPERATOR_REF]: 교체·충돌 시험의 다른 운영자.
 * 필수 규칙 자체(없음 거절·MINOR-A)를 시험하는 곳은 [Business.completeRegistration]·[Business.createRegistered]를 명시 인자로 직접 부른다.
 */
object BusinessSalesManagerFixtures {
    val DEMO_OPERATOR_REF = SalesManagerRef("admin:adm_01JCBZ0000000000000000SM01")
    val OTHER_OPERATOR_REF = SalesManagerRef("admin:adm_01JCBZ0000000000000000SM02")
}

/**
 * 기존 등록 완료 시험의 도우미(영업 담당자 = [BusinessSalesManagerFixtures.DEMO_OPERATOR_REF], 기존 배정 없음 — 담당자 규칙과 무관한 시험이 등록 완료 경로를 그대로 쓰게). Domain 공식 전이를
 * 그대로 부른다(같은 판정·같은 결과 — 배정 하나가 결과에 더해질 뿐).
 */
@Suppress("LongParameterList")
fun Business.completeRegistration(
    current: BusinessProfile,
    type: BusinessType,
    name: DisplayName,
    profile: BusinessProfile,
    reason: BusinessChangeReason?,
    expectedVersion: Long,
    history: BusinessContractMerchantHistory,
    at: Instant,
    by: ActorRef,
): BusinessProfileEdit = completeRegistration(
    current, type, name, profile, reason, expectedVersion, history, BusinessSalesManagerFixtures.DEMO_OPERATOR_REF, BusinessSalesManagerState.none(id), at, by,
)
