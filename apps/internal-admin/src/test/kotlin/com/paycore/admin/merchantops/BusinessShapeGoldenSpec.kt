package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.adapter.integration.MasterResponseShape
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.io.File

/**
 * BUSINESS-PROFILE-001 BIZ-3 인계 ①(BIZ-2 리뷰 MINOR-3·E-16): MASTER `BusinessProfileApiSpec`이 실제 응답 생성기로 고정한 골든 `business-profile-response-shapes-v4.golden.json`(ADMIN-BIZ-UI-FB-001 B3 — 목록 `representativeName` 원문; BIZ-GUIDE-ALIGN-001 S2·S3 — 값 커서·`merchantCount`, v2·v3 파일은 보존만)의
 * **ADMIN 바이트 동일 사본**을 `MasterResponseShape`의 사업자 모양으로 읽는다(10개 모양 — 키 집합 정확 일치, MERCHANT-CODE-001 §1.5 교훈: 배포 경계에서 두 앱이 갈라지지 않게).
 * 골든 값은 Demo 값이다(운영값 아님). 대조군: 키 추가·누락, 옛 v1 키 `registrationNumberMasked`(M-1), 진위확인 VERIFIED, 다른 거절의 existing, 중복 거절의 existing 누락, fieldErrors 문법·code 밖.
 */
class BusinessShapeGoldenSpec : BehaviorSpec({

    val mapper = JsonMapper.builder().build()
    // BIZ-GUIDE-ALIGN-001 S2·S3(한 배포 단위 — 골든 v4): 목록 `next` 값 커서, 번호 조회 항목·중복 existing `merchantCount`. v3 사본은 보존만(바이트 동일 대조).
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤⑥): 현재 계약 = v5(상세 업무 담당자 2명·`roles`). v4 사본은 보존만(바이트 동일 대조).
    val resource = BusinessShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v5.golden.json")!!
    val golden: JsonNode = mapper.readTree(resource.readText(Charsets.UTF_8))
    fun copy(name: String): ObjectNode = golden.get(name).deepCopy() as ObjectNode
    fun parses(shape: MasterResponseShape, node: JsonNode): Boolean = runCatching { shape.read(node) }.isSuccess
    fun firstItem(node: ObjectNode): ObjectNode = (node.get("items") as ArrayNode).get(0) as ObjectNode

    val shapes: Map<String, MasterResponseShape> = linkedMapOf(
        "list" to MasterResponseShape.BUSINESS_LIST, "lookupFound" to MasterResponseShape.BUSINESS_LOOKUP, "lookupNotFound" to MasterResponseShape.BUSINESS_LOOKUP,
        "detail" to MasterResponseShape.BUSINESS_DETAIL, "history" to MasterResponseShape.BUSINESS_HISTORY, "commandSucceeded" to MasterResponseShape.BUSINESS_COMMAND_SUCCEEDED,
        "commandReplayed" to MasterResponseShape.BUSINESS_COMMAND_SUCCEEDED, "duplicateRejected" to MasterResponseShape.BUSINESS_DUPLICATE_REJECTED,
        "otherRejected" to MasterResponseShape.COMMAND_REJECTED, "validationFailed" to MasterResponseShape.BUSINESS_VALIDATION_FAILED,
    )

    Given("BIZ-3 인계 ① the golden produced by MASTER (BIZ-2)") {
        Then("the ADMIN copy is byte-identical to the MASTER golden (no silent drift between the two apps)") {
            val master = File(System.getProperty("user.dir")).resolve("../master-api/src/test/resources/contracts/business-profile-response-shapes-v5.golden.json")
            master.isFile shouldBe true
            resource.readBytes().toList() shouldBe master.readBytes().toList()
            val masterV4 = File(System.getProperty("user.dir")).resolve("../master-api/src/test/resources/contracts/business-profile-response-shapes-v4.golden.json")
            BusinessShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v4.golden.json")!!.readBytes().toList() shouldBe masterV4.readBytes().toList()
            // 보존 사본(v3)도 MASTER 사본과 바이트 동일(읽기 대조용 — 지금 모양 검사는 v4).
            val masterV3 = File(System.getProperty("user.dir")).resolve("../master-api/src/test/resources/contracts/business-profile-response-shapes-v3.golden.json")
            BusinessShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v3.golden.json")!!.readBytes().toList() shouldBe masterV3.readBytes().toList()
        }

        Then("the golden has exactly the 10 shapes of §6.8 and each parses with its ADMIN shape, re-emitting the same document (key set and order exact)") {
            golden.propertyNames().toList() shouldBe shapes.keys.toList()
            shapes.forEach { (name, shape) ->
                withClue(name) {
                    val read = shape.read(golden.get(name))
                    mapper.readTree(mapper.writeValueAsString(read)) shouldBe golden.get(name)
                    mapper.writeValueAsString(read) shouldBe mapper.writeValueAsString(golden.get(name))
                }
            }
        }

        Then("control: one extra key or one missing key fails every shape (fail-closed)") {
            shapes.forEach { (name, shape) ->
                withClue(name) {
                    parses(shape, copy(name).also { it.put("unexpected", "x") }) shouldBe false
                    parses(shape, copy(name).also { it.remove(it.propertyNames().first()) }) shouldBe false
                }
            }
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).remove("representativeCount") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, copy("detail").also { (it.get("registration") as ObjectNode).remove("email") }) shouldBe false
        }

        Then("M-1 (BRN-UNMASK-001 v2): the old v1 key registrationNumberMasked fails anywhere — added next to registrationNumber or in its place (list item, lookup item, detail business, duplicate existing)") {
            // 기대값 변경(BRN-UNMASK-001 M-1 — Coordinator 결정: 응답 필드 이름 registrationNumber, v2 계약): 옛 이름이 오면 키 집합이 달라 해석 불가(fail-closed).
            fun renamed(node: ObjectNode) = node.also { it.put("registrationNumberMasked", it.get("registrationNumber").asString()); it.remove("registrationNumber") }
            golden.get("list").get("items").get(0).has("registrationNumberMasked") shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("registrationNumberMasked", "0000000000") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).put("registrationNumberMasked", "0000000000") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, copy("detail").also { (it.get("business") as ObjectNode).put("registrationNumberMasked", "0000000000") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { (it.get("existing") as ObjectNode).put("registrationNumberMasked", "0000000000") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { renamed(firstItem(it)) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { renamed(firstItem(it)) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, copy("detail").also { renamed(it.get("business") as ObjectNode) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { renamed(it.get("existing") as ObjectNode) }) shouldBe false
        }

        Then("ADMIN-BIZ-UI-FB-001 B3 T3-11 (D-GOV-028 ①, same deploy unit): list items carry representativeName; the old MASTER key representativeNameMasked fails (in place of or next to the new key) → 503 upstream") {
            golden.get("list").get("items").get(0).get("representativeName").asString() shouldBe "DEMO 대표"
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("representativeNameMasked", "D******") }) shouldBe false
            parses(
                MasterResponseShape.BUSINESS_LIST,
                copy("list").also { firstItem(it).let { item -> item.put("representativeNameMasked", item.get("representativeName").asString()); item.remove("representativeName") } },
            ) shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).remove("representativeName") }) shouldBe false
            // ADMIN이 붙이는 화면용 키는 MASTER 문서에 오면 해석 불가(MASTER는 역할을 모른다 — 투영은 ADMIN만).
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("representativeNameView", "RAW") }) shouldBe false
            // 값 규칙(PERSON_NAME = plain(50)): 원문 이름·null 통과, 앞뒤 공백·제어문자·51자 거부.
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("representativeName", "홍길동") }) shouldBe true
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).putNull("representativeName") }) shouldBe true
            listOf(" 홍길동", "홍길동 ", "홍\u0000동", "가".repeat(51)).forEach { v ->
                withClue(v) { parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("representativeName", v) }) shouldBe false }
            }
            // v2 사본(옛 키)은 이제 해석 불가 — 한쪽만 배포되면 목록이 fail-closed.
            val v2 = mapper.readTree(BusinessShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v2.golden.json")!!.readText(Charsets.UTF_8))
            parses(MasterResponseShape.BUSINESS_LIST, v2.get("list")) shouldBe false
        }

        Then("BRN-UNMASK-001 registrationNumber carries the raw 10 digits (D-BIZ-007·D-PII-001 ①): the old masked value, hyphens, 9/11 digits fail in every business shape") {
            // 기대값 변경(BRN-UNMASK-001 — D-BIZ-007): 옛 마스킹 모양(앞 3자리 + *******)은 이제 해석 불가(MASTER와 같은 배포 단위 — 과도기 형식 없음, fail-closed).
            val bad = listOf("000*******", "000-00-00000", "000000000", "00000000000", "０００００００００００")
            golden.get("list").get("items").get(0).get("registrationNumber").asString() shouldBe "0000000000"
            bad.forEach { v ->
                withClue(v) {
                    parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("registrationNumber", v) }) shouldBe false
                    parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).put("registrationNumber", v) }) shouldBe false
                    parses(MasterResponseShape.BUSINESS_DETAIL, copy("detail").also { (it.get("business") as ObjectNode).put("registrationNumber", v) }) shouldBe false
                    parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { (it.get("existing") as ObjectNode).put("registrationNumber", v) }) shouldBe false
                }
            }
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("registrationNumber", "7319024863") }) shouldBe true
        }

        Then("BIZ-GUIDE-ALIGN-001 T1-17 (BR-BIZ-455): a stored checksum-mismatch number passes every shape that reads stored numbers — list, lookup, detail, duplicate existing (format only, never 503)") {
            val stored = TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID // 의도된 Invalid Fixture: 체크섬 규칙 전에 저장된 행의 번호
            TestRegistrationNumbers.isChecksumValid(stored) shouldBe false
            golden.get("list").get("items").get(1).get("registrationNumber").asString() shouldBe "9999999999" // 골든 v3의 옛 사업자 행도 체크섬 불일치 번호다
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("registrationNumber", stored) }) shouldBe true
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).put("registrationNumber", stored) }) shouldBe true
            parses(MasterResponseShape.BUSINESS_DETAIL, copy("detail").also { (it.get("business") as ObjectNode).put("registrationNumber", stored) }) shouldBe true
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { (it.get("existing") as ObjectNode).put("registrationNumber", stored) }) shouldBe true
            // 리뷰 MINOR-3: 가맹점 목록(DIRECTORY)·가맹점 상세(등록 뒤 화면이 읽는 응답 — DETAIL)도 같은 REGISTRATION_NUMBER 모양을 공유한다(골든 v2 사본에서 번호만 바꿈).
            val merchantGolden = mapper.readTree(BusinessShapeGoldenSpec::class.java.getResource("/contracts/merchant-ops-response-shapes-v2.golden.json")!!.readText(Charsets.UTF_8))
            fun merchantCopy(name: String) = merchantGolden.get(name).deepCopy() as ObjectNode
            parses(MasterResponseShape.DIRECTORY, merchantCopy("list").also { firstItem(it).put("registrationNumber", stored) }) shouldBe true
            parses(MasterResponseShape.DETAIL, merchantCopy("detail").also { (it.get("business") as ObjectNode).put("registrationNumber", stored) }) shouldBe true
            parses(MasterResponseShape.DIRECTORY, merchantCopy("list").also { firstItem(it).put("registrationNumber", "123-45-67890") }) shouldBe false // 대조: 형식은 여전히 본다
        }

        Then("BIZ-GUIDE-ALIGN-001 T2-11: list next accepts only the MASTER value cursor shape (incl. the 571-char longest vector and exactly 1,024 chars); the old bare business key, 1,025 chars and bad pieces fail → 503") {
            fun withNext(value: String?) = copy("list").also { if (value == null) it.putNull("next") else it.put("next", value) }
            val id = "biz_01JC0000000000000000000000"
            val longest = "$id.1.N.A." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("😀".repeat(100).toByteArray(Charsets.UTF_8))
            longest.length shouldBe 571
            parses(MasterResponseShape.BUSINESS_LIST, withNext(longest)) shouldBe true
            parses(MasterResponseShape.BUSINESS_LIST, withNext("$id.1.N.A." + "A".repeat(987))) shouldBe true // 1,024자
            parses(MasterResponseShape.BUSINESS_LIST, withNext(null)) shouldBe true
            listOf(
                id, "$id.1.N.A." + "A".repeat(988), "$id.2.C.D.MTc5", "$id.1.X.D.MTc5", "$id.1.C.Z.MTc5", "$id.1.C.D.", "$id.1.C.D.MTc5=", "$id.1.C.D.MT+5", "mer_01JC0000000000000000000000.1.C.D.MTc5",
            ).forEach { v -> withClue(v.take(60)) { parses(MasterResponseShape.BUSINESS_LIST, withNext(v)) shouldBe false } }
            // v3 사본(옛 next = 사업자 키 단독)은 이제 해석 불가 — 한쪽만 배포되면 목록이 fail-closed.
            val v3 = mapper.readTree(BusinessShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v3.golden.json")!!.readText(Charsets.UTF_8))
            parses(MasterResponseShape.BUSINESS_LIST, v3.get("list")) shouldBe false
        }

        Then("BIZ-GUIDE-ALIGN-001 T3-05: the lookup item has exactly 6 keys and the duplicate existing 5 (merchantCount ≥ 0 after registrationStatus); the old 4/5-key v3 shapes fail") {
            golden.get("lookupFound").get("items").get(0).propertyNames().toList() shouldBe
                listOf("businessId", "businessName", "registrationNumber", "registrationStatus", "merchantCount", "businessContractStatus")
            golden.get("duplicateRejected").get("existing").propertyNames().toList() shouldBe listOf("businessId", "businessName", "registrationNumber", "registrationStatus", "merchantCount")
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).put("merchantCount", 0) }) shouldBe true
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { (it.get("existing") as ObjectNode).put("merchantCount", 120) }) shouldBe true
            listOf<(ObjectNode) -> Unit>({ it.put("merchantCount", -1) }, { it.put("merchantCount", "1") }, { it.putNull("merchantCount") }, { it.remove("merchantCount") }, { it.put("merchantCount", 1.5) })
                .forEachIndexed { i, mutate ->
                    withClue(i) {
                        parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { mutate(firstItem(it)) }) shouldBe false
                        parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { mutate(it.get("existing") as ObjectNode) }) shouldBe false
                    }
                }
            val v3 = mapper.readTree(BusinessShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v3.golden.json")!!.readText(Charsets.UTF_8))
            parses(MasterResponseShape.BUSINESS_LOOKUP, v3.get("lookupFound")) shouldBe false
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, v3.get("duplicateRejected")) shouldBe false
            parses(MasterResponseShape.BUSINESS_LOOKUP, v3.get("lookupNotFound")) shouldBe true // 빈 목록은 모양이 같다(찾음·못 찾음 같은 모양 — BR-BIZ-037)
        }

        Then("MERCHANT-FLOW-001 FLOW-2d (Coordinator 결정 (a)): the lookup item carries businessContractStatus (null or one of the five contract statuses); missing or unknown fails; the duplicate existing keeps its 5 keys") {
            golden.get("lookupFound").get("items").get(0).get("businessContractStatus").asString() shouldBe "ACTIVE"
            listOf("NOT_YET_EFFECTIVE", "ACTIVE", "SUSPENDED", "TERMINATED", "EXPIRED").forEach { v ->
                withClue(v) { parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).put("businessContractStatus", v) }) shouldBe true }
            }
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).putNull("businessContractStatus") }) shouldBe true
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).remove("businessContractStatus") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { firstItem(it).put("businessContractStatus", "APPROVED") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { (it.get("existing") as ObjectNode).put("businessContractStatus", "ACTIVE") }) shouldBe false
        }

        Then("ADMIN-BIZ-UI-FB-001 B2: list items carry createdAt (UTC ms) and contractSummary {kind, status} — CONTRACT + one of 5 contract statuses, INTAKE + one of 4 intake statuses, NONE + null; anything else fails") {
            golden.get("list").get("items").get(0).get("contractSummary").toString() shouldBe """{"kind":"CONTRACT","status":"ACTIVE"}"""
            golden.get("list").get("items").get(1).get("contractSummary").toString() shouldBe """{"kind":"NONE","status":null}"""
            fun withSummary(kind: String, status: String?) = copy("list").also { list ->
                val summary = mapper.createObjectNode().put("kind", kind)
                if (status == null) summary.putNull("status") else summary.put("status", status)
                firstItem(list).set("contractSummary", summary)
            }
            val contract = listOf("NOT_YET_EFFECTIVE", "ACTIVE", "SUSPENDED", "TERMINATED", "EXPIRED")
            val intake = listOf("CONSULTING", "DOCUMENT_RECEIVED", "COMPLETED", "REJECTED")
            contract.forEach { v -> withClue(v) { parses(MasterResponseShape.BUSINESS_LIST, withSummary("CONTRACT", v)) shouldBe true } }
            intake.forEach { v -> withClue(v) { parses(MasterResponseShape.BUSINESS_LIST, withSummary("INTAKE", v)) shouldBe true } }
            parses(MasterResponseShape.BUSINESS_LIST, withSummary("NONE", null)) shouldBe true
            // 종류와 상태 목록이 엇갈리면(계약 종류 + 접수 상태 등)·상태 누락·NONE에 상태·모르는 종류/상태('승인' 류 포함)·옛 접수 TERMINATED는 해석 불가.
            intake.forEach { v -> withClue(v) { parses(MasterResponseShape.BUSINESS_LIST, withSummary("CONTRACT", v)) shouldBe false } }
            contract.forEach { v -> withClue(v) { parses(MasterResponseShape.BUSINESS_LIST, withSummary("INTAKE", v)) shouldBe false } }
            listOf("CONTRACT" to null, "INTAKE" to null, "NONE" to "ACTIVE", "NONE" to "", "APPROVED" to "ACTIVE", "CONTRACT" to "APPROVED", "INTAKE" to "TERMINATED", "contract" to "ACTIVE")
                .forEach { (k, v) -> withClue("$k/$v") { parses(MasterResponseShape.BUSINESS_LIST, withSummary(k, v)) shouldBe false } }
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).remove("contractSummary") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { (firstItem(it).get("contractSummary") as ObjectNode).remove("status") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { (firstItem(it).get("contractSummary") as ObjectNode).put("contractSeq", 1) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("contractSummary", "ACTIVE") }) shouldBe false
            // 최초 저장일: 필수·시각 형식(UTC ms).
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).remove("createdAt") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).putNull("createdAt") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LIST, copy("list").also { firstItem(it).put("createdAt", "2026-11-17") }) shouldBe false
        }

        Then("control: verification other than NOT_CHECKED, two lookup items, an existing on another rejection and a duplicate without existing fail") {
            parses(MasterResponseShape.BUSINESS_DETAIL, copy("detail").also { (it.get("business") as ObjectNode).put("verificationStatus", "VERIFIED") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_LOOKUP, copy("lookupFound").also { (it.get("items") as ArrayNode).add(firstItem(it).deepCopy()) }) shouldBe false
            parses(MasterResponseShape.COMMAND_REJECTED, copy("otherRejected").also { it.set("existing", golden.get("duplicateRejected").get("existing").deepCopy()) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("duplicateRejected").also { it.remove("existing") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DUPLICATE_REJECTED, copy("otherRejected")) shouldBe false
            parses(MasterResponseShape.BUSINESS_COMMAND_SUCCEEDED, copy("commandSucceeded").also { it.put("reference", "mer_01JC0000000000000000000001") }) shouldBe false
        }

        Then("BIZ-3 인계 ② fieldErrors: categories TOO_MANY and representatives[i].type parse; a path outside §4.6, an unknown code or a value key fail") {
            fun withErrors(vararg errors: Pair<String, String>) = copy("validationFailed").also { v ->
                val list = mapper.createArrayNode()
                errors.forEach { (p, c) -> list.add(mapper.createObjectNode().put("path", p).put("code", c)) }
                v.set("fieldErrors", list)
            }
            parses(MasterResponseShape.BUSINESS_VALIDATION_FAILED, withErrors("categories" to "TOO_MANY", "representatives[1].type" to "FORMAT", "contacts[4].primary" to "PRIMARY_MULTIPLE")) shouldBe true
            parses(MasterResponseShape.BUSINESS_VALIDATION_FAILED, withErrors("representatives[0].representativeType" to "FORMAT")) shouldBe false
            parses(MasterResponseShape.BUSINESS_VALIDATION_FAILED, withErrors("registrationNumber.value" to "FORMAT")) shouldBe false
            parses(MasterResponseShape.BUSINESS_VALIDATION_FAILED, withErrors("displayName" to "BAD_CODE")) shouldBe false
            // BIZ-3 리뷰 NIT-4: 오류 0개인 400은 모양 위반.
            parses(MasterResponseShape.BUSINESS_VALIDATION_FAILED, withErrors()) shouldBe false
            parses(
                MasterResponseShape.BUSINESS_VALIDATION_FAILED,
                copy("validationFailed").also { ((it.get("fieldErrors") as ArrayNode).get(0) as ObjectNode).put("value", "7319024863") },
            ) shouldBe false
        }

        Then("B4 T4-06 / BIZ-KYC-CONTACT-001 T2-06: detail contacts ≤ 5 with roles (6 → unreadable 503), registeredBy·salesManager·latestAssignmentSeq·salesManagerRequired exact; proposal originals and history rows keep 5 contacts") {
            fun detail() = copy("detail")
            fun business(node: ObjectNode) = node.get("business") as ObjectNode
            fun manager(node: ObjectNode) = node.get("salesManager") as ObjectNode
            val goldenDetail = golden.get("detail")
            goldenDetail.get("business").get("registeredBy").asString() shouldBe "admin:adm_01JC00000000000000000000V1"
            goldenDetail.get("salesManager").propertyNames().toList() shouldBe listOf("managerRef", "assignmentSeq", "since")
            // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤, 옛 B4 '2명 해석 불가' 대체): 업무 담당자 2명(v5 골든)·5명 통과, 6명 해석 불가, 0명(DRAFT) 통과.
            goldenDetail.get("contacts").size() shouldBe 2
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { a -> repeat(3) { (a.get("contacts") as ArrayNode).add(a.get("contacts").get(1).deepCopy()) } }) shouldBe true
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { a -> repeat(4) { (a.get("contacts") as ArrayNode).add(a.get("contacts").get(1).deepCopy()) } }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.set("contacts", mapper.createArrayNode()) }) shouldBe true
            // 역할: 옛 v4 모양(roles 없음)·빈 배열·모르는 이름·중복·문자열이 아닌 값 해석 불가(fail-closed).
            fun firstContact(node: ObjectNode) = (node.get("contacts") as ArrayNode).get(0) as ObjectNode
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { firstContact(it).remove("roles") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { firstContact(it).putArray("roles") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { firstContact(it).putArray("roles").add("PRIMARY").add("OWNER") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { firstContact(it).putArray("roles").add("PRIMARY").add("PRIMARY") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { firstContact(it).putArray("roles").add(1) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { firstContact(it).putArray("roles").add("PRIMARY").add("CONTRACT").add("SETTLEMENT").add("TECHNICAL").add("SECURITY") }) shouldBe true
            // 등록 담당자 원 참조: 행위자 문법(관리자·Demo seed·이관 시스템 행위자 통과), 누락·null·형식 밖 거부.
            listOf("admin:adm_01JC00000000000000000000V2", "system:demo-seed", "system:migration").forEach { v ->
                withClue(v) { parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { business(it).put("registeredBy", v) }) shouldBe true }
            }
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { business(it).remove("registeredBy") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { business(it).putNull("registeredBy") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { business(it).put("registeredBy", "admin:adm 01") }) shouldBe false
            // 영업 담당자: null 통과, 관리자 계정·정확히 system:demo-seed만(§4.11), 다른 system:*·옛 형식·순번 0·키 추가/누락 거부.
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.putNull("salesManager"); it.put("latestAssignmentSeq", 0); it.put("salesManagerRequired", false) }) shouldBe true
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { manager(it).put("managerRef", "system:demo-seed") }) shouldBe true
            listOf("system:migration", "system:demo-seedx", "adm_01JC00000000000000000000S1", "admin:adm_01JC0000000000000000000S1", "admin:operator", "").forEach { v ->
                withClue(v) { parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { manager(it).put("managerRef", v) }) shouldBe false }
            }
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { manager(it).put("assignmentSeq", 0) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { manager(it).put("endedAt", "2026-11-17T01:00:00.000Z") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { manager(it).remove("since") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.remove("salesManager") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.remove("latestAssignmentSeq") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.put("latestAssignmentSeq", -1) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.remove("salesManagerRequired") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.put("salesManagerRequired", "true") }) shouldBe false
            // ADMIN 화면용 키(투영 결과)는 MASTER 문서에 오면 해석 불가.
            parses(MasterResponseShape.BUSINESS_DETAIL, detail().also { it.putNull("registrant") }) shouldBe false
            // 옛 제안 원문(제안 원문 모양 max 5 유지)·이력 담당자 행(max 20 유지)은 5명도 읽는다.
            val contact = mapper.createObjectNode().put("name", "DEMO 담당").put("email", "d@paycore.test").put("phoneNumber", "01000000000").put("primary", false)
            val original = mapper.createObjectNode().put("proposalId", "bcp_01JC00000000000000000000P1").put("businessId", "biz_01JC00000000000000000000B1").also { o ->
                val content = o.putObject("content")
                content.put("businessType", "CORPORATION").put("displayName", "DEMO 사업자")
                content.putObject("registration").putNull("corporateRegistrationNumber").putNull("openingDate").put("countryCode", "KR").putNull("englishName").putNull("phoneNumber").putNull("email")
                content.putArray("representatives")
                content.putArray("categories")
                content.putArray("addresses")
                content.putArray("contacts").also { a -> repeat(5) { a.add(contact.deepCopy()) } }
            }
            parses(MasterResponseShape.BUSINESS_PROPOSAL_ORIGINAL, original) shouldBe true
            parses(MasterResponseShape.BUSINESS_PROPOSAL_ORIGINAL, original.deepCopy().also { ((it.get("content") as ObjectNode).get("contacts") as ArrayNode).add(contact.deepCopy()) }) shouldBe false
            val consolidated = copy("history").also { h ->
                val items = h.get("items") as ArrayNode
                val row = (0 until items.size()).map { items.get(it) }.first { it.get("changeType")?.asString() == "BusinessContactsConsolidated" }.get("changes").get(0) as ObjectNode
                (row.get("ended") as ArrayNode).let { ended -> repeat(3) { ended.add(ended.get(0).deepCopy()) } }
            }
            parses(MasterResponseShape.BUSINESS_HISTORY, consolidated) shouldBe true
            // BIZ-KYC-CONTACT-001 S2(§6.8 — rev 0.3a MINOR-1 (b)): 이력·제안 원문 담당자 행의 `roles`(이력 = enum 순서 문자열, 원문 = 배열 — 기본값이면 키 없음).
            val withRoles = copy("history").also { h ->
                val items = h.get("items") as ArrayNode
                val row = (0 until items.size()).map { items.get(it) }.first { it.get("changeType")?.asString() == "BusinessContactsConsolidated" }.get("changes").get(0) as ObjectNode
                ((row.get("ended") as ArrayNode).get(0) as ObjectNode).let { r -> r.remove("order"); r.put("roles", "CONTRACT,SETTLEMENT"); r.put("order", 1) }
            }
            parses(MasterResponseShape.BUSINESS_HISTORY, withRoles) shouldBe true
            listOf("OWNER", "PRIMARY,", ",PRIMARY", "PRIMARY SETTLEMENT", "").forEach { v ->
                withClue(v) {
                    val bad = withRoles.deepCopy().also { h ->
                        val items = h.get("items") as ArrayNode
                        val row = (0 until items.size()).map { items.get(it) }.first { it.get("changeType")?.asString() == "BusinessContactsConsolidated" }.get("changes").get(0) as ObjectNode
                        ((row.get("ended") as ArrayNode).get(0) as ObjectNode).put("roles", v)
                    }
                    parses(MasterResponseShape.BUSINESS_HISTORY, bad) shouldBe false
                }
            }
            parses(
                MasterResponseShape.BUSINESS_PROPOSAL_ORIGINAL,
                original.deepCopy().also { (((it.get("content") as ObjectNode).get("contacts") as ArrayNode).get(0) as ObjectNode).putArray("roles").add("SETTLEMENT") },
            ) shouldBe true
            parses(
                MasterResponseShape.BUSINESS_PROPOSAL_ORIGINAL,
                original.deepCopy().also { (((it.get("content") as ObjectNode).get("contacts") as ArrayNode).get(0) as ObjectNode).putArray("roles") },
            ) shouldBe false
        }

        Then("ADMIN-BIZ-UI-FB-001 B4 T4-18: the history salesManager entry is a dedicated variant — refs or null only; arbitrary strings, other system:* and the generic value forms with field salesManager fail") {
            fun items(node: ObjectNode): List<JsonNode> = (node.get("items") as ArrayNode).let { a -> (0 until a.size()).map { a.get(it) } }
            fun salesManagerEntry(node: ObjectNode): ObjectNode =
                items(node).first { it.get("changeType")?.asString() == "BusinessSalesManagerAssigned" }.get("changes").get(0) as ObjectNode
            val goldenEntry = salesManagerEntry(copy("history"))
            goldenEntry.toString() shouldBe """{"field":"salesManager","before":null,"after":"admin:adm_01JC00000000000000000000S1"}"""
            items(copy("history")).map { it.get("changeType").asString() }.takeLast(2) shouldBe listOf("BusinessSalesManagerAssigned", "BusinessContactsConsolidated")
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).put("before", "admin:adm_01JC00000000000000000000S2") }) shouldBe true
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).put("before", "system:demo-seed") }) shouldBe true
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).putNull("after") }) shouldBe true
            listOf("홍길동", "system:migration", "admin:adm_x", "").forEach { v ->
                withClue(v) {
                    parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).put("after", v) }) shouldBe false
                    parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).put("before", v) }) shouldBe false
                }
            }
            // 생성 모양(after만)·행 변경 모양·키 추가는 salesManager에 없다.
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).remove("before") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).put("assignmentSeq", 1) }) shouldBe false
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { salesManagerEntry(it).also { e -> e.remove("before"); e.remove("after"); e.putArray("added") } }) shouldBe false
        }

        Then("ADMIN-BIZ-UI-FB-001 B4 리뷰 MINOR-1: the approval proposal view does not accept the salesManager variant (no ADMIN projection on that path — fail-closed); the usual entries still parse") {
            fun view(change: String) = mapper.readTree(
                """{"proposalId":"bcp_01JC0000000000000000000001","businessId":"biz_01JC0000000000000000000001","baseVersion":0,"contentDigest":"h1:${"ab".repeat(32)}",""" +
                    """"displayName":"새 상호","changedFields":["displayName"],"importantFields":["displayName"],"representativeChanged":false,"subjectCorrection":false,""" +
                    """"changes":[$change],"requestedBy":"admin:adm_01JC00000000000000000000V1","requestedAt":"2026-11-28T01:00:00.000Z"}""",
            )
            parses(MasterResponseShape.BUSINESS_PROPOSAL_VIEW, view("""{"field":"displayName","before":"옛 상호","after":"새 상호"}""")) shouldBe true
            parses(MasterResponseShape.BUSINESS_PROPOSAL_VIEW, view("""{"field":"salesManager","before":null,"after":"admin:adm_01JC00000000000000000000S1"}""")) shouldBe false
            parses(MasterResponseShape.BUSINESS_PROPOSAL_VIEW, view("""{"field":"salesManager","before":"system:demo-seed","after":null}""")) shouldBe false
        }

        Then("ADMIN-BIZ-UI-FB-001 B4 NIT-E: create/complete rejections BUSINESS_SALES_MANAGER_REQUIRED·CHANGED parse with the common rejected shape; the assign command rejected set is closed") {
            listOf("BUSINESS_SALES_MANAGER_REQUIRED", "BUSINESS_SALES_MANAGER_CHANGED").forEach { code ->
                withClue(code) { parses(MasterResponseShape.COMMAND_REJECTED, copy("otherRejected").also { it.put("rejection", code) }) shouldBe true }
            }
            MasterResponseShape.SALES_MANAGER_REJECTIONS.forEach { code ->
                withClue(code) { parses(MasterResponseShape.SALES_MANAGER_REJECTED, copy("otherRejected").also { it.put("rejection", code) }) shouldBe true }
            }
            listOf("BUSINESS_VERSION_CONFLICT", "BUSINESS_REGISTRATION_NUMBER_DUPLICATE", "CONTRACT_INTAKE_NOT_FOUND").forEach { code ->
                withClue(code) { parses(MasterResponseShape.SALES_MANAGER_REJECTED, copy("otherRejected").also { it.put("rejection", code) }) shouldBe false }
            }
            parses(MasterResponseShape.SALES_MANAGER_REJECTED, copy("otherRejected").also { it.put("rejection", "BUSINESS_SALES_MANAGER_REQUIRED"); it.put("reference", "biz_01JC00000000000000000000B1") }) shouldBe false
            fun withErrors(vararg errors: Pair<String, String>) = copy("validationFailed").also { v ->
                val list = mapper.createArrayNode()
                errors.forEach { (p, c) -> list.add(mapper.createObjectNode().put("path", p).put("code", c)) }
                v.set("fieldErrors", list)
            }
            parses(MasterResponseShape.SALES_MANAGER_VALIDATION_FAILED, withErrors("manager" to "FORMAT", "reason" to "CARD_NUMBER_PATTERN")) shouldBe true
            parses(MasterResponseShape.SALES_MANAGER_VALIDATION_FAILED, withErrors("salesManager" to "FORMAT")) shouldBe false
            parses(MasterResponseShape.SALES_MANAGER_VALIDATION_FAILED, withErrors("displayName" to "FORMAT")) shouldBe false
            // 생성·등록 완료 400의 salesManager path(MASTER 형식 FORMAT·REQUIRED).
            parses(MasterResponseShape.BUSINESS_VALIDATION_FAILED, withErrors("salesManager" to "FORMAT")) shouldBe true
        }

        Then("control: history changes accept only the §5.6 entry forms (value before/after, rows ended/added with fixed row keys)") {
            fun changes(node: ObjectNode): ArrayNode = ((node.get("items") as ArrayNode).get(1) as ObjectNode).get("changes") as ArrayNode
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { (changes(it).get(0) as ObjectNode).put("field", "registrationNumber") }) shouldBe false
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { (changes(it).get(1) as ObjectNode).remove("added") }) shouldBe false
            parses(
                MasterResponseShape.BUSINESS_HISTORY,
                copy("history").also { (((changes(it).get(1) as ObjectNode).get("ended") as ArrayNode).get(0) as ObjectNode).put("phoneNumberRaw", "01073190248") },
            ) shouldBe false
            parses(MasterResponseShape.BUSINESS_HISTORY, copy("history").also { (changes(it).get(0) as ObjectNode).set("ended", mapper.createArrayNode()) }) shouldBe false
        }
    }
})
