# PayCore 대리점 도메인 표준 용어 변경 지침 (원문)

- 문서 ID: **STD-NAMING-001**
- 출처: **2026-11-30 사용자 제공 원문**. 아래 '원문' 절은 받은 글을 한 글자도 바꾸지 않고 그대로 옮겼다(목록 기호 보존을 위해 코드 블록으로 감쌈). 원문은 고치지 않는다.
- 결정: **D-GOV-034**([DECISIONS](../DECISIONS.md)) — 사용자 확정 정책(상태 CONFIRMED). 대리점 = Agency, 업무 식별자 AID, 도메인 식별자 AgencyId.
- 반영 문서:
  - 공통 용어 정의서: [docs/standards/DOMAIN-GLOSSARY.md](../standards/DOMAIN-GLOSSARY.md)
  - AS-IS 조사·AID 전환 계획: [docs/governance/AGENCY-AID-NAMING-ANALYSIS.md](../governance/AGENCY-AID-NAMING-ANALYSIS.md)
  - 사업자 관리 지침서(PC-BIZ-GUIDE-001) 원문의 VID 재정의는 [BIZ.md](../rules/BIZ.md) 지침 대응표와 [사업자 도메인 안내](../domains/business/README.md)에서 한다(지침서 원문은 고치지 않음).
- 이 정책의 이번 단계 범위는 문서·조사·전환 계획뿐이다(원문 §8). 소스·DB Migration·API 변경은 영향도 검토와 사용자 승인 뒤에 한다.

## 원문

```text
PayCore 대리점 도메인 표준 용어 변경 지침

1. 확정 정책

PayCore에서는 대리점을 표현하는 표준 식별자로 VID를 사용하지 않고 AID(Agency ID)를 사용한다.

본 정책은 확정된 업무 용어 정책으로 관리한다.

* 정책 ID: STD-NAMING-001
* 한글명: 대리점
* 영문명: Agency
* 업무 식별자: AID
* 도메인 식별자: AgencyId
* 상태: CONFIRMED

2. 적용 범위

다음 영역에서 대리점 관련 용어를 일관되게 적용한다.

* 도메인 모델
* Entity 및 Value Object
* Application Service
* Repository
* DB 테이블 및 컬럼
* API URL 및 Request/Response
* 프론트엔드 타입 및 변수
* 내부관리자 메뉴 및 화면
* 검색 조건
* 수수료 및 정산 정책
* 테스트 코드
* 샘플 데이터
* 업무 정의서
* ERD 및 아키텍처 문서

3. 명명 규칙

* Vendor → Agency
* VendorId → AgencyId
* vendorId → agencyId
* VID → AID
* VendorRepository → AgencyRepository
* VendorService → AgencyService
* VendorFeePolicy → AgencyFeePolicy
* VendorSettlement → AgencySettlement
* /vendors → /agencies

단, 실제 대리점을 의미하는 경우에만 변경한다.

외부 공급업체, VAN사, 솔루션 공급업체 등을 의미하는 Vendor는 대리점과 다른 개념이므로 일괄 변경하지 않는다.

4. 기존 구현 분석

현재 프로젝트 전체에서 VID 및 Vendor 관련 사용처를 조사한다.

각 사용처를 다음과 같이 분류한다.

* 대리점 도메인
* 외부 공급업체
* 외부 연동 인터페이스
* DB 및 Migration
* 수수료 정책
* 정산 정책
* 프론트엔드
* 테스트
* 문서

단순 문자열 일괄 치환을 금지한다.

기존 DB 및 API가 이미 사용 중인 경우 호환성과 데이터 마이그레이션 영향도를 검토한다.

외부 시스템에서 VID를 사용하는 경우 외부 연동 Adapter에서 AID로 매핑하고 내부 도메인으로 VID 용어가 전파되지 않도록 한다.

5. 업무 관계

사업자, 가맹점, 그룹, 대리점의 책임을 구분한다.

* Business: 사업자 관리
* Merchant: 가맹점 관리(MID)
* MerchantGroup: 그룹 관리(GID)
* Agency: 대리점 관리(AID)

대리점은 사업자 정보의 단순 속성으로 취급하지 않고 독립적인 업무 도메인으로 관리한다.

영업 유입 대리점과 실제 수수료 지급 대상 대리점의 관계를 구분한다.

복수 대리점 연결, 상하위 대리점 관계, 수수료 지급 대상 및 적용기간은 별도 업무 정책으로 정의한다.

AID 명칭 변경만으로 기존 수수료 및 정산 정책을 임의 변경하지 않는다.

6. 기존 사업자 관리 지침 반영

앞서 전달한 PayCore IMS 사업자 관리 지침서의 모든 대리점 관련 VID 표현을 AID 기준으로 재정의한다.

사업자 목록, 신규 등록, 상세 조회, 가맹점 연결, 수수료 및 정산 정책의 용어를 일치시킨다.

정산 정책 우선순위가 기존에 MID → GID → VID → 사업자로 정의되어 있다면 명칭을 MID → GID → AID → 사업자로 변경한다.

단, 해당 우선순위가 PayCore에서도 적용되는지는 기존 업무 정책 분석을 통해 확인한다.

7. 공통 용어 문서 관리

프로젝트 공통 용어 정의서에 해당 정책을 반영한다.

권장 경로: docs/standards/DOMAIN-GLOSSARY.md

용어별 한글명, 영문명, 약어, 정의, 사용 범위, 금지 용어를 관리한다.

향후 신규 기능에서도 대리점의 표준 용어는 Agency 및 AID를 사용한다.

8. 최초 작업 범위

이번 단계에서는 기존 사업자 관리 AS-IS 분석과 함께 VID 및 Vendor 사용 현황을 조사하고 AID 전환 계획을 작성한다.

실제 소스 변경, DB Migration, API 변경은 영향도 검토 및 승인 이후 진행한다.

기존 미커밋 작업을 보존한다.
```
