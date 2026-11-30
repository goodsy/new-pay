package com.paycore.admin.merchantops.application

import com.paycore.admin.merchantops.application.provided.BusinessListSalesManagerFilter
import com.paycore.admin.merchantops.application.provided.BusinessSearchCriteria
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * 사업자 목록 조건·정렬의 형식 규칙과 감사 detail 조건 키. 목록 조회와 엑셀 내려받기가 같은 규칙을 쓴다.
 *
 * 형식 규칙은 MASTER `BusinessListCriteriaParser`의 복제다. 감사 조건 키는 형식이 맞으면 그 값, 틀리면 `INVALID`, 없으면 `-`이고
 * 상호 접두는 유무와 code point 수만 남긴다(원문·digest 없음).
 */
internal object BusinessListCriteriaRules {
    const val NONE = "-"
    const val INVALID = "INVALID"
    const val MAX_LIMIT = 50
    const val DEFAULT_LIMIT = 20

    private const val MINE = "MINE"
    private const val DEFAULT_SORT = "CREATED_AT"
    private const val DEFAULT_DIRECTION = "DESC"
    private const val CURSOR_MAX_LENGTH = 1_024
    private val BUSINESS_TYPES = setOf("INDIVIDUAL", "CORPORATION")
    private val REGISTRATION_STATUSES = setOf("DRAFT", "REGISTERED", "INACTIVE")
    private val SORTS = setOf("CREATED_AT", "UPDATED_AT", "DISPLAY_NAME")
    private val DIRECTIONS = setOf("ASC", "DESC")

    /** MASTER `BusinessListContractStatus` 값 복제(목록 '계약 상태' 칸과 같은 값). */
    private val CONTRACT_STATUSES = setOf(
        "NONE",
        "INTAKE_CONSULTING",
        "INTAKE_DOCUMENT_RECEIVED",
        "INTAKE_COMPLETED",
        "INTAKE_REJECTED",
        "CONTRACT_NOT_YET_EFFECTIVE",
        "CONTRACT_ACTIVE",
        "CONTRACT_SUSPENDED",
        "CONTRACT_TERMINATED",
        "CONTRACT_EXPIRED",
    )
    private val DATE_TEXT = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)
    val ACCOUNT_ID = Regex("^adm_[0-9A-HJKMNP-TV-Z]{26}$")

    /** MASTER 값 커서 모양(앞 고정부 37자 + 987 = 1,024자 — 전체 길이는 따로 본다). */
    private val CURSOR = Regex("^biz_[0-9A-HJKMNP-TV-Z]{26}\\.1\\.[CUN]\\.[AD]\\.[A-Za-z0-9_-]{1,987}$")

    fun wellFormed(c: BusinessSearchCriteria): Boolean {
        if (c.displayNamePrefix != null && !BusinessProfileInputRules.displayNameWellFormed(c.displayNamePrefix)) return false
        if (c.businessType != null && c.businessType !in BUSINESS_TYPES) return false
        if (c.registrationStatus != null && c.registrationStatus !in REGISTRATION_STATUSES) return false
        if (c.after != null && !cursor(c.after)) return false
        if (c.limit != null && c.limit !in 1..MAX_LIMIT) return false
        if ((c.sort == null) != (c.direction == null)) return false
        if (c.sort != null && c.sort !in SORTS) return false
        if (c.direction != null && c.direction !in DIRECTIONS) return false
        if (c.contractStatus != null && c.contractStatus !in CONTRACT_STATUSES) return false
        when (val sm = c.salesManager) {
            null, BusinessListSalesManagerFilter.Mine -> Unit
            is BusinessListSalesManagerFilter.Account -> if (!ACCOUNT_ID.matches(sm.actorId)) return false
            BusinessListSalesManagerFilter.Unresolved -> return false
        }
        return ordered(c.createdFrom, c.createdTo) && ordered(c.updatedFrom, c.updatedTo)
    }

    /** 감사 detail의 조건·정렬 키(`name`부터 `dir`까지, 고정 순서). */
    fun conditionDetail(c: BusinessSearchCriteria): List<String> {
        fun token(value: String?, ok: (String) -> Boolean) = when {
            value == null -> NONE
            ok(value) -> value
            else -> INVALID
        }
        val name = c.displayNamePrefix?.let { "name=Y;nameLen=" + it.codePointCount(0, it.length) } ?: "name=N"
        val salesManager = when (val sm = c.salesManager) {
            null -> NONE
            BusinessListSalesManagerFilter.Mine -> MINE
            is BusinessListSalesManagerFilter.Account -> if (ACCOUNT_ID.matches(sm.actorId)) sm.actorId else INVALID
            BusinessListSalesManagerFilter.Unresolved -> INVALID
        }
        return listOf(
            name,
            "type=" + token(c.businessType) { it in BUSINESS_TYPES },
            "status=" + token(c.registrationStatus) { it in REGISTRATION_STATUSES },
            "from=" + token(c.createdFrom) { date(it) != null },
            "to=" + token(c.createdTo) { date(it) != null },
            "ufrom=" + token(c.updatedFrom) { date(it) != null },
            "uto=" + token(c.updatedTo) { date(it) != null },
            "contract=" + token(c.contractStatus) { it in CONTRACT_STATUSES },
            "sm=$salesManager",
            "sort=" + (c.sort?.let { if (it in SORTS) it else INVALID } ?: DEFAULT_SORT),
            "dir=" + (c.direction?.let { if (it in DIRECTIONS) it else INVALID } ?: DEFAULT_DIRECTION),
        )
    }

    fun cursor(value: String): Boolean = value.length <= CURSOR_MAX_LENGTH && CURSOR.matches(value)

    private fun ordered(fromText: String?, toText: String?): Boolean {
        val from = fromText?.let { date(it) ?: return false }
        val to = toText?.let { date(it) ?: return false }
        return from == null || to == null || !from.isAfter(to)
    }

    private fun date(value: String): LocalDate? = value.takeIf { DATE_TEXT.matches(it) }?.let { runCatching { LocalDate.parse(it, DATE) }.getOrNull() }
}
