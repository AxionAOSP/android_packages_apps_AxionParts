/*
 * Copyright (C) 2025 AxionOS Project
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

package com.android.axion.axionparts.ui.screens

import android.os.SystemProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.axion.axionparts.R
import com.android.axion.axionparts.device.PersonalizeSlot
import com.android.axion.compose.preferences.FeatureCard
import com.android.axion.compose.scaffold.AxionScaffold

@Composable
fun PerformanceScreen(
    onBackClick: (() -> Unit)? = null,
    showTopBar: Boolean = true,
    onNavigateToDetail: (String) -> Unit = {},
) {
    if (showTopBar) {
        AxionScaffold(
            title = stringResource(R.string.performance),
            onBackClick = { onBackClick?.invoke() },
        ) { innerPadding ->
            PerformanceContent(
                onAppOptimizationClick = { onNavigateToDetail("app_optimization") },
                onBackgroundManagerClick = { onNavigateToDetail("background_manager") },
                onKernelManagerClick = { onNavigateToDetail("kernel_manager") },
                onRamPlusClick = { onNavigateToDetail("ram_plus") },
                modifier = Modifier.padding(innerPadding),
            )
        }
    } else {
        PerformanceContent(
            onAppOptimizationClick = { onNavigateToDetail("app_optimization") },
            onBackgroundManagerClick = { onNavigateToDetail("background_manager") },
            onKernelManagerClick = { onNavigateToDetail("kernel_manager") },
            onRamPlusClick = { onNavigateToDetail("ram_plus") },
            modifier = Modifier,
        )
    }
}

@Composable
private fun PerformanceContent(
    onAppOptimizationClick: () -> Unit,
    onBackgroundManagerClick: () -> Unit,
    onKernelManagerClick: () -> Unit,
    onRamPlusClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ramPlusSupported = remember {
        SystemProperties.getBoolean("persist.sys.ax_rp_supp", false)
    }

    Column(
        modifier =
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        val icons = Icons.Default
        val outlinedIcons = Icons.Outlined
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FeatureCard(
                title = stringResource(R.string.app_optimization_title),
                summary = stringResource(R.string.app_optimization_summary),
                onClick = onAppOptimizationClick,
                modifier = Modifier.weight(1f),
                illustrationColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector = icons.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp),
                )
            }
            FeatureCard(
                title = stringResource(R.string.background_manager),
                summary = stringResource(R.string.background_manager_summary),
                onClick = onBackgroundManagerClick,
                modifier = Modifier.weight(1f),
                illustrationColor = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Icon(
                    imageVector = outlinedIcons.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FeatureCard(
                title = stringResource(R.string.kernel_manager),
                summary = stringResource(R.string.kernel_manager_summary),
                onClick = onKernelManagerClick,
                modifier = Modifier.weight(1f),
                illustrationColor = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
                Icon(
                    imageVector = icons.Sensors,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(36.dp),
                )
            }
            if (ramPlusSupported) {
                FeatureCard(
                    title = stringResource(R.string.ram_plus),
                    summary = stringResource(R.string.ram_plus_summary),
                    onClick = onRamPlusClick,
                    modifier = Modifier.weight(1f),
                    illustrationColor = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Icon(
                        imageVector = outlinedIcons.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        MaintainerPartsSection(slot = PersonalizeSlot.PERFORMANCE)

        Spacer(modifier = Modifier.height(32.dp))
    }
}
