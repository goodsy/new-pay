# 도메인 안내 문서 — 관리 원칙

이 폴더는 도메인마다 **어디에 무엇이 있는지** 알려 주는 안내 문서를 둔다. 업무 규칙을 새로 정하거나 다시 쓰지 않는다.

- 근거: D-GOV-033(Q-GUIDE-8 답, 2026-11-30 — A안 기본 + C안 보완) ⑤⑧⑨. 분석: [GUIDE-DOC-STRUCTURE-ANALYSIS](../governance/GUIDE-DOC-STRUCTURE-ANALYSIS.md).
- 도메인 표준 용어: [DOMAIN-GLOSSARY](../standards/DOMAIN-GLOSSARY.md)(D-GOV-034).
- 이 폴더는 하네스 검사를 받지 않는다(rule-trace는 `docs/rules/`만 읽는다). 링크가 깨지지 않았는지는 문서를 고칠 때 사람이 직접 확인한다(등록된 검사 명령은 없다).

## 1. 원칙

| # | 원칙 | 뜻 |
|---|---|---|
| 1 | **정본은 업무 규칙 대장** | 현재 유효한 업무 규칙은 `docs/rules/<DOMAIN>.md`(BR-<DOMAIN>-nnn)에만 있다. 다른 문서와 다르면 대장이 우선한다 |
| 2 | **원문은 baseline** | 사용자가 준 정책서·지침서 원문은 `docs/baseline/`에 고치지 않고 둔다. 등록과 대체 표는 [BASELINE-INDEX](../BASELINE-INDEX.md) |
| 3 | **안내는 연결만** | 도메인 안내 README는 정의·주요 흐름·링크만 쓴다. 규칙 문장을 다시 쓰지 않고 BR ID와 대장 절로 연결한다. 같은 규칙을 두 문서에서 관리하지 않는다 |
| 4 | **미구현은 따로** | 아직 만들지 않은 기능은 '미구현·후속' 절에 둔다. 확정 규칙처럼 쓰지 않는다. 기능 작업이 시작되면 그 명세와 대장 행이 생긴다 |
| 5 | **검사는 rule-trace** | 대장 형식·근거·시험 연결 검사는 `harness/scripts/rule-trace.py`가 계속 맡는다. 안내 문서를 위한 새 검사 체계를 만들지 않는다 |
| 6 | **결정은 DECISIONS** | 사용자 답은 `docs/DECISIONS.md`(D-)와 `harness/questions.json`(Q-)에 있다. 안내 문서는 결정 ID만 인용한다 |

문서 층:

| 층 | 위치 | 역할 |
|---|---|---|
| 원문 | `docs/baseline/` | 사용자 제공 원문 보존 |
| 결정 | `docs/DECISIONS.md`, `harness/questions.json` | 사용자 답 |
| 정본 | `docs/rules/<DOMAIN>.md` | 현재 유효 업무 규칙(BR ID) |
| 기능 명세 | `docs/repository/*.md` | 작업별 설계·API·DB·시험 계획 |
| 진단·제안 | `docs/governance/` | 정합성 진단, 결정 전 분석안 |
| 해설 | 예: `docs/merchant-onboarding/` | 흐름을 풀어 쓴 설명(명세·코드가 우선) |
| **안내** | `docs/domains/<domain>/README.md` | 위 문서들로 가는 지도 |

## 2. 도메인 안내 목록

| 도메인 | 안내 문서 | 정본 대장 | 상태 |
|---|---|---|---|
| 사업자(Business) | [business/README.md](business/README.md) | [BIZ.md](../rules/BIZ.md) | 작성 |
| 계약(사업자 계약·가맹점 계약·CSA) | (예정) `contract/README.md` | [BIZ.md](../rules/BIZ.md) §5·§12·§13 | 예정 |
| 가맹점(Merchant·MID·Site) | (예정) `merchant/README.md` | [BIZ.md](../rules/BIZ.md) §3·§4·§6·§7 | 예정 |
| 대리점(Agency, AID) | (예정) `agency/README.md` | 대장 없음 | 예정 — 기능·대장 미작성. 용어는 D-GOV-034(지침 원문 VID → AID로 재정의), AID 식별자 형식은 미정 |
| 결제(승인·취소) | (예정) `payment/README.md` | [PAY.md](../rules/PAY.md), [CAN.md](../rules/CAN.md) | 예정 |
| 정산(매입·정산·지급) | (예정) `settlement/README.md` | [FIN.md](../rules/FIN.md) | 예정 |

폴더 이름은 영문 소문자 한 단어로 한다. 예정 문서는 그 도메인을 정리하는 작업에서 만든다.

## 3. 템플릿

새 도메인 안내 README는 아래 절을 쓴다. 각 절은 링크와 짧은 설명만 둔다.

```markdown
# <도메인 이름>(<영문>) — 도메인 안내

- 정본: [docs/rules/<DOMAIN>.md](../../rules/<DOMAIN>.md). 이 문서는 규칙을 다시 쓰지 않는다.
- 관리 원칙: [docs/domains/README.md](../README.md).

## 1. 도메인 정의
- 무엇을 관리하는가, 다른 도메인과의 관계(용어 정의는 대장 §0 링크).

## 2. 주요 업무 흐름
| 흐름 | 요약(한 줄) | 대장 절·BR ID | 명세 |

## 3. 관련 정책(대장)
| 대장 절 | 다루는 것 |

## 4. 기능 명세
| 명세 | 다루는 것 |

## 5. 화면
- 화면 항목 문서 링크.

## 6. 기준 원문(baseline)
| 문서 | 상태 |

## 7. 해설·진단
- 해설·governance 링크.

## 8. 미구현·후속
| 항목 | 상태 | 근거·대기 |
- 여기 항목은 규칙이 아니다. 작업이 시작되면 명세·대장 행이 생긴다.
```
