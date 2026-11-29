// 아키텍처 규칙 meta-test fixture(테스트 소스 전용, 업무 의미 없음). PayCoreArchitectureRulesSpec 참고.
package com.paycore.archfixture.appports.badexport.sample.application

import com.paycore.archfixture.appports.badexport.sample.adapter.export.SheetWriter

class SheetWritingService(private val writer: SheetWriter) {
    fun run(): ByteArray = writer.write()
}
