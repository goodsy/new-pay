package com.paycore.payment.architecture

import com.paycore.payment.architecture.ArchitectureSpec.Companion.BASE_PACKAGE
import com.paycore.payment.architecture.ArchitectureSpec.Companion.kotlinSourceName
import com.paycore.payment.architecture.ArchitectureSpec.Companion.violationsOf
import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaAccess
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

/**
 * MCODE-SNAPSHOT-GUARD-001 §4.3 T-23·T-24(P-10 — 운영자가 PAYMENT의 가맹점 코드를 직접 수정하지 못한다: DB 권한이 아니라 **코드 경로**로 지킨다, §2.7).
 * - T-23: head 쓰기(`updateHead`) 호출자는 `EntitlementInboxService` 하나, head 코드 열(Entity `merchantCode`)을 쓰는 곳은 Store 구현 하나, head 값(코드 포함)을 새로 만드는 곳은
 *   `SnapshotApplicationRule` 하나(+ `EntitlementHead` 자신의 빈 head, Store의 DB 행 복원 `toHead`). 각 위반 fixture는 자기 규칙으로 실패한다.
 * - T-24: entitlement Domain(코드 Hold 타입 포함)은 Spring·JPA·Hibernate·jOOQ에 의존하지 않는다(ArchitectureSpec `domain is pure Kotlin`의 대상 확인 + 명시 규칙).
 */
class MerchantCodeGuardArchitectureSpec : FunSpec({

    val classes = ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(BASE_PACKAGE)
    val fixturePackage = "com.paycore.archfixture.mcodeguard"

    test("T-23: only EntitlementInboxService calls updateHead, only the JPA store writes the head code column (P-10)") {
        val rule = headWritesOnlyThroughInbox()
        rule.check(classes)
        // 실제 호출자가 있다(빈 대상 통과가 아님).
        classes.get("$ENTITLEMENT.application.EntitlementInboxService").methodCallsFromSelf.any { it.target.name == "updateHead" } shouldBe true
        classes.get("$ENTITLEMENT.adapter.persistence.JpaEntitlementProjectionStore").accessesFromSelf
            .any { it.target.owner.name == HEAD_ENTITY && kotlinSourceName(it.target.name) == "setMerchantCode" } shouldBe true
        violationsOf(rule, fixturePackage, com.paycore.archfixture.mcodeguard.SideDoorHeadCodeWriter::class.java).single() shouldContain "updateHead"
        violationsOf(rule, fixturePackage, com.paycore.archfixture.mcodeguard.SideDoorEntityCodeWriter::class.java).single() shouldContain "setMerchantCode"
    }

    test("T-23: a head value (and so its merchant code) is built only by SnapshotApplicationRule (plus the empty head and the store's row restore)") {
        val rule = headValuesOnlyFromApplicationRule()
        rule.check(classes)
        classes.get("$ENTITLEMENT.domain.SnapshotApplicationRule").accessesFromSelf
            .filter { it.target.owner.name == HEAD }.map { kotlinSourceName(it.target.name) }.toSet() shouldContainAll setOf("<init>", "copy")
        violationsOf(rule, fixturePackage, com.paycore.archfixture.mcodeguard.SideDoorHeadCodeWriter::class.java).let { details ->
            details.isNotEmpty() shouldBe true
            details.all { it.contains("SideDoorHeadCodeWriter") && it.contains("EntitlementHead.copy") } shouldBe true
        }
    }

    test("T-21 (BR-PAY-138): cancellation services do not depend on the entitlement head lock, eligibility/admission or entitlement evaluation — a G-4 block never stops a cancel") {
        val rule = cancellationIndependentOfEntitlement()
        // 대상이 실제로 있다(빈 대상 통과가 아님): payment.application의 취소 서비스 전부.
        val targets = classes.filter { it.packageName == "$BASE_PACKAGE.payment.application" && CANCEL_SERVICE.matches(it.simpleName) }.map { it.simpleName }.toSet()
        targets shouldContainAll setOf(
            "CancellationBacklogService", "CancellationDispatchService", "CancellationRecoveryService", "CancellationResultService",
            "CancelPaymentService", "CancelStartService", "CheckoutCancellationService", "OperatorCorrectionCancelService",
        )
        rule.check(classes)
        violationsOf(rule, fixturePackage, com.paycore.archfixture.mcodeguard.CancellationSideDoorService::class.java).let { details ->
            // 필드·생성자 인자·호출이 각각 한 줄로 보고된다 — 모두 그 fixture의 head 잠금 Port 의존이다.
            details.isNotEmpty() shouldBe true
            details.all { it.contains("CancellationSideDoorService") && it.contains("EntitlementHeadLockPort") } shouldBe true
        }
    }

    test("T-24: the entitlement domain, including the code hold types, depends on no Spring, JPA, Hibernate or jOOQ type") {
        val domain = classes.filter { it.packageName == "$ENTITLEMENT.domain" }.map { it.simpleName }.toSet()
        domain shouldContainAll setOf("SnapshotApplicationRule", "PriorCodeState", "CodeHold", "CodeHoldTransition", "ApplicationDecision", "InboxOutcome")
        ArchRuleDefinition.noClasses().that().resideInAPackage("$ENTITLEMENT.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..", "jakarta.persistence..", "javax.persistence..", "org.hibernate..", "org.jooq..", "$BASE_PACKAGE.jooq..",
            )
            .`as`("entitlement domain is free of Spring/JPA/Hibernate/jOOQ (MCODE-SNAPSHOT-GUARD-001 T-24)")
            .check(classes)
    }
}) {
    companion object {
        const val ENTITLEMENT = "$BASE_PACKAGE.entitlement"
        const val HEAD = "$ENTITLEMENT.domain.EntitlementHead"
        const val HEAD_ENTITY = "$ENTITLEMENT.adapter.persistence.JpaEntitlementHeadEntity"
        private const val STORE_PORT = "$ENTITLEMENT.application.required.EntitlementProjectionStore"
        private const val STORE_IMPL = "$ENTITLEMENT.adapter.persistence.JpaEntitlementProjectionStore"
        private const val INBOX_SERVICE = "$ENTITLEMENT.application.EntitlementInboxService"

        /** 취소 application 서비스 이름(Cancellation*Service·Cancel*Service·…CancellationService·…CancelService). */
        val CANCEL_SERVICE = Regex("^(Cancel\\w*Service|\\w+Cancellation\\w*Service|\\w+CancelService)$")

        /**
         * MCODE-SNAPSHOT-GUARD-001 T-21·§2.3(BR-PAY-138 "취소·조회·웹훅은 기존 코드로 계속"): 취소 서비스는 권리 투영을 쓰지 않는다 — head 잠금 Port(`lockForShare` → `lockHeadForShare`),
         * eligibility·승인 시작 허용 Port, entitlement 판정(`EntitlementEvaluation*`·`EntitlementEvaluator`)·투영 Store에 의존하지 않는다. 그래서 head 막힘(G-4)·lease 만료가
         * 새 결제 생성만 막고 취소는 막지 않는다. 대상 선택은 이름 규칙이라 시험 fixture도 같은 규칙으로 평가된다.
         */
        fun cancellationIndependentOfEntitlement(): ArchRule =
            ArchRuleDefinition.noClasses().that(DescribedPredicate.describe("cancellation services") { c: JavaClass -> CANCEL_SERVICE.matches(c.simpleName) })
                .should().dependOnClassesThat().haveFullyQualifiedName("$BASE_PACKAGE.payment.application.required.EntitlementHeadLockPort")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("$BASE_PACKAGE.payment.application.required.PaymentEligibilityPort")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("$BASE_PACKAGE.payment.application.required.AuthorizationAdmissionPort")
                .orShould().dependOnClassesThat().haveSimpleNameStartingWith("EntitlementEvaluation")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("$ENTITLEMENT.domain.EntitlementEvaluator")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("$ENTITLEMENT.application.provided.EntitlementHeadLock")
                .orShould().dependOnClassesThat().haveFullyQualifiedName(STORE_PORT)
                .`as`("cancellation services do not depend on the entitlement head lock, eligibility, admission or evaluation (MCODE-SNAPSHOT-GUARD-001 T-21)")

        private fun nameIn(vararg owners: String) = DescribedPredicate.describe<JavaClass>(owners.joinToString(" or ")) { c ->
            owners.any { c.name == it || c.name.startsWith("$it$") }
        }

        private fun access(description: String, test: (JavaAccess<*>) -> Boolean) = object : DescribedPredicate<JavaAccess<*>>(description) {
            override fun test(access: JavaAccess<*>): Boolean = test(access)
        }

        /** head 쓰기 경로: Port·구현의 `updateHead` 접근은 Inbox 서비스만, Entity 코드 열 쓰기(setter·field)는 Store 구현(과 Entity 자신)만. 대상 = `com.paycore..`(fixture 포함). */
        fun headWritesOnlyThroughInbox(): ArchRule =
            ArchRuleDefinition.noClasses().that().resideInAPackage("com.paycore..").and(DescribedPredicate.not(nameIn(INBOX_SERVICE)))
                .should().accessTargetWhere(
                    access("target is EntitlementProjectionStore.updateHead") { a ->
                        // 구현 내부(번역 lambda — JVM 이름 updateHead + lambda 접미사)는 쓰기 경로의 일부다 — 호출자 제한 대상이 아니다.
                        a.target.owner.name in setOf(STORE_PORT, STORE_IMPL) && kotlinSourceName(a.target.name) == "updateHead" && !a.originOwner.name.startsWith(STORE_IMPL)
                    },
                )
                .orShould().accessTargetWhere(
                    access("target writes JpaEntitlementHeadEntity.merchantCode") { a ->
                        a.target.owner.name == HEAD_ENTITY && kotlinSourceName(a.target.name) == "setMerchantCode" &&
                            !(a.originOwner.name == STORE_IMPL || a.originOwner.name.startsWith(HEAD_ENTITY))
                    },
                )
                .`as`("only EntitlementInboxService writes the head, only JpaEntitlementProjectionStore writes the head code column (MCODE-SNAPSHOT-GUARD-001 P-10)")

        /** head 값(코드 포함) 생성: `EntitlementHead` 생성자·`copy` 접근은 적용 규칙·head 자신·Store 행 복원뿐. */
        fun headValuesOnlyFromApplicationRule(): ArchRule =
            ArchRuleDefinition.noClasses().that().resideInAPackage("com.paycore..")
                .and(DescribedPredicate.not(nameIn("$ENTITLEMENT.domain.SnapshotApplicationRule", HEAD, STORE_IMPL)))
                .should().accessTargetWhere(
                    access("target is an EntitlementHead constructor or copy") { a ->
                        a.target.owner.name == HEAD && kotlinSourceName(a.target.name) in setOf("<init>", "copy")
                    },
                )
                .`as`("only SnapshotApplicationRule builds a head value with its merchant code (the store only restores rows)")
    }
}

private val JavaAccess<*>.originOwner: JavaClass get() = origin.owner
