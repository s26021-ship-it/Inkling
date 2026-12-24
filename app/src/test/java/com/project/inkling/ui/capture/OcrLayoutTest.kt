package com.project.inkling.ui.capture

import com.project.inkling.ui.capture.LineJoiner.PARAGRAPH
import com.project.inkling.ui.capture.LineJoiner.SPACE
import com.project.inkling.ui.capture.LineJoiner.WITHIN_WORD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrLayoutTest {
    /** 왼쪽 100, 오른쪽 900, 줄 높이 40, 줄 간격 60인 본문의 [row]번째 줄. */
    private fun line(
        text: String,
        row: Int,
        left: Float = 100f,
        right: Float = 900f,
        top: Float = 100f + row * 60f,
    ) = OcrLine(text, left, top, right, top + 40f)

    private fun body(vararg texts: String) = texts.mapIndexed { index, text -> line(text, index) }

    private fun joiners(page: BookPage?) = page!!.lines.map { it.joiner }.dropLast(1)

    private fun texts(page: BookPage?) = page!!.lines.map { it.text }

    @Test
    fun samplePage_splitWordsAreJoined() {
        val page = arrangePage(
            body(
                "오래 돌보고 싶다고 생각했다. 그것이 무엇",
                "인지는 아직 알 수 없었지만, 분명 오래전",
                "부터 그를 감싸고 있던 것이었다.",
            ),
        )

        assertEquals(listOf(WITHIN_WORD, WITHIN_WORD), joiners(page))
        assertEquals(
            "오래 돌보고 싶다고 생각했다. 그것이 무엇인지는 아직 알 수 없었지만, " +
                "분명 오래전부터 그를 감싸고 있던 것이었다.",
            page!!.text,
        )
    }

    @Test
    fun wordsThatOnlyStartLikeParticles_stayApart() {
        val page = arrangePage(
            body(
                "그는 창밖을 바라보았다 바람이",
                "불 때마다 나뭇잎은 장미에게",
                "들인 시간을 떠올리게 했고 그",
                "이름을 부르면 언제나 그",
                "나도 모르게 웃음이 나는 걸 어찌할",
                "수 없었고 그날 이후로는 무엇",
                "이 더 소중한지 알게 되었다",
            ),
        )

        assertEquals(listOf(SPACE, SPACE, SPACE, SPACE, SPACE, SPACE), joiners(page))
    }

    @Test
    fun particleCombinations_areJoined() {
        listOf("은", "에서는", "으로부터", "에게도", "였다.", "이었지만,", "까지도").forEach { next ->
            val page = arrangePage(body("그가 머물던 그곳", "$next 조용했다"))

            assertEquals(next, listOf(WITHIN_WORD), joiners(page))
        }
    }

    @Test
    fun sentenceEnd_isAlwaysSpaced() {
        listOf("그렇게 끝났다.", "그가 말했다. “가자.”", "(정말일까?)").forEach { previous ->
            val page = arrangePage(body(previous, "은 다음 날의 일이다"))

            assertEquals(previous, listOf(SPACE), joiners(page))
        }
    }

    @Test
    fun otherParticlePairs_thatLookLikeWords_stayApart() {
        listOf("의도", "도는", "도가", "도를", "와도", "와요", "요가").forEach { next ->
            val page = arrangePage(body("그것은 작가의", "$next 달랐다"))

            assertEquals(next, listOf(SPACE), joiners(page))
        }
    }

    @Test
    fun conjunctiveParticlePairs_areJoined() {
        listOf("와의", "과의", "와는", "과는").forEach { next ->
            val page = arrangePage(body("우리는 이웃 마을", "$next 달랐다"))

            assertEquals(next, listOf(WITHIN_WORD), joiners(page))
        }
    }

    @Test
    fun adverbialParticlePairs_areJoined() {
        listOf("에는", "에게만", "로는", "부터는", "까지의", "인지는").forEach { next ->
            val page = arrangePage(body("그가 머물던 그곳", "$next 조용했다"))

            assertEquals(next, listOf(WITHIN_WORD), joiners(page))
        }
    }

    @Test
    fun splitFinalEndingWithPunctuation_isJoined_butBareWordIsNot() {
        listOf("그렇게 생각했" to "다.", "여기에 있습" to "니다.", "정말 좋았" to "다!”").forEach {
            (previous, next) ->
            val page = arrangePage(body(previous, "$next 그리고"))

            assertEquals(next, listOf(WITHIN_WORD), joiners(page))
        }
        assertEquals(listOf(SPACE), joiners(arrangePage(body("남은 것은 모두", "다 버렸다"))))
    }

    @Test
    fun closingMarkWithoutTerminator_doesNotEndSentence() {
        listOf("그가 읽던 『데미안』", "그가 말한 “자유”", "그 사람(작가)").forEach { previous ->
            val page = arrangePage(body(previous, "을 떠올렸다"))

            assertEquals(previous, listOf(WITHIN_WORD), joiners(page))
        }
    }

    @Test
    fun slowlyDriftingLeftEdge_doesNotStartParagraphs() {
        val page = arrangePage(
            (0..6).map { line("줄 $it", it, left = 100f + it * 15f, right = 900f + it * 15f) },
        )

        assertEquals(List(6) { SPACE }, joiners(page))
    }

    @Test
    fun latinHyphen_isRemoved() {
        val page = arrangePage(body("the little prin-", "ce said"))

        assertEquals("the little prince said", page!!.text)
    }

    @Test
    fun indentedLine_startsParagraph() {
        val page = arrangePage(
            listOf(
                line("첫 문단의 마지막 줄은 이렇게", 0),
                line("둘째 문단은 들여 쓴다", 1, left = 140f),
                line("그리고 이어진다", 2),
            ),
        )

        assertEquals(listOf(PARAGRAPH, SPACE), joiners(page))
    }

    @Test
    fun wideVerticalGap_startsParagraph() {
        val page = arrangePage(
            listOf(
                line("첫 줄", 0),
                line("둘째 줄", 1),
                line("셋째 줄", 2),
                line("띄어 쓴 다음 문단", 4),
            ),
        )

        assertEquals(listOf(SPACE, SPACE, PARAGRAPH), joiners(page))
    }

    @Test
    fun shortLineWithTerminator_endsParagraph_butShortLineWithoutItDoesNot() {
        val page = arrangePage(
            listOf(
                line("긴 첫 줄이 이어지고", 0),
                line("짧게 끝났다.", 1, right = 400f),
                line("다음 긴 줄이 이어지고", 2),
                line("짧지만 끝나지 않은", 3, right = 400f),
                line("마지막 긴 줄", 4),
            ),
        )

        assertEquals(listOf(SPACE, PARAGRAPH, SPACE, SPACE), joiners(page))
    }

    @Test
    fun fragmentsAtSameHeight_areMergedLeftToRight() {
        val page = arrangePage(
            listOf(
                line("뒤 조각", 0, left = 520f, top = 104f),
                line("앞 조각", 0, right = 500f),
                line("다음 줄", 1),
            ),
        )

        assertEquals(listOf("앞 조각 뒤 조각", "다음 줄"), texts(page))
    }

    @Test
    fun unorderedBlocks_areSortedTopToBottom() {
        val page = arrangePage(listOf(line("셋", 2), line("하나", 0), line("둘", 1)))

        assertEquals(listOf("하나", "둘", "셋"), texts(page))
    }

    @Test
    fun twoPageSpread_readsLeftPageFirst() {
        val left = (0..2).map { line("왼쪽 $it", it, left = 100f, right = 500f) }
        val right = (0..2).map { line("오른쪽 $it", it, left = 620f, right = 1020f) }

        val page = arrangePage((left + right).sortedBy { it.top })

        assertEquals(
            listOf("왼쪽 0", "왼쪽 1", "왼쪽 2", "오른쪽 0", "오른쪽 1", "오른쪽 2"),
            texts(page),
        )
    }

    @Test
    fun pageNumberAtBottomOrTop_movesToPageNumber() {
        val bottom = arrangePage(body("본문 첫 줄", "본문 둘째 줄") + line("92", 4, right = 140f))
        assertEquals(92, bottom!!.pageNumber)
        assertEquals("본문 첫 줄 본문 둘째 줄", bottom.text)

        val top = arrangePage(listOf(line("- 17 -", 0), line("본문", 2)))
        assertEquals(17, top!!.pageNumber)
        assertEquals("본문", top.text)
    }

    @Test
    fun numberInTheMiddle_staysInBody() {
        val page = arrangePage(body("첫 줄", "1984", "끝 줄"))

        assertNull(page!!.pageNumber)
        assertEquals("첫 줄 1984 끝 줄", page.text)
    }

    @Test
    fun emptyOrUnreadableInput_isNull() {
        assertNull(arrangePage(emptyList()))
        assertNull(arrangePage(listOf(line("   ", 0), line("·—", 1))))
        assertNull(arrangePage(listOf(line("42", 0))))
    }

    @Test
    fun tiltedQuads_areStraightenedBeforeOrdering() {
        // 8도 기운 두 줄. 축에 맞춘 사각형으로는 위아래가 겹친다.
        fun quad(text: String, originY: Float): OcrQuad {
            val radians = Math.toRadians(8.0)
            fun point(x: Float, y: Float) = OcrPoint(
                (x * kotlin.math.cos(radians) - y * kotlin.math.sin(radians)).toFloat(),
                (x * kotlin.math.sin(radians) + y * kotlin.math.cos(radians)).toFloat(),
            )
            return OcrQuad(
                text = text,
                corners = listOf(
                    point(0f, originY),
                    point(800f, originY),
                    point(800f, originY + 40f),
                    point(0f, originY + 40f),
                ),
                angleDegrees = 8f,
            )
        }

        val page = arrangePage(straightened(listOf(quad("아랫줄", 160f), quad("윗줄", 100f))))

        assertEquals(listOf("윗줄", "아랫줄"), texts(page))
    }
}
