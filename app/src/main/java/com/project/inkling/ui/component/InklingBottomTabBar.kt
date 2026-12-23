package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

enum class InklingTab(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    Today(R.string.tab_today, InklingIcons.Home),
    Capture(R.string.tab_capture, InklingIcons.Camera),
    Books(R.string.tab_books, InklingIcons.Books),
}

/** 시스템 내비게이션 영역까지 배경을 채운다. 키보드가 올라와도 함께 올라오지 않는다. */
@Composable
fun InklingBottomTabBar(
    selectedTab: InklingTab,
    onTabSelected: (InklingTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    BottomBarContainer(insets = bottomBarInsetsWithoutKeyboard(), modifier = modifier) {
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .selectableGroup(),
        ) {
            InklingTab.entries.forEach { tab ->
                InklingBottomTab(
                    tab = tab,
                    selected = tab == selectedTab,
                    onClick = { onTabSelected(tab) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.InklingBottomTab(
    tab: InklingTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val contentColor = if (selected) colors.text.primary else colors.text.secondary
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .heightIn(min = TabHeight)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(top = InklingTheme.spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = null,
            modifier = Modifier.size(TabIconSize),
            tint = contentColor,
        )
        Text(
            text = stringResource(tab.label),
            modifier = Modifier.fillMaxWidth(),
            color = contentColor,
            style = (if (selected) typography.tabSelected else typography.tabDefault)
                .breakingAtSpaces(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun bottomBarInsetsWithoutKeyboard(): WindowInsets =
    WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

private val TabHeight = 50.dp
private val TabIconSize = 24.dp
