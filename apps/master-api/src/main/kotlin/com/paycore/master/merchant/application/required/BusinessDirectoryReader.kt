package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import java.time.Instant

/**
 * 사업자 목록 읽기 Port(BUSINESS-PROFILE-001 §6.2 — CQRS 조회 측). 구현은 jOOQ `adapter.query`(읽기 전용 REPEATABLE READ TX). 원문 대표자·연락처를 SELECT하지 않는다.
 * ADMIN-BIZ-UI-FB-001 B2: 같은 스냅샷에서 쪽의 사업자들의 최신 사업자 계약(복원된 Domain)·최신 접수 건 상태를 **쪽마다 고정 수의 일괄 조회**로 함께 읽는다(행마다 조회 없음) —
 * '계약 상태' 칸은 Query Service가 MASTER 시계로 Domain 계산한다([com.paycore.master.merchant.application.provided.BusinessContractSummary]).
 *
 * BIZ-GUIDE-ALIGN-001 S2(§4.1~§4.4): 정렬·값 커서 keyset·수정일·영업 담당자·계약 상태 조건. [at] = 판정 시각(Query Service가 **조회 전에** 정한 MASTER 시계 ms) — 계약 상태 조건의 SQL 판정은
 * 이 시각으로 Domain `statusAt`과 같은 식을 쓰고(`judgedAt = max(at, 마지막 사건 시각)`, 고정 +09:00 만료 식), 칸 값도 같은 [at]으로 계산한다(같은 스냅샷이면 같은 값 — 대조 시험 고정).
 */
interface BusinessDirectoryReader {
    fun search(filter: BusinessSearchFilter, at: Instant): BusinessDirectorySnapshot
}
