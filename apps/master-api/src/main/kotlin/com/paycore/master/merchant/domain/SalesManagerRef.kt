package com.paycore.master.merchant.domain

/**
 * 영업 담당자 참조(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, D-GOV-028 ②, BR-BIZ-405). **불투명 참조**이며 [ActorRef]와 같은 문자 규칙(1~64자 `[A-Za-z0-9._:@-]`)만 domain이 본다.
 * 어떤 참조 종류를 받는지(ADMIN 정규형 계정 참조·Demo seed 표시 — §4.11)와 누가 쓸 수 있는지는 행위자 종류 판단이므로 application 관문(`BusinessSalesManagerRefs`)이 정한다
 * (MERCHANT-OPS-002 B3-1F-1: domain은 행위자 이름을 모른다). DB CHECK `ck_bsm_manager`가 저장 형식의 이중 방어다. 이 값은 기록이며 통제 근거가 아니다. 오류 메시지에 입력값을 넣지 않는다.
 */
@JvmInline
value class SalesManagerRef(val value: String) {
    init {
        require(value.length in 1..MAX_LENGTH && value.all(::isAllowed)) { "sales manager reference must be 1..$MAX_LENGTH characters of [A-Za-z0-9._:@-]" }
    }

    private companion object {
        const val MAX_LENGTH = 64

        fun isAllowed(c: Char): Boolean =
            c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '.' || c == '_' || c == ':' || c == '@' || c == '-'
    }
}
