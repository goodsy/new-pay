// PayCore 실행 단위(apps/*) 공통 설정. 각 app build 파일에는 그 app의 의존성과 고유 설정만 둔다.
plugins {
    id("paycore.kotlin-base")
    id("org.jetbrains.kotlin.plugin.spring")
    id("org.jetbrains.kotlin.plugin.jpa")
    id("org.springframework.boot")
}

val catalog = the<VersionCatalogsExtension>().named("libs")

// JPA Entity는 Hibernate 프록시를 위해 open이어야 한다. 순수 Domain 모델에는 JPA annotation이 없으므로 영향이 없다
// (Entity는 adapter.persistence에만 둔다 — PayCoreArchitectureRules가 검사). DB가 없는 app에는 해당 클래스가 없어 무효과다.
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

dependencies {
    // Mockito 제외는 paycore.kotlin-base의 테스트 classpath exclude가 담당한다.
    "testImplementation"(catalog.findLibrary("spring-boot-starter-test").get())
}

// 실행 단위의 Test task(test JVM + Spring 컨텍스트별 MySQL 컨테이너)는 모듈 병렬 실행(org.gradle.parallel) 중에도 기본 한 번에 하나만 돈다
// (TEST-PERF-001, 측정 근거: docs/repository/TECH-BASELINE.md §7.3 — 두 개를 겹치면 WSL 7.8GB에서 가용 메모리가 바닥난다). 메모리가 큰 호스트는
// 저장소 밖 ~/.gradle/gradle.properties의 paycore.dbTestJvmSlots로만 올린다(BUILD-PERF-MAC-001, BuildConcurrency). 순서만 정할 뿐
// 실행되는 시험·판정 기준은 같다.
val dbTestJvmSlots = com.paycore.buildlogic.BuildConcurrency.registerDbTestJvmSlots(gradle, providers)
tasks.withType<Test>().configureEach { usesService(dbTestJvmSlots) }

// ---------------------------------------------------------------------------------------------
// 실행 단위 runtime에 테스트 전용 도구가 새지 않는다(Test Fixture Policy: Fixture Monkey는 테스트 전용, CP-DB-001).
// runtimeClasspath(배포물·SBOM 대상)에 아래 group이 있으면 check가 실패한다. 테스트 classpath는 대상이 아니다.
// ---------------------------------------------------------------------------------------------
/** runtimeClasspath 해석 그래프의 모든 모듈("group:name:version") — 아래 두 runtime 관문이 공유한다(리뷰 NIT-4). Gradle 해석 결과의 문자열 비교만. */
fun runtimeModules(): Provider<List<String>> =
    configurations.named("runtimeClasspath").flatMap { it.incoming.resolutionResult.rootComponent }.map { root ->
        val modules = linkedSetOf<String>()
        val visited = mutableSetOf<Any>()
        val queue = ArrayDeque<org.gradle.api.artifacts.result.ResolvedComponentResult>().apply { add(root) }
        while (queue.isNotEmpty()) {
            val component = queue.removeFirst()
            if (!visited.add(component.id)) continue
            component.moduleVersion?.let { modules += "${it.group}:${it.name}:${it.version}" }
            component.dependencies.filterIsInstance<org.gradle.api.artifacts.result.ResolvedDependencyResult>().forEach { queue.add(it.selected) }
        }
        modules.toList()
    }

val testOnlyGroups = listOf(
    "com.navercorp.fixturemonkey:",
    "org.instancio:",
    "net.jqwik:",
    "io.kotest:",
    "io.mockk:",
    "com.ninja-squad:springmockk:",
    "com.tngtech.archunit:",
    "org.testcontainers:",
)

val verifyRuntimeHasNoTestTools = tasks.register("verifyRuntimeHasNoTestTools") {
    group = "verification"
    description = "Fails if a test-only tool (Fixture Monkey, Instancio, jqwik, Kotest, MockK, ArchUnit, Testcontainers) is on runtimeClasspath."
    val runtimeModules = runtimeModules()
    doLast {
        val found = runtimeModules.get().filter { m -> testOnlyGroups.any(m::startsWith) }
        if (found.isNotEmpty()) throw GradleException("test-only tools on runtimeClasspath (Test Fixture Policy): $found")
        logger.lifecycle("verifyRuntimeHasNoTestTools: ${runtimeModules.get().size} runtime modules, no test-only tools")
    }
}

tasks.named("check") { dependsOn(verifyRuntimeHasNoTestTools) }

// ---------------------------------------------------------------------------------------------
// 실행 단위 runtime 의존성 정책(BIZ-GUIDE-ALIGN-001 §6.6 T4-01): Apache POI(xlsx 쓰기 — Boot BOM 밖)는 internal-admin만 쓴다(다른 앱 runtime에 있으면 실패).
// log4j-core는 어느 앱에도 두지 않는다(로그는 Logback — POI의 log4j-api는 Boot BOM의 log4j-to-slf4j 브리지로 흐른다).
// ---------------------------------------------------------------------------------------------
val apachePoiAllowedProjects = setOf(":apps:internal-admin")

val verifyRuntimeDependencyPolicy = tasks.register("verifyRuntimeDependencyPolicy") {
    group = "verification"
    description = "Fails if log4j-core is on runtimeClasspath, or Apache POI is on runtimeClasspath outside internal-admin."
    val poiAllowed = project.path in apachePoiAllowedProjects
    val runtimeModules = runtimeModules()
    doLast {
        val modules = runtimeModules.get()
        val log4jCore = modules.filter { it.startsWith("org.apache.logging.log4j:log4j-core:") }
        if (log4jCore.isNotEmpty()) throw GradleException("log4j-core is not allowed on runtimeClasspath: $log4jCore")
        val poi = modules.filter { it.startsWith("org.apache.poi:") }
        if (!poiAllowed && poi.isNotEmpty()) throw GradleException("Apache POI is allowed only in $apachePoiAllowedProjects: $poi")
        logger.lifecycle("verifyRuntimeDependencyPolicy: ${modules.size} runtime modules, log4j-core 0, Apache POI ${poi.size} (allowed=$poiAllowed)")
    }
}

tasks.named("check") { dependsOn(verifyRuntimeDependencyPolicy) }
