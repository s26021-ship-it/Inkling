package com.project.inkling.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** 토큰을 눈으로 확인하는 개발용 목록. 앱 화면에서는 쓰지 않는다. */
@Composable
private fun ThemeCatalog(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(InklingTheme.spacing.space16),
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space24),
    ) {
        ColorCatalog()
        CardColorCatalog()
        SpacingCatalog()
        ShapeCatalog()
        ShadowCatalog()
        TypographyCatalog()
        IconCatalog()
    }
}

@Composable
private fun CatalogSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        Text(text = title, style = InklingTheme.typography.titleSection)
        content()
    }
}

@Composable
private fun ColorCatalog() {
    val groups = with(InklingTheme.colors) {
        listOf(
            "bg" to listOf(
                "page" to bg.page,
                "brand" to bg.brand,
                "camera" to bg.camera,
                "viewfinder" to bg.viewfinder,
                "wallpaper" to bg.wallpaper,
            ),
            "surface" to listOf(
                "card" to surface.card,
                "tint" to surface.tint,
                "book-page" to surface.bookPage,
                "highlight" to surface.highlight,
                "selected" to surface.selected,
                "cover-placeholder" to surface.coverPlaceholder,
                "on-dark" to surface.onDark,
            ),
            "text" to listOf(
                "primary" to text.primary,
                "secondary" to text.secondary,
                "accent" to text.accent,
                "brand" to text.brand,
                "disabled" to text.disabled,
                "inverse" to text.inverse,
                "inverse-secondary" to text.inverseSecondary,
            ),
            "border" to listOf(
                "default" to border.default,
                "strong" to border.strong,
                "control" to border.control,
                "cover-placeholder" to border.coverPlaceholder,
            ),
            "action" to listOf(
                "primary" to action.primary,
                "pressed" to action.pressed,
                "disabled" to action.disabled,
                "danger" to action.danger,
            ),
            "rating / decoration" to listOf(
                "on" to rating.on,
                "off" to rating.off,
                "underline" to decoration.underline,
            ),
        )
    }

    CatalogSection(title = "색") {
        groups.forEach { (group, swatches) ->
            Text(text = group, style = InklingTheme.typography.labelSmBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
                verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
            ) {
                swatches.forEach { (name, color) -> ColorSwatch(name, color) }
            }
        }
    }
}

@Composable
private fun ColorSwatch(name: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(InklingTheme.spacing.space24)
                .background(color, InklingTheme.shapes.xs)
                .border(1.dp, InklingTheme.colors.border.control, InklingTheme.shapes.xs),
        )
        Text(text = name, style = InklingTheme.typography.captionSm)
    }
}

@Composable
private fun CardColorCatalog() {
    val cards = with(InklingTheme.colors.card) {
        listOf(
            "navy" to navy,
            "blue" to blue,
            "blue-gray" to blueGray,
            "mist" to mist,
            "white" to white,
            "paper" to paper,
            "ivory" to ivory,
            "tan" to tan,
            "green" to green,
            "red" to red,
            "night" to night,
        )
    }

    CatalogSection(title = "공유 카드") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
        ) {
            cards.forEach { (name, card) ->
                Text(
                    text = "$name 문장",
                    color = card.content,
                    style = InklingTheme.typography.captionMd,
                    modifier = Modifier
                        .background(card.background, InklingTheme.shapes.sm)
                        .border(1.dp, InklingTheme.colors.border.default, InklingTheme.shapes.sm)
                        .padding(InklingTheme.spacing.space12),
                )
            }
        }
    }
}

@Composable
private fun SpacingCatalog() {
    val spacings = with(InklingTheme.spacing) {
        listOf(space4, space8, space12, space16, space20, space24, space32, space40, space48)
    }

    CatalogSection(title = "간격") {
        spacings.forEach { spacing ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = spacing, height = InklingTheme.spacing.space12)
                        .background(InklingTheme.colors.action.primary),
                )
                Text(text = "${spacing.value.toInt()}", style = InklingTheme.typography.captionSm)
            }
        }
    }
}

@Composable
private fun ShapeCatalog() {
    val shapes = with(InklingTheme.shapes) {
        listOf(
            "cover" to cover,
            "xs" to xs,
            "sm" to sm,
            "md" to md,
            "lg" to lg,
            "xl" to xl,
            "full" to full,
        )
    }

    CatalogSection(title = "모서리") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
        ) {
            shapes.forEach { (name, shape) ->
                Box(
                    modifier = Modifier
                        .size(InklingTheme.spacing.space48)
                        .background(InklingTheme.colors.surface.selected, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = name, style = InklingTheme.typography.captionSm)
                }
            }
        }
    }
}

@Composable
private fun ShadowCatalog() {
    val shadows = with(InklingTheme.shadows) {
        listOf("card" to card, "floating" to floating, "sheet" to sheet)
    }

    CatalogSection(title = "그림자") {
        shadows.forEach { (name, shadow) ->
            Box(
                modifier = Modifier
                    .padding(InklingTheme.spacing.space16)
                    .fillMaxWidth()
                    .dropShadow(InklingTheme.shapes.lg, shadow)
                    .background(InklingTheme.colors.surface.card, InklingTheme.shapes.lg)
                    .padding(InklingTheme.spacing.space16),
            ) {
                Text(text = name, style = InklingTheme.typography.bodySm)
            }
        }
    }
}

@Composable
private fun TypographyCatalog() {
    val samples = with(InklingTheme.typography) {
        listOf(
            "Inkling" to logoXl,
            "Inkling" to logoMd,
            "Inkling" to logoSm,
            "quote/hero 마음에 남은 문장" to quoteHero,
            "quote/detail 마음에 남은 문장" to quoteDetail,
            "quote/hero-long 마음에 남은 문장" to quoteHeroLong,
            "quote/list 마음에 남은 문장" to quoteList,
            "quote/card 마음에 남은 문장" to quoteCard,
            "quote/small 마음에 남은 문장" to quoteSmall,
            "quote/page 마음에 남은 문장" to quotePage,
            "title/screen 책장" to titleScreen,
            "title/section 최근 기록" to titleSection,
            "cover/title 책 제목" to coverTitle,
            "cover/title-sm 책 제목" to coverTitleSm,
            "body/md 본문 Body 123" to bodyMd,
            "body/sm 본문 Body 123" to bodySm,
            "label/lg 저장하기" to labelLg,
            "label/md 저장하기" to labelMd,
            "label/sm 저장하기" to labelSm,
            "label/sm-bold 저장하기" to labelSmBold,
            "caption/md 설명 문구" to captionMd,
            "caption/sm 설명 문구" to captionSm,
            "tab/default 홈" to tabDefault,
            "tab/selected 홈" to tabSelected,
            "1,234" to numberLg,
            "4.5" to numberRating,
            "128" to numberMd,
        )
    }

    CatalogSection(title = "글꼴") {
        samples.forEach { (sample, textStyle) ->
            Text(text = sample, style = textStyle)
        }
    }
}

@Composable
private fun IconCatalog() {
    val tintedIcons = listOf(
        "home" to InklingIcons.Home,
        "camera" to InklingIcons.Camera,
        "books" to InklingIcons.Books,
        "search" to InklingIcons.Search,
        "pen" to InklingIcons.Pen,
        "eraser" to InklingIcons.Eraser,
        "undo" to InklingIcons.Undo,
        "back" to InklingIcons.Back,
        "forward" to InklingIcons.Forward,
        "down" to InklingIcons.Down,
        "up" to InklingIcons.Up,
        "close" to InklingIcons.Close,
        "plus" to InklingIcons.Plus,
        "check" to InklingIcons.Check,
        "more" to InklingIcons.More,
        "refresh" to InklingIcons.Refresh,
        "share" to InklingIcons.Share,
        "user" to InklingIcons.User,
        "flash" to InklingIcons.Flash,
        "image" to InklingIcons.Image,
        "trash" to InklingIcons.Trash,
        "copy" to InklingIcons.Copy,
        "download" to InklingIcons.Download,
        "calendar" to InklingIcons.Calendar,
        "bell" to InklingIcons.Bell,
        "info" to InklingIcons.Info,
        "swap" to InklingIcons.Swap,
        "bookmark" to InklingIcons.Bookmark,
        "quote" to InklingIcons.Quote,
        "clock" to InklingIcons.Clock,
        "document" to InklingIcons.Document,
        "lock" to InklingIcons.Lock,
        "logout" to InklingIcons.Logout,
    )
    val fixedColorIcons = listOf(
        "star-filled" to InklingIcons.StarFilled,
        "star-empty" to InklingIcons.StarEmpty,
        "star-half" to InklingIcons.StarHalf,
        "logo" to InklingIcons.Logo,
    )

    CatalogSection(title = "아이콘") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
        ) {
            tintedIcons.forEach { (name, icon) ->
                IconSample(name, icon, InklingTheme.colors.text.primary)
            }
            fixedColorIcons.forEach { (name, icon) -> IconSample(name, icon, Color.Unspecified) }
        }
    }
}

@Composable
private fun IconSample(name: String, @DrawableRes icon: Int, tint: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            painter = painterResource(icon),
            // 바로 아래에 이름이 보이므로 아이콘은 장식으로 둔다.
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(InklingTheme.spacing.space24),
        )
        Text(text = name, style = InklingTheme.typography.captionSm)
    }
}

@Preview(name = "토큰 카탈로그", widthDp = 412, heightDp = 2800)
@Preview(name = "토큰 카탈로그 글꼴 2.0", widthDp = 412, heightDp = 4400, fontScale = 2f)
@Composable
private fun ThemeCatalogPreview() {
    InklingTheme {
        Surface {
            ThemeCatalog()
        }
    }
}
