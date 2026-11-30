package com.paycore.master

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.testcontainers.mysql.MySQLContainer

/**
 * 로컬 compose와 같은 조건의 master-api 기동 복구 확인(MASTER-DOMAIN-001 AC — PAYMENT-DBACCOUNT-001 이월: "runtime role 표 권한 0개로 1044").
 *
 * 시험 전용 migration을 **넣지 않고** application.yml의 운영 Flyway 위치(업무 schema V1 + runtime 표 단위 권한 V2)만으로 실제 초기화 스크립트를
 * 넣은 MySQL 8.4.11에 기동한다. runtime 계정은 DB 단위 권한이 없고 V2가 준 표 단위 권한만 있으므로, 이 컨텍스트가 뜨고 업무 표를 읽는다는 것이
 * "MASTER 표 권한이 0개라 DB에 접속조차 못 하던(1044)" 상태가 해소됐다는 증거다. (별도 컨텍스트·컨테이너 하나를 더 쓴다.)
 *
 * 기존 로컬 compose volume: 앱 기동 시 Flyway가 V1·V2를 적용하므로 추가 수동 절차는 없다. 단 PAYMENT-DBACCOUNT-001 이전 volume은
 * .env.example의 (a) down -v 또는 (b) 초기화 스크립트 1회 재실행이 먼저 필요하다(procedure·grantor가 있어야 V2가 성공).
 */
// SEC-BIZ-001 M-2(리뷰 MINOR-1): 이 컨텍스트는 시험 대역 배포 모드 없이 운영 `EnvironmentDeploymentMode`를 쓴다 — deployment-mode 미지정 = LIVE 판정 그대로.
// 시험 설정의 fingerprint 키는 저장소 Demo 키라 LIVE에서 거부되므로, 알려진 Demo 목록에 없는 이 시험 전용 키(48바이트, 서명·dispatch 키와 다름 — 운영값 아님)로 덮어
// "LIVE + 정상 키로 전체 컨텍스트 기동"을 함께 증명한다.
@SpringBootTest(properties = ["paycore.master.admin-channel.request-fingerprint-key=Ym9vdC1zcGVjLW9ubHktbGl2ZS1yZXF1ZXN0LWZpbmdlcnByaW50LWtleS0wMDAx"])
@Import(MasterDbTestConfig::class)
class MasterApiMainMigrationsBootSpec(
    private val jdbcTemplate: JdbcTemplate,
    private val flyway: Flyway,
    private val container: MySQLContainer,
    private val deploymentMode: com.paycore.master.merchant.application.required.DeploymentModePort,
    private val fingerprints: com.paycore.master.merchant.application.required.RequestFingerprintDigester,
) : FunSpec({

    test("SEC-BIZ-001 (review MINOR-1): the full context starts in LIVE mode (no deployment-mode) with a non-Demo fingerprint key; legacy m1 comparison is off") {
        deploymentMode.isDemo() shouldBe false
        fingerprints.legacyComparisonAllowed() shouldBe false
        fingerprints.digest("x".toByteArray()).size shouldBe 32
    }

    test("only the production Flyway locations are applied (V1·V3·V5·V7·V9·V11 business schema, V2·V4·V6·V10 runtime table privileges)") {
        flyway.configuration.locations.map { it.descriptor } shouldBe listOf(MasterDbAccounts.MAIN_MIGRATIONS, MasterDbAccounts.RUNTIME_PRIVILEGES)
        // 기대값 변경(B2-2 V9·V10, MERCHANT-OPS-002 §9.3 C-21): 승인 근거 schema(V9)와 그 runtime 권한(V10). V8은 의도적으로 비운다.
        // 기대값 변경(MERCHANT-OPS-002 B3-1 V11, §9.22 C-42): 승인 근거 operation CHECK 확장(schema만 — 권한 변경 없음, V12는 의도적으로 비운다).
        // 기대값 변경(MERCHANT-CODE-001 MC-1 — 목록 증가): + V13(가맹점 코드 배정 schema)·V14(그 runtime 권한).
        // 기대값 변경(BUSINESS-PROFILE-001 BIZ-1 — 목록 증가): + V15(사업자 기본정보 schema)·V16(그 runtime 권한).
        // 기대값 변경(MERCHANT-NAME-SEARCH-001 — V17): 가맹점명 검색 색인 ix_merchant_name_id(schema만 — 새 표·열 없음 → runtime 권한 변경 없음, V18은 의도적으로 비운다).
        // 기대값 변경(MERCHANT-FLOW-001 FLOW-1 — 목록 증가): + V19(계약 접수 건·전이 이력 schema + 기존 사업자 이관)·V20(그 runtime 권한). V18은 빈 번호 그대로.
        // 기대값 변경(MERCHANT-FLOW-001 FLOW-3 — 목록 증가): + V24(가맹점 등록 근거 표)·V25(그 runtime 권한).
        // 기대값 변경(MERCHANT-FLOW-001 FLOW-2c — 목록 증가): + V23(사업자 계약 사건 근거 CHECK 교체 — D-GOV-022, 권한 변경 없음).
        // 기대값 변경(MERCHANT-FLOW-001 FLOW-2a — 목록 증가): + V21(사업자 계약 schema·접수 건 개정·이관)·V22(그 runtime 권한).
        // 기대값 변경(BIZ-CRIT-APPROVAL-001 S2 — 목록 증가): + V26(중요정보 변경 제안·1인 근거 원문 표, 근거 operation CHECK 확장)·V27(그 runtime 권한).
        flyway.info().applied().map { it.version.version } shouldBe listOf("1", "2", "3", "4", "5", "6", "7", "9", "10", "11", "13", "14", "15", "16", "17", "19", "20", "21", "22", "23", "24", "25", "26", "27", "28", "29", "30", "31", "32", "33", "34") // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — 목록 증가): V32 역할 DDL·V33 백필·V34 권한; 기대값 변경(ADMIN-BIZ-UI-FB-001 B4 — 목록 증가): V28 담당자 정리 DML·V29 영업 담당자 DDL·V30 권한; 기대값 변경(BIZ-GUIDE-ALIGN-001 S2-1 — 목록 증가): V31 목록 색인
    }

    test("the runtime account (role-only, no database-level privilege) connects to the MASTER database and reads business tables") {
        jdbcTemplate.queryForObject("SELECT CURRENT_USER()", String::class.java) shouldBe "${MasterDbAccounts.MASTER_RUNTIME_USER}@%"
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM merchant", Long::class.java) shouldBe 0L
        MasterDbAccounts.root(container).use { c ->
            c.column("SHOW GRANTS FOR '${MasterDbAccounts.MASTER_RUNTIME_USER}'@'%'").none { it.contains("`paycore_master`.*") }
        } shouldBe true
    }
})
