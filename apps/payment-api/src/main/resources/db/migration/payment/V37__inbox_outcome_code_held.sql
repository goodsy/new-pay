-- MCODE-SNAPSHOT-GUARD-001 §5.1(D-GOV-019 ③ 가맹점 코드 기존 값 유지 + Hold, D-GOV-027 ③② 같은 revision 코드 단독 변경 = lease 연장 + Hold):
-- Inbox outcome에 코드 Hold 상태의 수락 결과 두 값을 더한다 — APPLIED_CODE_HELD(권리는 적용, 코드는 기존 값 유지)·LEASE_EXTENDED_CODE_HELD(lease만 연장, Hold 중).
-- "오류 Snapshot을 정상 반영 완료로 처리하지 않는다"(P-8): Hold 중 수락은 APPLIED·LEASE_EXTENDED와 구분해 기록한다. 값 목록은 기존 5종 + 새 2종 = 7종.
-- 열 길이: outcome은 VARCHAR(24)(V3:15)이고 LEASE_EXTENDED_CODE_HELD는 정확히 24자라 열 변경이 없다. 권한 migration 없음(inbox_event INSERT는 runtime-privilege V4 그대로).
-- 한 ALTER 안에서 DROP + ADD로 교체해 CHECK 없는 구간을 만들지 않는다(V11 ck_incident_hold_reason_v2 선례). CHECK 추가는 기존 행 검증 때문에 표 복사만 가능하므로
-- ALGORITHM=COPY를 명시한다(V36 선례 — MySQL이 다른 방식으로 바꾸지 못하게). 시험 InboxOutcomeCodeHeldMigrationSpec이 원문을 고정한다.
-- 적용 창: inbox_event는 lease 갱신마다 쌓이는 큰 append-only 표 — COPY 동안 DML이 막혀 Snapshot 수신이 대기·실패(MASTER 재시도)한다. 유지보수 창에서 적용하고,
-- 적용 전 행 수·크기로 예상 복사 시간을 재서 lease 잔여 하한보다 짧지 않으면 창 연장 또는 lease 수치 임시 조정을 운영 결정으로 한다(명세 §5.1). migration이 새 앱 배포보다 먼저.
ALTER TABLE inbox_event
    DROP CHECK ck_inbox_event_outcome,
    ADD CONSTRAINT ck_inbox_event_outcome_v2 CHECK (outcome IN ('APPLIED', 'LEASE_EXTENDED', 'STALE', 'INTEGRITY_CONFLICT', 'UNSUPPORTED', 'APPLIED_CODE_HELD', 'LEASE_EXTENDED_CODE_HELD')),
    ALGORITHM=COPY;
