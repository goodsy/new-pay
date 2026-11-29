package com.paycore.payment.entitlement.application

/**
 * 코드가 있는 head(H ≠ null)인데 head.revision의 저장 내용이 없다(MCODE-SNAPSHOT-GUARD-001 §3.2·§8 MINOR-B — 정상 경로에서는 head와 저장 내용을 같은 TX로 쓰므로 생기지 않는다).
 * I-4(소속)·G-6(코드 단독) 판정 근거가 없으므로 새 내용을 받지 않고 수신을 거부한다(의도한 fail-closed — 더 큰 revision으로의 자동 회복도 하지 않는다).
 * TX 재시도 대상이 아니다(데이터 상태라 재시도로 풀리지 않는다 — NIT-D). 메시지에 값을 넣지 않는다.
 */
internal class EntitlementStoredContentMissing : RuntimeException("stored content missing for a head with a merchant code")
