package com.project.inkling.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.cover.CoverImageLoader
import com.project.inkling.data.cover.coverDirectory
import com.project.inkling.data.cover.isKakaoThumbnailUrl
import com.project.inkling.data.cover.sourcesIn
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class BookCoverSize(
    internal val width: Dp,
    internal val height: Dp,
) {
    Large(width = 106.dp, height = 159.dp),
    Medium(width = 56.dp, height = 84.dp),
    Small(width = 48.dp, height = 72.dp),
    XSmall(width = 28.dp, height = 42.dp),
}

/**
 * 책 표지. [color]가 있으면 사용자가 고른 색 표지, 없으면 [image]다. 둘 다 없거나 이미지를 읽지 못하면 회색 표지다.
 *
 * 옆에 제목이 있으므로 화면 읽기에서는 뺀다. [modifier]로 크기를 정하면 [size]의 크기 대신 쓴다.
 *
 * @param shape 넘기지 않으면 색 표지와 회색 표지가 각자의 기본 모서리를 쓴다.
 * @param isOnDarkSurface 어두운 바탕에 놓는다. 테두리가 없는 색 표지는 바탕에 묻혀 테두리를 두른다.
 */
@Composable
fun BookCover(
    title: String,
    author: String,
    color: InklingCoverColor?,
    size: BookCoverSize,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    image: BookCoverImage? = null,
    isOnDarkSurface: Boolean = false,
) {
    val coverShape = shape ?: defaultCoverShape(color, size)
    val sizedModifier = modifier.size(width = size.width, height = size.height)
    if (color == null && image != null) {
        ImageCover(
            image = image,
            size = size,
            shape = coverShape,
            modifier = sizedModifier,
        )
    } else if (color == null) {
        ImagePlaceholder(
            size = size,
            shape = coverShape,
            modifier = sizedModifier,
        )
    } else {
        ColorCover(
            title = title,
            author = author,
            color = color,
            size = size,
            shape = coverShape,
            modifier = sizedModifier,
            isOnDarkSurface = isOnDarkSurface,
        )
    }
}

/** 직접 등록 화면의 큰 표지 미리보기. 큰 표지를 글자와 선까지 1.25배로 키운다. [color]가 없으면 [image]나 회색 표지다. */
@Composable
fun BookCoverPreview(
    title: String,
    author: String,
    color: InklingCoverColor?,
    modifier: Modifier = Modifier,
    image: BookCoverImage? = null,
) {
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .size(
                width = BookCoverSize.Large.width * PREVIEW_SCALE,
                height = BookCoverSize.Large.height * PREVIEW_SCALE,
            )
            .dropShadow(PreviewCoverShape, InklingTheme.shadows.floating),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * PREVIEW_SCALE, density.fontScale),
        ) {
            BookCover(
                title = title,
                author = author,
                color = color,
                size = BookCoverSize.Large,
                shape = ScaledPreviewCoverShape,
                image = image,
            )
        }
    }
}

@Composable
internal fun defaultCoverShape(color: InklingCoverColor?, size: BookCoverSize): Shape =
    if (color == null && size != BookCoverSize.XSmall) {
        InklingTheme.shapes.xs
    } else {
        InklingTheme.shapes.cover
    }

/** 이미지 표지. 저장한 파일을 읽지 못하면 표지 주소에서 받고, 둘 다 안 되면 아이콘이 있는 회색 표지다. */
@Composable
internal fun ImageCover(
    image: BookCoverImage,
    size: BookCoverSize,
    shape: Shape,
    modifier: Modifier = Modifier,
    imageLoader: ImageLoader = CoverImageLoader.get(LocalContext.current),
) {
    val context = LocalContext.current
    val sources = remember(context, image) { image.sourcesIn(coverDirectory(context)) }
    var failedCount by remember(sources) { mutableIntStateOf(0) }
    val source = sources.getOrNull(failedCount)
    // 원본이 커도 그릴 크기로 줄여 읽는다.
    val sizeResolver = rememberConstraintsSizeResolver()
    val request = remember(context, source, sizeResolver) {
        ImageRequest.Builder(context)
            .data(source)
            .size(sizeResolver)
            .diskCachePolicy(diskCachePolicyFor(source))
            .build()
    }
    val painter = rememberAsyncImagePainter(
        model = request,
        imageLoader = imageLoader,
        contentScale = ContentScale.Crop,
    )
    val painterState by painter.state.collectAsState()
    // 이미지를 바꾼 직후에는 앞 이미지의 결과가 남아 있다.
    val success = (painterState as? AsyncImagePainter.State.Success)
        ?.takeIf { it.result.request.data == source }
    val error = (painterState as? AsyncImagePainter.State.Error)
        ?.takeIf { it.result.request.data == source }
    // 저장이 끝나 주소에서 파일로 바뀔 때, 파일을 읽는 동안 같은 표지를 그대로 둔다.
    var shownCover by remember(image.libraryUrl ?: image) { mutableStateOf<Painter?>(null) }
    LaunchedEffect(success, error) {
        if (success != null) shownCover = success.painter
        if (error != null) failedCount++
    }

    val cover = success?.painter ?: shownCover
    Box(modifier = modifier.then(sizeResolver), propagateMinConstraints = true) {
        if (cover != null && source != null) {
            Image(
                painter = cover,
                contentDescription = null,
                modifier = Modifier
                    .clip(shape)
                    .border(CoverBorderWidth, InklingTheme.colors.border.coverPlaceholder, shape),
                contentScale = ContentScale.Crop,
            )
        } else {
            ImagePlaceholder(
                size = size,
                shape = shape,
                // 받는 동안에는 이미지가 없다고 알리지 않는다.
                hasIcon = source == null,
            )
        }
    }
}

@Composable
private fun ImagePlaceholder(
    size: BookCoverSize,
    shape: Shape,
    modifier: Modifier = Modifier,
    hasIcon: Boolean = true,
) {
    val colors = InklingTheme.colors
    Box(
        modifier = modifier
            .background(colors.surface.coverPlaceholder, shape)
            .border(CoverBorderWidth, colors.border.coverPlaceholder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!hasIcon) return@Box
        Icon(
            painter = painterResource(InklingIcons.Image),
            contentDescription = null,
            modifier = Modifier.size(
                when (size) {
                    BookCoverSize.Large -> 28.dp
                    BookCoverSize.Medium, BookCoverSize.Small -> 20.dp
                    BookCoverSize.XSmall -> 16.dp
                },
            ),
            tint = if (size == BookCoverSize.Large) colors.text.disabled else colors.text.accent,
        )
    }
}

@Composable
private fun ColorCover(
    title: String,
    author: String,
    color: InklingCoverColor,
    size: BookCoverSize,
    shape: Shape,
    modifier: Modifier = Modifier,
    isOnDarkSurface: Boolean = false,
) {
    val density = LocalDensity.current
    // Figma는 테두리가 있는 표지의 책등과 글을 테두리 폭만큼 안쪽에 둔다.
    val contentInset = if (color.hasBorder) CoverBorderWidth else 0.dp
    val spineX = if (size == BookCoverSize.Large) LargeSpineX else SmallSpineX
    val borderColor = when {
        color.hasBorder -> InklingTheme.colors.border.default
        isOnDarkSurface -> InklingTheme.colors.border.coverPlaceholder
        else -> null
    }
    Box(
        modifier = modifier
            .clearAndSetSemantics {}
            .background(color.background, shape)
            .drawBehind {
                drawRect(
                    color = color.content,
                    topLeft = Offset((spineX + contentInset).toPx(), 0f),
                    size = Size(SpineWidth.toPx(), this.size.height),
                    alpha = SPINE_ALPHA,
                )
            }
            .then(
                if (borderColor != null) {
                    Modifier.border(CoverBorderWidth, borderColor, shape)
                } else {
                    Modifier
                },
            ),
    ) {
        // 표지는 크기가 정해진 그림이라 글꼴 배율을 따르면 글자가 표지를 넘친다. 제목은 옆 글로 읽는다.
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
            when (size) {
                BookCoverSize.Large -> LargeCoverText(title, author, color.content, contentInset)
                BookCoverSize.Medium -> MediumCoverText(title, color.content, contentInset)
                BookCoverSize.Small, BookCoverSize.XSmall -> Unit
            }
        }
    }
}

@Composable
private fun BoxScope.LargeCoverText(
    title: String,
    author: String,
    contentColor: Color,
    contentInset: Dp,
) {
    val spacing = InklingTheme.spacing
    Box(
        Modifier
            .matchParentSize()
            .padding(
                start = spacing.space16,
                top = spacing.space8,
                end = spacing.space8,
                bottom = spacing.space8,
            )
            .border(
                width = CoverBorderWidth,
                color = contentColor.copy(alpha = FRAME_ALPHA),
                shape = InklingTheme.shapes.cover,
            ),
    )
    Column(
        modifier = Modifier
            .matchParentSize()
            .padding(start = LargeTextStart + contentInset, end = spacing.space8 + contentInset)
            .padding(horizontal = spacing.space4),
        verticalArrangement = Arrangement.spacedBy(spacing.space8, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = contentColor,
            style = InklingTheme.typography.coverTitle.breakingAtSpaces(),
            textAlign = TextAlign.Center,
            maxLines = LARGE_TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        if (author.isNotBlank()) {
            Box(
                Modifier
                    .size(width = spacing.space20, height = CoverBorderWidth)
                    .background(contentColor.copy(alpha = AUTHOR_LINE_ALPHA)),
            )
            Text(
                text = author,
                color = contentColor,
                style = InklingTheme.typography.tabDefault.breakingAtSpaces(),
                textAlign = TextAlign.Center,
                maxLines = LARGE_AUTHOR_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MediumCoverText(title: String, contentColor: Color, contentInset: Dp) {
    val spacing = InklingTheme.spacing
    Text(
        text = title,
        modifier = Modifier.padding(
            start = MediumTextStart + contentInset,
            top = spacing.space12 + contentInset,
            end = spacing.space4 + contentInset,
        ),
        color = contentColor,
        style = InklingTheme.typography.coverTitleSm.breakingAtSpaces(),
        maxLines = MEDIUM_TITLE_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val PREVIEW_SCALE = 1.25f
private const val SPINE_ALPHA = 0.18f
private const val FRAME_ALPHA = 0.45f
private const val AUTHOR_LINE_ALPHA = 0.6f
private const val LARGE_TITLE_MAX_LINES = 4
private const val LARGE_AUTHOR_MAX_LINES = 2
private const val MEDIUM_TITLE_MAX_LINES = 4
private val CoverBorderWidth = 1.dp
private val SpineWidth = 1.5.dp
private val LargeSpineX = 6.dp
private val SmallSpineX = 4.dp
private val LargeTextStart = 19.5.dp
private val MediumTextStart = 9.5.dp
private val PreviewCoverShape = RoundedCornerShape(
    topStart = 4.dp,
    topEnd = 10.dp,
    bottomEnd = 10.dp,
    bottomStart = 4.dp,
)

// 1.25배로 키운 밀도 안에서 그려 PreviewCoverShape와 같은 크기가 된다.
private val ScaledPreviewCoverShape = RoundedCornerShape(
    topStart = 3.2.dp,
    topEnd = 8.dp,
    bottomEnd = 8.dp,
    bottomStart = 3.2.dp,
)

// 카카오 썸네일은 담은 책의 것만 기기에 저장한다. 둘러본 검색 결과는 디스크 캐시에 남기지 않는다.
internal fun diskCachePolicyFor(source: Any?): CachePolicy {
    val url = (source as? String)?.toHttpUrlOrNull()
    return if (url != null && isKakaoThumbnailUrl(url)) CachePolicy.DISABLED else CachePolicy.ENABLED
}
