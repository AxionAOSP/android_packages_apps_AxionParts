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

package com.android.axion.axionparts.ui.components

import android.content.ContentResolver
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferencePosition
import com.axion.essentials.EssentialContactCodec
import com.axion.essentials.EssentialKeys
import com.axion.essentials.ui.EssentialAppsPreference as SdkEssentialAppsPreference

const val ESSENTIAL_APP_LIST_KEY = EssentialKeys.KEY_ESSENTIAL_PACKAGES

fun getEssentialApps(contentResolver: ContentResolver): Set<String> =
    EssentialContactCodec.getApps(contentResolver)

fun saveEssentialApps(contentResolver: ContentResolver, packages: Set<String>) {
    EssentialContactCodec.saveApps(contentResolver, packages)
}

@Composable
fun EssentialAppsPreference(
    modifier: Modifier = Modifier,
    onNavigateToAppPicker: (selectedApps: Set<String>) -> Unit,
    position: PreferencePosition = LocalPreferencePosition.current,
) {
    SdkEssentialAppsPreference(
        modifier = modifier,
        onNavigateToAppPicker = onNavigateToAppPicker,
        position = position,
    )
}
