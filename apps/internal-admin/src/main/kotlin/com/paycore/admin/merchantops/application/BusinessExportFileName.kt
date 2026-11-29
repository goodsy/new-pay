package com.paycore.admin.merchantops.application

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * 내보내기 파일 이름(BIZ-GUIDE-ALIGN-001 §6.3 — 제안 BR-BIZ-464): `businesses-<yyyyMMdd-HHmmss>.xlsx`(KST 생성 시각만 — 조건·상호·번호·사유 없음). 응답 헤더 조립은 controller(S4-3)가 한다.
 */
object BusinessExportFileName {
    private val KST_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss").withZone(ZoneOffset.ofHours(9))
    const val CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun of(createdAt: Instant): String = "businesses-${KST_STAMP.format(createdAt)}.xlsx"
}
