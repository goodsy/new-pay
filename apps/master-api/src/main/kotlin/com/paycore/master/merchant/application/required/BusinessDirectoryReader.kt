package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.application.provided.BusinessSearchFilter

/**
 * 사업자 목록 읽기 Port(BUSINESS-PROFILE-001 §6.2 — CQRS 조회 측). 구현은 jOOQ `adapter.query`(읽기 전용 REPEATABLE READ TX). 원문 대표자·연락처를 SELECT하지 않는다.
 * ADMIN-BIZ-UI-FB-001 B2: 같은 스냅샷에서 쪽의 사업자들의 최신 사업자 계약(복원된 Domain)·최신 접수 건 상태를 **쪽마다 고정 수의 일괄 조회**로 함께 읽는다(행마다 조회 없음) —
 * '계약 상태' 칸은 Query Service가 MASTER 시계로 Domain 계산한다([com.paycore.master.merchant.application.provided.BusinessContractSummary]).
 */
interface BusinessDirectoryReader {
    fun search(filter: BusinessSearchFilter): BusinessDirectorySnapshot
}
