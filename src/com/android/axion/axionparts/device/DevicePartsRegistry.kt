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

package com.android.axion.axionparts.device

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PersonalizeSlot {
    DEVICE_EXTRAS,
    LOCKSCREEN,
    UI_FEATURES,
    SOUND,
    GESTURES,
    PERFORMANCE,
}

data class DevicePartEntry(
    val key: String,
    val componentName: ComponentName,
    val intentAction: String,
    val slot: PersonalizeSlot,
    val title: String,
    val summary: String,
    val keywords: String,
    val order: Int,
    val iconResId: Int,
    val iconTintable: Boolean,
) {
    fun buildLaunchIntent(): Intent =
        Intent(intentAction).apply {
            component = componentName
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}

object DevicePartsRegistry {

    const val ACTION_PERSONALIZE_SETTINGS = "com.android.axion.PERSONALIZE_SETTINGS"
    const val ACTION_IA_SETTINGS = "com.android.settings.action.IA_SETTINGS"

    const val META_CATEGORY = "com.android.settings.category"
    const val META_AXION_CATEGORY = "com.android.axion.category"
    const val META_TITLE = "com.android.settings.title"
    const val META_SUMMARY = "com.android.settings.summary"
    const val META_SUMMARY_URI = "com.android.settings.summary_uri"
    const val META_KEYWORDS = "com.android.settings.keywords"
    const val META_ICON = "com.android.settings.icon"
    const val META_ICON_TINTABLE = "com.android.settings.icon_tintable"
    const val META_ORDER = "com.android.settings.order"
    const val META_KEY = "com.android.settings.keyhint"

    fun queryAll(context: Context, resolveDynamicSummaries: Boolean = false): List<DevicePartEntry> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val seen = LinkedHashMap<ComponentName, DevicePartEntry>()

        collectForAction(
            context = context,
            pm = pm,
            selfPkg = selfPkg,
            action = ACTION_PERSONALIZE_SETTINGS,
            defaultSlotWhenUnset = PersonalizeSlot.DEVICE_EXTRAS,
            resolveDynamicSummaries = resolveDynamicSummaries,
            out = seen,
        )
        collectForAction(
            context = context,
            pm = pm,
            selfPkg = selfPkg,
            action = ACTION_IA_SETTINGS,
            defaultSlotWhenUnset = null,
            resolveDynamicSummaries = resolveDynamicSummaries,
            out = seen,
        )

        return seen.values.sortedWith(
            compareBy<DevicePartEntry> { it.order }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                .thenBy { it.componentName.flattenToShortString() }
        )
    }

    fun querySlot(
        context: Context,
        slot: PersonalizeSlot,
        resolveDynamicSummaries: Boolean = true,
    ): List<DevicePartEntry> =
        queryAll(context, resolveDynamicSummaries).filter { it.slot == slot }

    fun loadIconBitmap(context: Context, entry: DevicePartEntry, sizePx: Int = 96): ImageBitmap? {
        if (entry.iconResId == 0) return null
        return runCatching {
            val res = context.packageManager.getResourcesForApplication(entry.componentName.packageName)
            val drawable = res.getDrawable(entry.iconResId, context.theme) ?: return null
            drawableToBitmap(drawable, sizePx).asImageBitmap()
        }.getOrNull()
    }

    private fun collectForAction(
        context: Context,
        pm: PackageManager,
        selfPkg: String,
        action: String,
        defaultSlotWhenUnset: PersonalizeSlot?,
        resolveDynamicSummaries: Boolean,
        out: MutableMap<ComponentName, DevicePartEntry>,
    ) {
        val query = Intent(action)
        val resolved =
            runCatching {
                pm.queryIntentActivities(
                    query,
                    PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
                )
            }.getOrDefault(emptyList())

        for (info in resolved) {
            val activityInfo = info.activityInfo ?: continue
            val appInfo = activityInfo.applicationInfo ?: continue
            if (activityInfo.packageName == selfPkg) continue
            if (!isSystemApp(appInfo)) continue
            if (!activityInfo.enabled || !appInfo.enabled) continue

            val component = ComponentName(activityInfo.packageName, activityInfo.name)
            if (out.containsKey(component)) continue

            val meta = activityInfo.metaData
            val rawCategory =
                meta?.getString(META_AXION_CATEGORY)?.takeIf { it.isNotBlank() }
                    ?: meta?.getString(META_CATEGORY)?.takeIf { it.isNotBlank() }
            val slot = resolveSlot(rawCategory, defaultSlotWhenUnset) ?: continue

            val targetRes =
                runCatching { pm.getResourcesForApplication(appInfo) }.getOrNull()
            val title = resolveMetaText(meta, META_TITLE, targetRes)
                ?: activityInfo.loadLabel(pm)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: continue

            val staticSummary = resolveMetaText(meta, META_SUMMARY, targetRes).orEmpty()
            val dynamicSummary =
                if (resolveDynamicSummaries) {
                    resolveProviderSummary(context, meta)
                } else {
                    null
                }
            val summary = dynamicSummary?.takeIf { it.isNotBlank() } ?: staticSummary
            val keywords = resolveMetaText(meta, META_KEYWORDS, targetRes).orEmpty()
            val keyHint =
                meta?.getString(META_KEY)?.takeIf { it.isNotBlank() }
                    ?: "device_part_${component.packageName}_${component.className}"

            val iconResId = resolveIconRes(meta, activityInfo)
            val iconTintable = meta?.getBoolean(META_ICON_TINTABLE, true) ?: true
            val order = meta?.getInt(META_ORDER, 0) ?: 0

            out[component] =
                DevicePartEntry(
                    key = keyHint,
                    componentName = component,
                    intentAction = action,
                    slot = slot,
                    title = title,
                    summary = summary,
                    keywords = keywords,
                    order = order,
                    iconResId = iconResId,
                    iconTintable = iconTintable,
                )
        }
    }

    private fun isSystemApp(appInfo: ApplicationInfo): Boolean {
        val mask = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        return (appInfo.flags and mask) != 0
    }

    private fun resolveSlot(rawCategory: String?, fallback: PersonalizeSlot?): PersonalizeSlot? {
        val normalized = rawCategory?.trim()?.lowercase() ?: return fallback
        return when (normalized) {
            "com.android.axion.category.personalize",
            "com.android.axion.category.personalize_device",
            "com.android.settings.category.ia.personalize",
            "personalize",
            "device",
            "device_extras" -> PersonalizeSlot.DEVICE_EXTRAS

            "com.android.axion.category.personalize_lockscreen",
            "com.android.settings.category.ia.personalize.lockscreen",
            "lockscreen" -> PersonalizeSlot.LOCKSCREEN

            "com.android.axion.category.personalize_ui",
            "com.android.settings.category.ia.personalize.ui",
            "ui_features",
            "ui" -> PersonalizeSlot.UI_FEATURES

            "com.android.axion.category.personalize_sound",
            "com.android.settings.category.ia.personalize.sound",
            "sound" -> PersonalizeSlot.SOUND

            "com.android.axion.category.personalize_gestures",
            "com.android.settings.category.ia.personalize.gestures",
            "gestures" -> PersonalizeSlot.GESTURES

            "com.android.axion.category.personalize_performance",
            "com.android.settings.category.ia.personalize.performance",
            "performance" -> PersonalizeSlot.PERFORMANCE

            else -> null
        }
    }

    private fun resolveMetaText(meta: Bundle?, key: String, res: Resources?): String? {
        if (meta == null || !meta.containsKey(key)) return null
        val resId = meta.getInt(key, 0)
        if (resId != 0 && res != null) {
            runCatching { res.getString(resId) }
                .getOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { return it }
        }
        return meta.getCharSequence(key)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun resolveIconRes(meta: Bundle?, activityInfo: ActivityInfo): Int {
        val metaIcon = meta?.getInt(META_ICON, 0) ?: 0
        if (metaIcon != 0) return metaIcon
        if (activityInfo.icon != 0) return activityInfo.icon
        return activityInfo.iconResource
    }

    private fun resolveProviderSummary(context: Context, meta: Bundle?): String? {
        val rawUri = meta?.getString(META_SUMMARY_URI)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val uri = Uri.parse(rawUri)
            val method = uri.lastPathSegment ?: "getSummary"
            val bundle = context.contentResolver.call(uri, method, null, null)
            bundle?.getCharSequence(META_SUMMARY)?.toString()?.trim()
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, targetPx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(targetPx * 2) ?: targetPx
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(targetPx * 2) ?: targetPx
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}

@Composable
fun rememberDeviceParts(slot: PersonalizeSlot): State<List<DevicePartEntry>> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val refreshTick = remember { mutableIntStateOf(0) }
    val state = remember(slot) {
        mutableStateOf(DevicePartsRegistry.querySlot(context, slot, resolveDynamicSummaries = false))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick.intValue++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(slot, refreshTick.intValue) {
        state.value =
            withContext(Dispatchers.IO) {
                DevicePartsRegistry.querySlot(context, slot, resolveDynamicSummaries = true)
            }
    }

    return state
}
