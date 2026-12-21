/*
 * Copyright (C) 2025-2026 AxionOS Project
 * Copyright (C) 2026 Saikrishna1504
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.android.axion.axionparts.ui.screens

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.axion.axionparts.R
import com.android.axion.axionparts.device.DevicePartEntry
import com.android.axion.axionparts.device.DevicePartsRegistry
import com.android.axion.axionparts.device.PersonalizeSlot
import com.android.axion.axionparts.device.rememberDeviceParts
import com.android.axion.compose.preferences.FeatureCard
import com.android.axion.compose.scaffold.AxionScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DeviceExtrasScreen(onBackClick: () -> Unit) {
    val entries by rememberDeviceParts(PersonalizeSlot.DEVICE_EXTRAS)
    val context = LocalContext.current

    AxionScaffold(
        title = stringResource(R.string.device_extras_title),
        onBackClick = onBackClick,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            MaintainerPartsGrid(entries = entries, context = context)
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun MaintainerPartsSection(
    slot: PersonalizeSlot,
    modifier: Modifier = Modifier,
) {
    val entries by rememberDeviceParts(slot)
    if (entries.isEmpty()) return
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(12.dp))
        MaintainerPartsGrid(entries = entries, context = context)
    }
}

@Composable
fun DeviceExtrasDashboardBanner(
    entries: List<DevicePartEntry>,
    onOpenHub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            targetValue = if (isPressed) 0.97f else 1f,
            animationSpec = motionScheme.defaultSpatialSpec(),
            label = "deviceExtrasScale",
        )

    val singleEntry = entries.singleOrNull()
    val title = singleEntry?.title ?: stringResource(R.string.device_extras_title)
    val subtitle =
        if (singleEntry != null) {
            singleEntry.summary.ifBlank { stringResource(R.string.device_extras_summary) }
        } else {
            entries.joinToString(", ") { it.title }
        }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surfaceBright)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = {
                        if (singleEntry != null) {
                            launchDevicePart(context, singleEntry)
                        } else {
                            onOpenHub()
                        }
                    },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (singleEntry != null) {
                    DevicePartIcon(
                        entry = singleEntry,
                        tint = colors.onPrimaryContainer,
                        size = 26.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun MaintainerPartsGrid(
    entries: List<DevicePartEntry>,
    context: Context,
) {
    val colors = MaterialTheme.colorScheme
    val palettes =
        listOf(
            colors.primaryContainer to colors.onPrimaryContainer,
            colors.secondaryContainer to colors.onSecondaryContainer,
            colors.tertiaryContainer to colors.onTertiaryContainer,
        )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        entries.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEachIndexed { colIdx, entry ->
                    val (bgColor, tintColor) = palettes[(rowIdx * 2 + colIdx) % palettes.size]
                    FeatureCard(
                        title = entry.title,
                        summary = entry.summary,
                        onClick = { launchDevicePart(context, entry) },
                        modifier = Modifier.weight(1f),
                        illustrationColor = bgColor,
                    ) {
                        DevicePartIcon(
                            entry = entry,
                            tint = tintColor,
                            size = 36.dp,
                        )
                    }
                }
                if (pair.size == 1 && entries.size > 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DevicePartIcon(
    entry: DevicePartEntry,
    tint: Color,
    size: Dp,
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(48) }
    var bitmap by remember(entry.componentName, entry.iconResId) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(entry.componentName, entry.iconResId) {
        bitmap =
            withContext(Dispatchers.IO) {
                DevicePartsRegistry.loadIconBitmap(context, entry, sizePx)
            }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = null,
            colorFilter = if (entry.iconTintable) ColorFilter.tint(tint) else null,
            modifier = Modifier.size(size),
        )
    } else {
        Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size),
        )
    }
}

private fun launchDevicePart(context: Context, entry: DevicePartEntry) {
    runCatching { context.startActivity(entry.buildLaunchIntent()) }
}
