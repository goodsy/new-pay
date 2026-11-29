package com.paycore.admin.merchantops

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.paycore.admin.merchantops.adapter.export.PoiBusinessListWorkbookWriter
import com.paycore.admin.merchantops.application.BusinessExportFileName
import com.paycore.admin.merchantops.application.BusinessExportRows
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.slf4j.LoggerFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Instant
import java.util.zip.ZipInputStream

/**
 * BIZ-GUIDE-ALIGN-001 S4(명세 rev 0.3b §6.5·§6.6 — ADMIN `adapter.export` writer, **POI 다시 읽기는 이 시험(src/test)에서만**):
 * - **T4-14** 시트 1개·머리글 9열 = 화면 `SEARCH_COLUMNS`(상세 제외)·행 수 = 항목 수·번호 `123-45-*****`·대표자 마스킹·상호 원문·`'` 접두·가맹점 수만 숫자 셀·수식 셀 0개·
 *   메타데이터(작성자·마지막 수정자·Application·Company) 비어 있음·zip 항목 = 허용 목록(매크로·외부 링크·주석·그림 없음).
 * - **T4-15 단위분** 원문 canary(대표자 원문·번호 원문 10자리·앞 6자리 연속)가 압축 해제 XML 전체에 0건, `java.io.tmpdir` 새 파일 0건, POI 내부 로그(log4j-api → slf4j)에 셀 값 0건.
 *   실제 MASTER 응답 경로 HTTP canary는 ADMIN Use Case·controller(S4-3) 뒤.
 * - **T4-13 순수분** 파일 이름 `businesses-yyyyMMdd-HHmmss.xlsx`(KST 생성 시각만). 응답 헤더(no-store·nosniff·Content-Length)는 controller(S4-3) 시험.
 * 값은 시험 값이다(운영값 아님).
 */
class PoiBusinessListWorkbookWriterSpec : BehaviorSpec({

    val writer = PoiBusinessListWorkbookWriter()
    val rawNumber = "1234567891" // canary: MASTER가 보내지 않는 원문(파일에 없어야 한다)
    val rawRepresentative = "홍길동카나리"
    val formulaName = "=HYPERLINK(\"http://x\")카나리상호"
    fun item(name: String, representative: String?, merchants: Long, summary: Map<String, Any?>) = linkedMapOf<String, Any?>(
        "businessName" to name, "registrationNumberMasked" to "123-45-*****", "representativeNameMasked" to representative, "businessType" to "INDIVIDUAL",
        "registrationStatus" to "REGISTERED", "contractSummary" to summary, "merchantCount" to merchants,
        "createdAt" to "2026-11-29T15:00:00.000Z", "updatedAt" to "2026-11-30T01:02:03.456Z",
    )
    val items = listOf(
        item(formulaName, "홍*****", 3, mapOf("kind" to "CONTRACT", "status" to "ACTIVE")),
        item("DEMO 상호", null, 0, mapOf("kind" to "NONE", "status" to null)),
        item("@상호", "김*", 12, mapOf("kind" to "INTAKE", "status" to "CONSULTING")),
    )
    fun bytes() = writer.write(BusinessExportRows.HEADER, items.map(BusinessExportRows::row))
    fun entries(file: ByteArray): Map<String, String> = buildMap {
        ZipInputStream(ByteArrayInputStream(file)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                put(e.name, zip.readAllBytes().toString(Charsets.UTF_8))
            }
        }
    }

    Given("T4-14 the generated file re-read with POI (test only)") {
        Then("one sheet, the 9 screen headers, one row per item, masks as given, raw business name with the apostrophe guard, only merchantCount numeric, no formula") {
            XSSFWorkbook(ByteArrayInputStream(bytes())).use { wb ->
                wb.numberOfSheets shouldBe 1
                wb.getSheetName(0) shouldBe "사업자 목록"
                wb.isSheetHidden(0) shouldBe false
                wb.numberOfNames shouldBe 0
                val sheet = wb.getSheetAt(0)
                sheet.lastRowNum shouldBe items.size
                (0 until 9).map { sheet.getRow(0).getCell(it).stringCellValue } shouldBe
                    listOf("사업자등록번호", "상호", "대표자", "사업체 구분", "등록 상태", "계약 상태", "가맹점 수", "최초 저장일", "수정일")
                sheet.getRow(0).lastCellNum.toInt() shouldBe 9
                val first = sheet.getRow(1)
                (0 until 9).map { first.getCell(it).cellType } shouldBe List(6) { CellType.STRING } + CellType.NUMERIC + List(2) { CellType.STRING }
                first.getCell(0).stringCellValue shouldBe "123-45-*****"
                first.getCell(1).stringCellValue shouldBe "'$formulaName"
                first.getCell(2).stringCellValue shouldBe "홍*****"
                first.getCell(3).stringCellValue shouldBe "개인"
                first.getCell(4).stringCellValue shouldBe "등록 완료"
                first.getCell(5).stringCellValue shouldBe "유효"
                first.getCell(6).numericCellValue shouldBe 3.0
                first.getCell(7).stringCellValue shouldBe "2026-11-30 00:00:00"
                first.getCell(8).stringCellValue shouldBe "2026-11-30 10:02:03"
                sheet.getRow(2).getCell(1).stringCellValue shouldBe "DEMO 상호"
                sheet.getRow(2).getCell(2).stringCellValue shouldBe ""
                sheet.getRow(2).getCell(5).stringCellValue shouldBe "없음"
                sheet.getRow(3).getCell(1).stringCellValue shouldBe "'@상호"
                sheet.getRow(3).getCell(5).stringCellValue shouldBe "계약 진행 · 상담 중"
                sheet.flatMap { row -> row.toList() }.count { it.cellType == CellType.FORMULA } shouldBe 0
                sheet.hyperlinkList.shouldBeEmpty()
                sheet.cellComments.isEmpty() shouldBe true
                val core = wb.properties.coreProperties
                (core.creator ?: "") shouldBe ""
                (core.underlyingProperties.lastModifiedByProperty.orElse("")) shouldBe ""
                val ext = wb.properties.extendedProperties.underlyingProperties
                ext.isSetApplication shouldBe false
                ext.isSetCompany shouldBe false
                ext.isSetManager shouldBe false
            }
        }
        Then("the zip entries are exactly the allow-list (no macro, external link, comment, drawing, printer settings)") {
            // extended properties를 비우면 POI는 docProps/app.xml을 쓰지 않는다(메타데이터 없음).
            entries(bytes()).keys shouldBe setOf(
                "[Content_Types].xml", "_rels/.rels", "docProps/core.xml", "xl/_rels/workbook.xml.rels", "xl/workbook.xml",
                "xl/sharedStrings.xml", "xl/styles.xml", "xl/worksheets/sheet1.xml",
            )
            entries(bytes()).values.joinToString("\n") shouldNotContain "Apache POI"
        }
    }

    Given("T4-15 unit part — format checks only (masked input stays masked; the real MASTER-path canary is the S4-3 HTTP test)") {
        Then("format check: from masked rows the unzipped XML has no raw representative, no raw 10-digit number and no 6+ leading digits run") {
            val xml = entries(bytes()).values.joinToString("\n")
            xml shouldNotContain rawRepresentative
            xml shouldNotContain rawNumber
            xml shouldNotContain rawNumber.take(6)
        }
        Then("POI's temp-file directory gets no file at all, java.io.tmpdir gets no POI/xlsx file, and POI loggers (TRACE) carry no cell value") {
            // 리뷰 NIT-1: POI의 모든 임시 파일은 TempFile 전략 디렉터리로 간다 — 시험 전용 빈 디렉터리로 돌려 **모든 새 파일**을 센다(이름 거르기 없음).
            val poiTmp = java.nio.file.Files.createTempDirectory("paycore-poi-tmp-check").toFile()
            org.apache.poi.util.TempFile.setTempFileCreationStrategy(org.apache.poi.util.DefaultTempFileCreationStrategy(poiTmp))
            // 보조 확인: 공용 OS tmpdir은 같은 시각 다른 Gradle worker·Testcontainers·IDE가 파일을 만들 수 있어(공유 디렉터리) 전체 비교는 흔들린다 —
            // 그래서 여기서는 POI·xlsx·xml 이름만 본다. 엄격한 판정은 위 전용 디렉터리(모든 파일)다.
            val tmp = File(System.getProperty("java.io.tmpdir"))
            fun snapshot(): Set<String> = tmp.walkTopDown().maxDepth(3).filter { it.isFile }.map { it.absolutePath }.toSet()
            val poi = LoggerFactory.getLogger("org.apache.poi") as Logger
            val before = poi.level
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            poi.level = Level.TRACE
            poi.addAppender(appender)
            val filesBefore = snapshot()
            try {
                repeat(3) { bytes() }
            } finally {
                poi.detachAppender(appender)
                poi.level = before
                org.apache.poi.util.TempFile.setTempFileCreationStrategy(org.apache.poi.util.DefaultTempFileCreationStrategy())
            }
            poiTmp.walkTopDown().filter { it.isFile }.toList().shouldBeEmpty()
            poiTmp.deleteRecursively()
            (snapshot() - filesBefore).filter { it.contains("poi", ignoreCase = true) || it.endsWith(".xlsx") || it.endsWith(".xml") }.shouldBeEmpty()
            appender.list.map { it.formattedMessage + it.throwableProxy?.message.orEmpty() }.forEach { line ->
                line shouldNotContain "카나리상호"
                line shouldNotContain "홍*****"
            }
        }
    }

    Given("T4-13 (pure part) the attachment file name") {
        Then("businesses-<KST yyyyMMdd-HHmmss>.xlsx only") {
            BusinessExportFileName.of(Instant.parse("2026-11-30T14:59:59.999Z")) shouldBe "businesses-20261130-235959.xlsx"
            BusinessExportFileName.of(Instant.parse("2026-11-30T15:00:00Z")) shouldBe "businesses-20261201-000000.xlsx"
            BusinessExportFileName.of(Instant.now()) shouldMatch Regex("^businesses-[0-9]{8}-[0-9]{6}\\.xlsx$")
            BusinessExportFileName.CONTENT_TYPE shouldBe "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        }
    }

    Given("writer guards") {
        Then("a header that is not 9 columns or a count beyond the exact double range is refused without values in the message") {
            runCatching { writer.write(listOf("a"), emptyList()) }.isFailure shouldBe true
            val huge = BusinessExportRows.row(items[1]).copy(merchantCount = Long.MAX_VALUE)
            runCatching { writer.write(BusinessExportRows.HEADER, listOf(huge)) }.exceptionOrNull()!!.message!! shouldNotContain "DEMO 상호"
        }
    }
})
