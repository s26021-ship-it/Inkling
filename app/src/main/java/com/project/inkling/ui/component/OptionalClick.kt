package com.project.inkling.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role

/** [onClick]이 없으면 누를 수 없는 안내 글로 남긴다. */
internal fun Modifier.optionalClick(shape: Shape, onClick: (() -> Unit)?): Modifier =
    if (onClick == null) {
        this
    } else {
        this
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
    }
