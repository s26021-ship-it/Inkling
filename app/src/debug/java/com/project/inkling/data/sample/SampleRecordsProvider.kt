package com.project.inkling.data.sample

import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.DailyPick
import com.project.inkling.domain.Quote
import com.project.inkling.domain.ReadingStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// 화면을 Figma와 나란히 비교하려고 넣는 견본이다. 책을 담은 날은 책장 화면의 순서가 나오게 정했다.
class SampleRecordsProvider(
    private val currentTime: CurrentTime,
) : InitialRecordsProvider {
    override fun createInitialRecords(): InitialRecords {
        return InitialRecords(
            books = createBooks(),
            quotes = createDemianQuotes() + createLittlePrinceQuotes() + createPlaceholderQuotes(),
            dailyPicks = listOf(DailyPick(currentTime.today(), DAILY_QUOTE_ID)),
        )
    }

    private fun createBooks(): List<Book> = listOf(
        createBook(
            id = LITTLE_PRINCE_ID,
            title = "어린 왕자",
            author = "앙투안 드 생텍쥐페리",
            addedOn = LocalDate.of(2026, 12, 15),
            rating = 10,
        ),
        createBook(
            id = DEMIAN_ID,
            title = "데미안",
            author = "헤르만 헤세",
            addedOn = LocalDate.of(2026, 11, 2),
            rating = 9,
        ).copy(
            publisher = "민음사",
            publishYear = 2000,
            pageCount = 240,
            description = "한 소년이 두 세계 사이에서 흔들리며 자기 자신에게 이르는 길을 찾아가는 이야기예요.",
            startDate = LocalDate.of(2026, 11, 2),
            endDate = LocalDate.of(2026, 11, 20),
            review = "자기 자신에게로 가는 길이 얼마나 외롭고 또 용기가 필요한 일인지 생각하게 됐다. " +
                "싱클레어가 데미안을 만나며 조금씩 껍질을 깨는 과정이 내 이야기처럼 느껴졌다.",
            reviewedAt = noonOf(LocalDate.of(2026, 11, 20)),
            updatedAt = noonOf(LocalDate.of(2026, 11, 20)),
        ),
        createBook(
            id = NINETEEN_EIGHTY_FOUR_ID,
            title = "1984",
            author = "조지 오웰",
            addedOn = LocalDate.of(2026, 10, 20),
            rating = 8,
        ),
        createBook(
            id = OLD_MAN_AND_SEA_ID,
            title = "노인과 바다",
            author = "어니스트 헤밍웨이",
            addedOn = LocalDate.of(2026, 10, 10),
            rating = 8,
        ),
        createBook(
            id = METAMORPHOSIS_ID,
            title = "변신",
            author = "프란츠 카프카",
            addedOn = LocalDate.of(2026, 10, 1),
            rating = 7,
        ),
        createBook(
            id = ANIMAL_FARM_ID,
            title = "동물농장",
            author = "조지 오웰",
            addedOn = LocalDate.of(2026, 9, 20),
        ).copy(status = ReadingStatus.READING),
        createBook(
            id = MOONLIGHT_LIBRARY_ID,
            title = "달빛 서재",
            author = "홍길동",
            addedOn = LocalDate.of(2026, 9, 10),
        ).copy(
            source = BookSource.MANUAL,
            coverColor = CoverColor.DEFAULT_MANUAL,
            status = ReadingStatus.WANT,
        ),
    )

    private fun createDemianQuotes(): List<Quote> = listOf(
        createQuote(
            id = "sample-quote-demian-1",
            bookId = DEMIAN_ID,
            text = "나는 내 속에서 저절로 솟아나는 것,\n바로 그것을 살아보려 했다.",
            page = 9,
            savedOn = LocalDate.of(2026, 11, 4),
        ),
        createQuote(
            id = DAILY_QUOTE_ID,
            bookId = DEMIAN_ID,
            text = "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.",
            page = 98,
            savedOn = LocalDate.of(2026, 11, 12),
        ).copy(
            thought = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말. 지금 나한테 필요한 문장.",
            thoughtAt = noonOf(LocalDate.of(2026, 11, 12)),
        ),
        createQuote(
            id = "sample-quote-demian-3",
            bookId = DEMIAN_ID,
            text = "태어나려는 자는 하나의 세계를\n깨뜨려야 한다.",
            page = 98,
            savedOn = LocalDate.of(2026, 11, 13),
        ),
    )

    private fun createLittlePrinceQuotes(): List<Quote> = listOf(
        createQuote(
            id = "sample-quote-little-prince-1",
            bookId = LITTLE_PRINCE_ID,
            text = "가장 중요한 것은 눈에 보이지 않아.",
            page = 92,
            savedOn = LocalDate.of(2026, 12, 18),
        ),
        createQuote(
            id = "sample-quote-little-prince-2",
            bookId = LITTLE_PRINCE_ID,
            text = "그는 오래도록 창밖을 바라보았다.",
            page = 92,
            savedOn = LocalDate.of(2026, 12, 17),
        ),
        createQuote(
            id = "sample-quote-little-prince-3",
            bookId = LITTLE_PRINCE_ID,
            text = "네 장미를 그토록 소중하게 만든 건\n네가 장미에게 들인 시간이야.",
            page = 92,
            savedOn = LocalDate.of(2026, 12, 16),
        ),
    )

    // 실제 책의 문장을 옮기지 않고 견본임이 드러나는 글을 쓴다.
    private fun createPlaceholderQuotes(): List<Quote> {
        val placeholderBookIds = List(5) { NINETEEN_EIGHTY_FOUR_ID } +
            List(4) { OLD_MAN_AND_SEA_ID } +
            List(2) { METAMORPHOSIS_ID } +
            ANIMAL_FARM_ID
        return placeholderBookIds.mapIndexed { index, bookId ->
            val number = index + 1
            createQuote(
                id = "sample-quote-placeholder-$number",
                bookId = bookId,
                text = "견본 문장 $number",
                savedOn = LAST_PLACEHOLDER_DATE.minusDays(index.toLong()),
            )
        }
    }

    private fun createBook(
        id: String,
        title: String,
        author: String,
        addedOn: LocalDate,
        rating: Int? = null,
    ): Book {
        val addedAt = noonOf(addedOn)
        return Book(
            id = id,
            title = title,
            author = author,
            source = BookSource.LIBRARY,
            status = ReadingStatus.FINISHED,
            rating = rating,
            createdAt = addedAt,
            updatedAt = addedAt,
        )
    }

    private fun createQuote(
        id: String,
        bookId: String,
        text: String,
        savedOn: LocalDate,
        page: Int? = null,
    ): Quote {
        val savedAt = noonOf(savedOn)
        return Quote(
            id = id,
            bookId = bookId,
            text = text,
            page = page,
            createdAt = savedAt,
            updatedAt = savedAt,
        )
    }

    private fun noonOf(date: LocalDate): Instant {
        return date.atTime(LocalTime.NOON).atZone(currentTime.zone()).toInstant()
    }

    private companion object {
        const val LITTLE_PRINCE_ID = "sample-book-little-prince"
        const val DEMIAN_ID = "sample-book-demian"
        const val NINETEEN_EIGHTY_FOUR_ID = "sample-book-1984"
        const val OLD_MAN_AND_SEA_ID = "sample-book-old-man-and-sea"
        const val METAMORPHOSIS_ID = "sample-book-metamorphosis"
        const val ANIMAL_FARM_ID = "sample-book-animal-farm"
        const val MOONLIGHT_LIBRARY_ID = "sample-book-moonlight-library"
        const val DAILY_QUOTE_ID = "sample-quote-demian-2"

        val LAST_PLACEHOLDER_DATE: LocalDate = LocalDate.of(2026, 11, 1)
    }
}
