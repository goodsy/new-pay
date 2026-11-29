package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessSalesManagerCommandUseCase
import io.micrometer.core.instrument.MeterRegistry
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 영업 담당자 배정 명령 채널(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, ADMIN 서명 채널 뒤): `POST /internal/v1/admin/businesses/commands/assign-sales-manager`. 본문은
 * [BusinessSalesManagerRequestParser.assign], 응답 틀은 [HistoryCommandEndpoint](접수 건·사업자 계약 명령과 같음 — 200 SUCCEEDED/REJECTED·400·409·503). 이 컨트롤러는 TX를 열지 않는다.
 */
@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/internal/v1/admin/businesses/commands")
class BusinessSalesManagerCommandController(
    private val commands: BusinessSalesManagerCommandUseCase,
    permits: AdminChannelPermits,
    registry: MeterRegistry,
) {
    private val endpoint = HistoryCommandEndpoint(permits, registry, LoggerFactory.getLogger(BusinessSalesManagerCommandController::class.java))

    @PostMapping("/assign-sales-manager")
    fun assign(request: HttpServletRequest): ResponseEntity<ByteArray> =
        endpoint.command(request, "AssignBusinessSalesManager", BusinessSalesManagerRequestParser::assign, { it.request }, commands::assign)
}
