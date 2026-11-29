package com.paycore.admin.merchantops.application.required

/**
 * MASTER 영업 담당자 배정 명령 호출 Port(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, `POST /internal/v1/admin/businesses/commands/assign-sales-manager`, 서명 채널).
 * 구현은 사업자 Gateway(`adapter.integration.HttpMasterBusinessGateway` — 같은 서명기·키·쓰기 permit·응답 상한, 허용 모양 fail-closed). **DB TX 안에서 부르면 `IllegalStateException`**.
 * 결과는 사업자 명령과 같은 값([MasterBusinessCommandResult] — existing은 항상 없음, 거절 code는 배정 명령 집합만, 400 path `manager`는 `salesManager`로 바꿔 돌려준다).
 */
interface MasterSalesManagerGateway {
    fun assignSalesManager(command: MasterSalesManagerCommand): MasterBusinessCommandResult
}

/**
 * MASTER 배정 명령 본문(공통 3필드 + 대상·담당자·기대 최신 순번·사유 — MASTER "모든 key 필수·선택 null"). [manager]는 `admin:adm_<ULID>` 또는 null(해제),
 * [expectedCurrent]는 상세의 `latestAssignmentSeq`(종료 포함 최신 순번 — MINOR-3). toString은 담당자 참조·사유를 가린다.
 */
class MasterSalesManagerCommand(
    val idempotencyKey: String,
    val actor: String,
    val correlationId: String,
    val businessId: String,
    val manager: String?,
    val expectedCurrent: Int,
    val reason: String?,
) {
    override fun toString(): String = "MasterSalesManagerCommand(correlationId=$correlationId, businessId=$businessId, expectedCurrent=$expectedCurrent, ***)"
}
