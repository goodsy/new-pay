package com.paycore.admin.merchantops.adapter.web

import jakarta.servlet.http.HttpSession
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.util.Base64

/**
 * 운영자 고르기 **불투명 참조** 공용 대응표(MERCHANT-FLOW-001 FLOW-2d — D-GOV-024 Q-FLOW-40 방식, ADMIN-BIZ-UI-FB-001 B4 §4.5에서 [attribute] 이름을 받도록 일반화):
 * 세션에 묶인 무작위 참조, 목록 응답마다 발급, 서버 세션 대응표, 세션 종료 시 무효. 후보 목록마다 **다른 세션 속성**을 쓴다 — 새 목록이 자기 대응표만 바꾸므로 같은 화면의 두 후보 목록
 * (계약 담당자·영업 담당자)이 서로의 참조를 무효화하지 않는다.
 *
 * [구현 관례](가역 — 금융 의미 없음):
 * - 참조 = [prefix] + 무작위 16바이트(`SecureRandom`) base64url 22자. 계정 키(`adm_…`)는 응답·DOM에 나가지 않고 서버 세션에만 있다.
 * - 대응표 = 세션 속성 **하나**([attribute])의 **문자열**(세션 '문자열만' 관례 — `StringOnlySessionConversion`): JSON `{"v":1,"exp":<epoch ms>,"refs":{"<prefix>…":"adm_…"}}`.
 * - 만료 = 발급 뒤 [TTL](30분). 새 목록은 그 속성의 대응표를 **바꾼다**(옛 참조 무효 — 속성마다 대응표 하나, 크기 상한 [MAX_ENTRIES] = 목록 100 + 본인).
 * - 풀기 실패(세션 없음·속성 없음·손상·만료·모르는 참조·형식 위반·다른 접두)는 모두 null — 호출자가 NOT_ALLOWED(fail-closed). 푼 계정도 Use Case가 매번 ACTIVE OPERATOR를 다시 본다.
 */
open class OperatorReferenceTable(private val clock: Clock, private val attribute: String, private val prefix: String) {

    private val random = SecureRandom()
    private val ref = Regex("^" + Regex.escape(prefix) + "[A-Za-z0-9_-]{22}$")

    /** [actorIds] 순서대로 새 참조를 발급하고 이 세션의 이 속성 대응표를 바꾼다. */
    fun issue(session: HttpSession, actorIds: List<String>): List<String> {
        require(actorIds.size <= MAX_ENTRIES) { "too many operator candidates for one session table" }
        require(actorIds.all { ACCOUNT.matches(it) }) { "account key format" }
        val refs = actorIds.map { newRef() }
        val table = mapper.createObjectNode()
        table.put("v", VERSION)
        table.put("exp", clock.millis() + TTL.toMillis())
        val entries = table.putObject("refs")
        refs.zip(actorIds).forEach { (r, id) -> entries.put(r, id) }
        session.setAttribute(attribute, mapper.writeValueAsString(table))
        return refs
    }

    /** 이 세션 대응표에서 [reference]의 계정 키. 풀 수 없으면 null(fail-closed). */
    fun resolve(session: HttpSession?, reference: String): String? {
        if (session == null || !ref.matches(reference)) return null
        val raw = session.getAttribute(attribute) as? String ?: return null
        val table = runCatching { mapper.readTree(raw) as? ObjectNode }.getOrNull() ?: return null
        if (table.get("v")?.asInt() != VERSION) return null
        val exp = table.get("exp")?.takeIf { it.isIntegralNumber }?.asLong() ?: return null
        if (clock.millis() >= exp) return null
        val id = table.get("refs")?.get(reference)?.takeIf { it.isString }?.asString() ?: return null
        return id.takeIf { ACCOUNT.matches(it) }
    }

    private fun newRef(): String = prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(RANDOM_BYTES).also(random::nextBytes))

    companion object {
        private const val VERSION = 1
        private const val RANDOM_BYTES = 16
        const val MAX_ENTRIES = 101
        val TTL: Duration = Duration.ofMinutes(30)
        private val ACCOUNT = Regex("^adm_[0-9A-HJKMNP-TV-Z]{26}$")
        private val mapper: JsonMapper = JsonMapper.builder().build()
    }
}
