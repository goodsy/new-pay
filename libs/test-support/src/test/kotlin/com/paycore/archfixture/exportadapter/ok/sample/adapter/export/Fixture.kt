// 아키텍처 규칙 meta-test fixture(테스트 소스 전용, 업무 의미 없음). PayCoreArchitectureRulesSpec 참고.
package com.paycore.archfixture.exportadapter.ok.sample.adapter.export

import com.paycore.archfixture.exportadapter.ok.sample.application.required.SheetWriter

class InMemorySheetWriter : SheetWriter {
    override fun write(rows: List<String>): ByteArray = rows.joinToString().toByteArray()
}
