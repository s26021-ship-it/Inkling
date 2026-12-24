package com.project.inkling.ui.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.coroutines.cancellation.CancellationException
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ShareRoute(
    quoteId: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val exporter = remember(context) { AndroidShareImageExporter(context) }
    val viewModel: ShareViewModel = koinViewModel(key = "share-$quoteId") {
        parametersOf(quoteId, exporter)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val content = uiState as? ShareUiState.Content
    val cardLayer = rememberGraphicsLayer()

    LaunchedEffect(content?.pendingExport) {
        if (content?.pendingExport == null) return@LaunchedEffect
        // 고른 색과 토글이 카드에 그려진 다음에 뜬다.
        withFrameNanos {}
        try {
            val bitmap = cardLayer.toImageBitmap().asAndroidBitmap()
            viewModel.onCardCaptured { output ->
                // 뜬 그림은 하드웨어 비트맵이라 압축하기 전에 옮긴다.
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
                    .compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: RuntimeException) {
            viewModel.onCaptureFailed()
        }
    }
    LaunchedEffect(content?.pendingShareUri) {
        val shareUri = content?.pendingShareUri ?: return@LaunchedEffect
        viewModel.onShareLaunched(context.startImageShare(shareUri))
    }

    ShareScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onBackgroundSelected = viewModel::onBackgroundSelected,
        onCustomColorClick = viewModel::onCustomColorClick,
        onColorPickerDismissed = viewModel::onColorPickerDismissed,
        onPageIncludedChange = viewModel::onPageIncludedChange,
        onThoughtIncludedChange = viewModel::onThoughtIncludedChange,
        onSaveClick = viewModel::onSaveClick,
        onShareClick = viewModel::onShareClick,
        onNoticeDismissed = viewModel::onNoticeDismissed,
        modifier = modifier,
        cardLayer = cardLayer,
    )
}

/** 받는 앱에 이 그림의 읽기 권한만 주고 공유 창을 연다. 열지 못하면 false다. */
internal fun Context.startImageShare(uriText: String): Boolean {
    val uri = uriText.toUri()
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = AndroidShareImageExporter.MIME_TYPE_PNG
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        startActivity(Intent.createChooser(sendIntent, null))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private const val PNG_QUALITY = 100
