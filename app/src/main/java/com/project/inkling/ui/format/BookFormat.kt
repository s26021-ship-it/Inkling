package com.project.inkling.ui.format

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.inklingCoverColorOf

/** 독서 상태의 이름 */
@get:StringRes
val ReadingStatus.labelRes: Int
    get() = when (this) {
        ReadingStatus.WANT -> R.string.reading_status_want
        ReadingStatus.READING -> R.string.reading_status_reading
        ReadingStatus.FINISHED -> R.string.reading_status_finished
        ReadingStatus.STOPPED -> R.string.reading_status_stopped
    }

/** 저장한 표지 색을 표지에 쓰는 색으로 바꾼다. 색이 없으면 회색 표지를 뜻하는 null이다. */
fun CoverColor?.toInklingCoverColor(): InklingCoverColor? =
    this?.let { inklingCoverColorOf(Color(OPAQUE_ALPHA or it.rgb)) }

/** 고른 색을 저장할 표지 색으로 바꾼다. 투명도는 버린다. */
fun Color.toCoverColor(): CoverColor = CoverColor(toArgb() and RGB_MASK)

/** 책의 별점을 별 컴포넌트의 0~10으로 바꾼다. */
fun bookRatingToStars(rating: Int?): Int = rating ?: 0

/** 별 컴포넌트의 0~10을 책의 별점으로 바꾼다. 0은 별점 없음이다. */
fun starsToBookRating(stars: Int): Int? = stars.takeIf { it > 0 }

/** "민음사, 2000". 아는 것만 쓰고, 둘 다 없으면 null이다. */
@Composable
fun publicationText(publisher: String?, publishYear: Int?): String? = when {
    publisher.isNullOrBlank() -> publishYear?.toString()
    publishYear == null -> publisher
    else -> stringResource(R.string.book_publication, publisher, publishYear.toString())
}

private const val OPAQUE_ALPHA = 0xFF shl 24
private const val RGB_MASK = 0xFFFFFF
