package com.project.inkling.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/** 휴대폰 가로처럼 낮아서 키보드가 올라오면 내용이 보일 자리가 거의 남지 않는 창. */
@Composable
internal fun isShortWindow(): Boolean =
    LocalWindowInfo.current.containerDpSize.height < ShortWindowMaxHeight

private val ShortWindowMaxHeight = 480.dp
