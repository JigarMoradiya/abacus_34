package com.jigar.me.ui.view.home.screens.home.components

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.jigar.me.ui.jetpack.utils.AudioPlayerManager
import com.jigar.me.ui.view.ab.AbMenuKind
import com.jigar.me.ui.view.ab.AbMenuTile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import com.jigar.me.R
import com.jigar.me.data.local.data.DeviceInfo
import com.jigar.me.data.model.dbtable.abacus_all_data.Level
import com.jigar.me.ui.jetpack.utils.ui.extensions.scaled
import com.jigar.me.ui.view.home.screens.home.viewmodels.HomeUiState
import com.jigar.me.ui.view.home.theme.AppDimens

@Composable
fun HomeMenuScreen(
    uiState: HomeUiState,
    onMenuClick: (Level) -> Unit,
    modifier: Modifier
) {
    if (DeviceInfo.isTablet) {
        // Tablet: 4-col fixed grid.
        // BoxWithConstraints gives the exact available width + height so we can
        // compute a square cell size that fits both dimensions.
        BoxWithConstraints(modifier = modifier) {
            val columns = 4
            val hPad     = AppDimens.Dimens12
            val vPad     = AppDimens.Dimens4
            val gap      = AppDimens.Dimens12
            val cellByW  = (maxWidth  - hPad * 2 - gap * (columns - 1)) / columns
            val cellByH  = (maxHeight - vPad * 2 - gap)     / 2
            val cellSize = minOf(cellByW, cellByH)

            val rows = uiState.menuLevels.chunked(columns)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = vPad),
                verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)
                    ) {
                        rowItems.forEach { level ->
                            HomeMenuItem(
                                level    = level,
                                size     = cellSize,
                                onClick  = { onMenuClick(level) }
                            )
                        }
                        // Pad row if fewer than `columns` items
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.size(cellSize))
                        }
                    }
                }
            }
        }
    } else {
        // Phone: horizontal scroll row
        LazyRow(
            modifier = modifier.padding(vertical = AppDimens.Dimens4),
            contentPadding = PaddingValues(horizontal = AppDimens.Dimens12)
        ) {
            items(uiState.menuLevels) { level ->
                HomeMenuItem(
                    level   = level,
                    size    = null,
                    onClick = { onMenuClick(level) }
                )
            }
        }
    }
}

@Composable
fun HomeMenuItem(
    level: Level,
    size: Dp?,
    onClick: () -> Unit
) {
    // Phone: aspectRatio(1f) keeps item square within the LazyRow height.
    // Tablet: explicit Modifier.size(cellSize) from the grid calculation.
    val boxModifier = if (size != null) Modifier.size(size) else Modifier.aspectRatio(1f)

    BoxWithConstraints(modifier = boxModifier) {
        val itemSize = minOf(maxWidth, maxHeight)
        val kind = AbMenuKind.fromMenuName(level.name)
        if (kind != null) {
            // Our own drawn icon (it plays the click sound itself); menus we have no drawing for still use the server picture.
            AbMenuTile(kind = kind, size = itemSize, onClick = onClick)
        } else {
            Card(
                onClick = { AudioPlayerManager.playSoundBtnClick(); onClick() },
                shape = CircleShape,
                elevation = CardDefaults.cardElevation(AppDimens.Dimens4),
                colors = CardDefaults.cardColors(
                    containerColor = colorResource(R.color.home_menu_icon_bg)
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppDimens.Dimens8)
            ) {
                AsyncImage(
                    model = level.icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // the fixed badge's word through stringResource, so it follows a language change like the tile names do
        val fixedWord = com.jigar.me.ui.view.home.screens.home.HomeMenuOrder.FIXED_TAGS[level.name]?.let { stringResource(it) }
        val tag = com.jigar.me.ui.view.home.screens.home.HomeMenuOrder.tag(level.name, level.tag) { fixedWord.orEmpty() }
        if (tag != null) {
            HomeTagBadge(
                text = tag,
                size = itemSize,
                // phones: 8 dp up (owner 2026-12-08), room above the row; tablets keep 4 dp, their grid has less room on top
                modifier = Modifier.align(Alignment.TopCenter).offset(y = if (DeviceInfo.isTablet) (-4).dp else (-8).dp).zIndex(10f)
            )
        }
    }
}
