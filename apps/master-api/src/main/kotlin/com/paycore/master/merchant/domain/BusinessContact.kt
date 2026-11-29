package com.paycore.master.merchant.domain

/**
 * 사업자 담당자(사업자 측에서 PayCore와 연락하는 사람 — 옛 용어 '등록 담당자', ADMIN-BIZ-UI-FB-001 B4 D-GOV-028 ②로 변경. 내부 '등록 담당자'(등록한 운영자 = `business.created_by`)·
 * '영업 담당자'([SalesManagerRef])·계약 담당자와 다르다). 사업자마다 1명(DRAFT 0~1, REGISTERED 정확히 1 — BR-BIZ-403·414), 1명이면 [primary] = true(배열 키는 호환을 위해 유지).
 */
data class BusinessContact(val name: PersonName, val email: EmailAddress, val phoneNumber: PhoneNumber, val primary: Boolean)