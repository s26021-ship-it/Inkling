package com.project.inkling.data.search

import org.junit.Assert.assertEquals
import org.junit.Test

class AuthorNameTest {
    @Test
    fun onlyWritersRemain() {
        mapOf(
            "저자 : 헤르만 헤세" to "헤르만 헤세",
            "저자 : 헤르만 헤세;역자 : 유영미;" to "헤르만 헤세",
            "저자 : 헤르만 헤세 ;저자 : 이순학;" to "헤르만 헤세, 이순학",
            "지은이: 헤르만 헤세 ;옮긴이: 이미영 ;해설: 김욱동" to "헤르만 헤세",
            "저자: Mamiya Oki;역자: 최윤정" to "Mamiya Oki",
            "헤르만 헤세 지음;강명희 옮김;박요한 그림" to "헤르만 헤세",
            "헤르만 헤세 지음 ;강두식 옮김" to "헤르만 헤세",
            "헤르만 헤세 ; 송영택 [공]지음" to "헤르만 헤세, 송영택",
            "정여울 지음" to "정여울",
            "헤르만 헤세 지음;강명희 ; 박요한 [공]옮김" to "헤르만 헤세",
            "저자 : 헤르만 헤세;낭독자 : AI Dohyeon;" to "헤르만 헤세",
        ).forEach { (raw, expected) -> assertEquals(raw, expected, writerNamesOf(raw)) }
    }

    @Test
    fun unclearWriter_keepsTheReceivedText() {
        listOf(
            "헤르만 헤세",
            "홍경호,헤르만헤세",
            "역자 : 유영미",
            "강명희 옮김",
            "저자 : ;역자 : 유영미",
            "헤르만 헤세 ; 송영택 지음",
            // 이름의 끝 글자는 역할이 아니다.
            "김한글",
            // 한 조각에 역할이 여럿이면 누구의 역할인지 나누지 않는다.
            "지은이: 헤르만 헤세, 옮긴이: 전영애",
            "전영애 옮김, 헤르만 헤세 지음",
            "헤르만 헤세 지음, 전영애 옮김",
            "저자 : 헤르만 헤세;전영애 옮김, 이순학 지음",
            "",
        ).forEach { raw -> assertEquals(raw, writerNamesOf(raw)) }
    }
}
