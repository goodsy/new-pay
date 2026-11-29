package com.paycore.admin.merchantops.adapter.export

import com.paycore.admin.merchantops.application.SpreadsheetCellText
import com.paycore.admin.merchantops.application.required.BusinessListWorkbookRow
import com.paycore.admin.merchantops.application.required.BusinessListWorkbookWriter
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream

/**
 * 사업자 목록 xlsx 생성(BIZ-GUIDE-ALIGN-001 §6.5·§6.6 — Apache POI XSSF, **쓰기 전용**, 제안 BR-BIZ-464·466).
 * - 메모리 `XSSFWorkbook`만(스트리밍 workbook 금지 — 행을 디스크 임시 파일로 내리지 않는다). 쓰기 뒤 닫는다. 바이트는 호출자가 응답으로 보낸 뒤 버린다(저장·캐시·로그 없음).
 * - 시트 1개 [SHEET_NAME], 1행 머리글, 그 뒤 데이터 행. 가맹점 수만 숫자 셀, 나머지는 모두 문자열 셀(수식 셀을 만들지 않는다 — 수식 설정 API 금지, `PoiUsageSourceSpec`).
 * - 모든 문자열 셀(머리글 포함)에 [SpreadsheetCellText.guard](수식 주입 방어).
 * - 문서 메타데이터를 비운다(core: 작성자·마지막 수정자 등 / extended: Application·AppVersion·Company·Manager — POI 기본 'Apache POI' 제거, 운영자 이름 없음).
 * 숨은 시트·이름 정의·외부 링크·하이퍼링크·주석·매크로를 만들지 않는다. 예외 메시지에 셀 값을 넣지 않는다.
 */
@Component
class PoiBusinessListWorkbookWriter : BusinessListWorkbookWriter {

    override fun write(header: List<String>, rows: List<BusinessListWorkbookRow>): ByteArray {
        require(header.size == COLUMNS) { "header must have $COLUMNS columns" }
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet(SHEET_NAME)
            val head = sheet.createRow(0)
            header.forEachIndexed { i, text -> head.createCell(i).setCellValue(SpreadsheetCellText.guard(text)) }
            rows.forEachIndexed { r, row ->
                require(row.merchantCount in 0..MAX_EXACT_NUMBER) { "merchantCount out of the exact numeric range" }
                val line = sheet.createRow(r + 1)
                row.textCells().forEachIndexed { i, text -> line.createCell(i).setCellValue(SpreadsheetCellText.guard(text)) }
                line.createCell(MERCHANT_COUNT_COLUMN).setCellValue(row.merchantCount.toDouble())
                line.createCell(MERCHANT_COUNT_COLUMN + 1).setCellValue(SpreadsheetCellText.guard(row.createdAt))
                line.createCell(MERCHANT_COUNT_COLUMN + 2).setCellValue(SpreadsheetCellText.guard(row.updatedAt))
            }
            blankMetadata(workbook)
            return ByteArrayOutputStream().also { workbook.write(it) }.toByteArray()
        }
    }

    private fun blankMetadata(workbook: XSSFWorkbook) {
        val core = workbook.properties.coreProperties
        core.setCreator(null)
        core.setLastModifiedByUser(null)
        core.setTitle(null)
        core.setSubjectProperty(null)
        core.setKeywords(null)
        core.setDescription(null)
        core.setCategory(null)
        val extended = workbook.properties.extendedProperties.underlyingProperties
        if (extended.isSetApplication) extended.unsetApplication()
        if (extended.isSetAppVersion) extended.unsetAppVersion()
        if (extended.isSetCompany) extended.unsetCompany()
        if (extended.isSetManager) extended.unsetManager()
    }

    companion object {
        const val SHEET_NAME = "사업자 목록"
        const val COLUMNS = 9
        const val MERCHANT_COUNT_COLUMN = 6

        /** double로 정확히 나타낼 수 있는 정수 상한(2^53). */
        const val MAX_EXACT_NUMBER = 9_007_199_254_740_992L
    }
}
