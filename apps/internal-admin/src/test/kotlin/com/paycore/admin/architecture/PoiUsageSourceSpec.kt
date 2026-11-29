package com.paycore.admin.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import java.io.File

/**
 * BIZ-GUIDE-ALIGN-001 S4-1 **T4-17**(명세 rev 0.3b §6.6 보안 검토 ①·⑤, §6.5): Apache POI는 **쓰기 전용**이다.
 * - main 소스에 POI 읽기 API(`WorkbookFactory`·`OPCPackage`·`XSSFWorkbook(<입력>)`·이벤트 읽기 `XSSFReader`·`HSSFWorkbook`·`POIFSFileSystem`·`ZipPackage`·`openPackage`·`ExtractorFactory`)·`SXSSF`(디스크 임시 파일)·`setCellFormula`(수식 셀)가 0건.
 * - POI import·타입 의존은 `merchantops.adapter.export`에만(Application·Domain·다른 adapter에 POI 타입 없음 — 소스 검사 + ArchUnit).
 * 검출기 자체의 민감도는 금지 문자열 표본으로 확인한다(대조군). `adapter.export`는 공통 계층 규칙의 알려진 adapter다(Coordinator 결정 (a) — ARCHITECTURE-CONVENTIONS).
 */
class PoiUsageSourceSpec : FunSpec({

    val root = File("src/main/kotlin")
    val sources = root.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java") }.toList()
    val exportPackageDir = "com/paycore/admin/merchantops/adapter/export/"

    /** 금지 사용(읽기·SXSSF·수식) — 이름 → 정규식. */
    val forbidden = mapOf(
        "WorkbookFactory" to Regex("\\bWorkbookFactory\\b"),
        "OPCPackage" to Regex("\\bOPCPackage\\b"),
        "XSSFWorkbook(input)" to Regex("\\bXSSFWorkbook\\s*\\(\\s*[^)\\s]"),
        "XSSFReader" to Regex("\\bXSSFReader\\b"),
        // 리뷰 NIT-2: 그 밖 읽기 진입점(옛 xls·OLE2 파일 시스템·OPC 패키지 열기·텍스트 추출기).
        "HSSFWorkbook" to Regex("\\bHSSFWorkbook\\b"),
        "POIFSFileSystem" to Regex("\\bPOIFSFileSystem\\b"),
        "ZipPackage" to Regex("\\bZipPackage\\b"),
        "openPackage" to Regex("\\bopenPackage\\b"),
        "ExtractorFactory" to Regex("\\bExtractorFactory\\b"),
        "SXSSF" to Regex("\\bSXSSF\\w*"),
        "setCellFormula" to Regex("\\bsetCellFormula\\b|\\.cellFormula\\s*="),
    )
    fun violations(text: String): List<String> = forbidden.filter { (_, r) -> r.containsMatchIn(text) }.keys.toList()

    test("detector sensitivity: each forbidden usage sample is caught; a plain in-memory writer is not") {
        mapOf(
            "WorkbookFactory" to "WorkbookFactory.create(stream)", "OPCPackage" to "OPCPackage.open(file)", "XSSFWorkbook(input)" to "XSSFWorkbook(input)",
            "XSSFReader" to "XSSFReader(pkg)", "SXSSF" to "SXSSFWorkbook(100)", "setCellFormula" to "cell.setCellFormula(\"A1\")",
            "HSSFWorkbook" to "HSSFWorkbook(stream)", "POIFSFileSystem" to "POIFSFileSystem(file)", "ZipPackage" to "ZipPackage(file, mode)",
            "openPackage" to "PackageHelper.openPackage(path)", "ExtractorFactory" to "ExtractorFactory.createExtractor(file)",
        ).forEach { (name, sample) -> withClue(name) { violations(sample) shouldBe listOf(name) } }
        violations("XSSFWorkbook().use { wb -> wb.createSheet(\"s\").createRow(0).createCell(0).setCellValue(\"x\") }").shouldBeEmpty()
    }

    test("main sources contain no POI read API, no SXSSF and no formula cell") {
        sources.shouldNotBeEmpty()
        sources.flatMap { f -> violations(f.readText(Charsets.UTF_8)).map { "${f.relativeTo(root)}: $it" } }.shouldBeEmpty()
    }

    test("POI imports live only in merchantops.adapter.export (source scan)") {
        sources.filter { "import org.apache.poi" in it.readText(Charsets.UTF_8) }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .also { files -> files.filter { it.startsWith(exportPackageDir) }.shouldNotBeEmpty() } // 대조군: writer가 실제로 POI를 쓴다
            .filterNot { it.startsWith(exportPackageDir) }
            .shouldBeEmpty()
    }

    test("no class outside merchantops.adapter.export depends on org.apache.poi (ArchUnit)") {
        val classes = ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("com.paycore.admin")
        noClasses().that().resideOutsideOfPackage("com.paycore.admin.merchantops.adapter.export..")
            .should().dependOnClassesThat().resideInAPackage("org.apache.poi..")
            .check(classes)
        // 대조군(검출력): export adapter는 실제로 POI에 의존한다.
        classes.filter { it.packageName.startsWith("com.paycore.admin.merchantops.adapter.export") }
            .any { c -> c.directDependenciesFromSelf.any { it.targetClass.packageName.startsWith("org.apache.poi") } } shouldBe true
    }
})
