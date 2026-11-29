// 아키텍처 규칙 meta-test fixture(테스트 소스 전용, 업무 의미 없음). PayCoreArchitectureRulesSpec 참고.
package com.paycore.archfixture.exportadapter.badweb.sample.adapter.web

import com.paycore.archfixture.exportadapter.badweb.sample.adapter.export.InMemorySheetWriter

class SheetDownloadEndpoint(private val writer: InMemorySheetWriter) {
    fun download(): ByteArray = writer.write()
}
