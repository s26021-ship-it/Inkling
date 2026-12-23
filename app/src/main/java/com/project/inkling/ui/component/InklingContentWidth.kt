package com.project.inkling.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** 넓은 화면에서 본문과 바의 안쪽 내용이 넘지 않는 폭. */
val InklingContentMaxWidth = 480.dp

/** 폭을 채우되 [InklingContentMaxWidth]를 넘으면 가운데에 둔다. 배경 다음에 적용한다. */
fun Modifier.inklingContentWidth(): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = InklingContentMaxWidth)
    .fillMaxWidth()
