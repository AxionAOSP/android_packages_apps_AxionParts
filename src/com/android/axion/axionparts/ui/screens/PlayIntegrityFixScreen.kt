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

import android.app.Activity
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.axion.compose.preferences.ListPreference
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.PreferencePosition
import com.android.axion.compose.preferences.SecureSettingSwitch
import com.android.axion.compose.preferences.SwitchPreference
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.axionparts.R
import com.android.axion.compose.scaffold.AxionScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.provider.Settings
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import com.android.axion.axionparts.ui.theme.MaxContentWidth

private const val TAG = "PlayIntegrityFix"
private const val PIF_CONFIG_KEY = "spoof_pif_config"
private const val PIF_PHOTOS_KEY = "spoof_pif_photos"
private const val PIF_SERIES_KEY = "spoof_pif_series"
private const val PIF_DEVICE_KEY = "spoof_pif_device"
private const val PIF_CHANNEL_KEY = "spoof_pif_channel"
private const val PIF_CONFIG_NAME = "pif.json"
private const val GOOGLE_URL = "https://developer.android.com"
private const val FLASH_URL = "https://flash.android.com"
private const val FLASH_API = "https://content-flashstation-pa.googleapis.com/v1/builds"
private const val PIXEL_BULLETIN_URL = "https://source.android.com/docs/security/bulletin/pixel"
private const val KEY_VENDING_BUILD = "spoofVendingBuild"
private const val KEY_VERBOSE_LOGS = "verboseLogs"
private const val DEFAULT_VERBOSE_LOGS = "0"
private const val MAX_PIF_IMPORT_BYTES = 64 * 1024
private const val OTA_HEADER_READ_BYTES = 16 * 1024
private const val CANARY_EXPIRY_DAYS = 42L

private val VERSIONS_REGEX =
    Regex("""(?:https://developer\.android\.com)?/about/versions/(\d+)""")
private val DEVICE_ROW_REGEX = Regex(
    """<tr id="([^"]+)">\s*<td[^>]*>([^<]+)</td>""",
    RegexOption.DOT_MATCHES_ALL
)
private val BETA_OTA_LINK_REGEX = Regex(
    """href="(https://dl\.google\.com/[^"]*ota/([^/"]+)_beta[^"]*?\.zip)""""
)
private val API_KEY_REGEX = Regex("""AIza[0-9A-Za-z_-]{35}""")
private val FINGERPRINT_FORMAT_REGEX = Regex(
    """^[^/:\s]+/[^/:\s]+/[^/:\s]+:[^/:\s]+/[^/:\s]+/[^/:\s]+:[^/:\s]+/[^/:\s]+$"""
)
private val DERIVED_FINGERPRINT_KEYS = listOf(
    "BRAND", "PRODUCT", "DEVICE", "RELEASE", "ID", "INCREMENTAL", "TYPE", "TAGS"
)

private val PRESERVED_KEYS = listOf(
    "spoofBuild", "spoofProps", "spoofProvider", "spoofSignature",
    KEY_VENDING_BUILD, "spoofVendingFinger", "spoofVendingSdk", "DEBUG", KEY_VERBOSE_LOGS
)

private val DEFAULT_SPOOF_FLAGS = linkedMapOf(
    "spoofBuild" to "true",
    "spoofProps" to "true",
    "spoofProvider" to "false",
    "spoofSignature" to "false",
    KEY_VENDING_BUILD to "true",
    "spoofVendingSdk" to "false",
    "DEBUG" to "false"
)

enum class PifChannel(val id: String, val label: String) {
    AUTO("auto", "Auto (Freshest)"),
    CANARY("canary", "Canary"),
    BETA("beta", "Beta OTA");

    companion object {
        fun fromId(id: String?): PifChannel =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

private fun JSONObject.putDefaultSpoofFlags(): JSONObject = apply {
    DEFAULT_SPOOF_FLAGS.forEach { (key, value) -> if (!has(key)) put(key, value) }
}
private fun isTrue(value: String) = value == "1" || value.equals("true", ignoreCase = true)

enum class PixelSeries(
    val id: String,
    val badge: String,
    val chipLabel: String,
    val titleRes: Int,
    val devices: List<String>
) {
    ALL(
        id = "all",
        badge = "All",
        chipLabel = "",
        titleRes = R.string.pixel_series_all,
        devices = emptyList()
    ),
    PIXEL_6(
        id = "6",
        badge = "6",
        chipLabel = "Pixel 6",
        titleRes = R.string.pixel_series_6,
        devices = listOf("bluejay", "oriole", "raven")
    ),
    PIXEL_7(
        id = "7",
        badge = "7",
        chipLabel = "Pixel 7",
        titleRes = R.string.pixel_series_7,
        devices = listOf("lynx", "panther", "cheetah", "felix", "tangorpro")
    ),
    PIXEL_8(
        id = "8",
        badge = "8",
        chipLabel = "Pixel 8",
        titleRes = R.string.pixel_series_8,
        devices = listOf("akita", "shiba", "husky")
    ),
    PIXEL_9(
        id = "9",
        badge = "9",
        chipLabel = "Pixel 9",
        titleRes = R.string.pixel_series_9,
        devices = listOf("tegu", "tokay", "caiman", "komodo", "comet")
    ),
    PIXEL_10(
        id = "10",
        badge = "10",
        chipLabel = "Pixel 10",
        titleRes = R.string.pixel_series_10,
        devices = listOf("stallion", "frankel", "blazer", "mustang", "rango")
    ),
    PIXEL_11(
        id = "11",
        badge = "11",
        chipLabel = "Pixel 11",
        titleRes = R.string.pixel_series_10,
        devices = listOf("formosan", "cubs", "grizzly", "kodiak", "yogi")
    );

    companion object {
        fun fromId(id: String?): PixelSeries =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

private val DEVICE_MODEL_MAP = mapOf(
    "oriole" to "Pixel 6",
    "raven" to "Pixel 6 Pro",
    "bluejay" to "Pixel 6a",
    "panther" to "Pixel 7",
    "cheetah" to "Pixel 7 Pro",
    "lynx" to "Pixel 7a",
    "felix" to "Pixel Fold",
    "tangorpro" to "Pixel Tablet",
    "shiba" to "Pixel 8",
    "husky" to "Pixel 8 Pro",
    "akita" to "Pixel 8a",
    "tokay" to "Pixel 9",
    "caiman" to "Pixel 9 Pro",
    "komodo" to "Pixel 9 Pro XL",
    "comet" to "Pixel 9 Pro Fold",
    "tegu" to "Pixel 9a",
    "frankel" to "Pixel 10",
    "blazer" to "Pixel 10 Pro",
    "mustang" to "Pixel 10 Pro XL",
    "rango" to "Pixel 10 Pro Fold",
    "stallion" to "Pixel 10a",
    "cubs" to "Pixel 11",
    "grizzly" to "Pixel 11 Pro",
    "kodiak" to "Pixel 11 Pro XL",
    "yogi" to "Pixel 11 Pro Fold",
    "formosan" to "Pixel 11a",
    "galago" to "Pixel 12",
    "sasquatch" to "Pixel 12 Pro",
    "silverback" to "Pixel 12 Pro XL",
    "capuchin" to "Pixel 12 Pro Fold",
)
data class ConfigFileState(
    val fileName: String,
    val exists: Boolean,
    val isActive: Boolean,
    val data: Map<String, String> = emptyMap()
)

@Composable
fun PlayIntegrityFixScreen(
    onBackClick: (() -> Unit)? = null,
    showTopBar: Boolean = true
) {
    if (showTopBar) {
        AxionScaffold(
            title = stringResource(R.string.play_integrity_fix),
            onBackClick = { onBackClick?.invoke() },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                PlayIntegrityFixContent(
                    modifier = Modifier.widthIn(max = MaxContentWidth)
                )
            }
        }
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            PlayIntegrityFixContent(
                modifier = Modifier.widthIn(max = MaxContentWidth)
            )
        }
    }
}

@Composable
fun PlayIntegrityFixContent(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var configFiles by remember { mutableStateOf(listOf<ConfigFileState>()) }
    var activeConfig by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSeriesDialog by remember { mutableStateOf(false) }
    var selectedSeries by remember {
        mutableStateOf(
            PixelSeries.fromId(Settings.Secure.getString(context.contentResolver, PIF_SERIES_KEY))
        )
    }
    var selectedDevice by remember {
        mutableStateOf(
            Settings.Secure.getString(context.contentResolver, PIF_DEVICE_KEY)?.trim().orEmpty()
        )
    }
    var selectedChannel by remember {
        mutableStateOf(
            PifChannel.fromId(Settings.Secure.getString(context.contentResolver, PIF_CHANNEL_KEY))
        )
    }
    var editingFieldKey by remember { mutableStateOf<String?>(null) }
    var editingFieldValue by remember { mutableStateOf("") }
    var deleteTargetFile by remember { mutableStateOf("") }
    var isFetching by remember { mutableStateOf(false) }
    var fetchStatus by remember { mutableStateOf("") }
    fun readCurrentConfig(): Map<String, String> {
        val content = Settings.Secure.getString(context.contentResolver, PIF_CONFIG_KEY)
            ?: return emptyMap()
        return try {
            val trimmed = content.trim()
            if (trimmed.isEmpty()) return emptyMap()
            val result = mutableMapOf<String, String>()
            if (trimmed.startsWith("{")) {
                val json = JSONObject(trimmed)
                json.keys().forEach { key -> result[key] = json.optString(key, "") }
            } else {
                trimmed.lines().forEach { line ->
                    val l = line.trim()
                    if (l.isNotEmpty() && !l.startsWith("#") && !l.startsWith("//")) {
                        val eq = l.indexOf('=')
                        if (eq > 0) {
                            result[l.substring(0, eq).trim()] =
                                l.substring(eq + 1).substringBefore('#').trim()
                        }
                    }
                }
            }
            result
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse config: ${e.message}")
            emptyMap()
        }
    }

    fun refreshStatus() {
        val data = readCurrentConfig()
        val exists = data.isNotEmpty()
        configFiles = listOf(ConfigFileState(PIF_CONFIG_NAME, exists, exists, data))
        activeConfig = if (exists) PIF_CONFIG_NAME else ""
    }

    LaunchedEffect(Unit) {
        refreshStatus()
    }

    fun updateConfigFlag(key: String, value: String) {
        try {
            val existing = Settings.Secure.getString(context.contentResolver, PIF_CONFIG_KEY)
            if (existing.isNullOrBlank()) {
                Toast.makeText(context, context.getString(R.string.no_config_loaded), Toast.LENGTH_SHORT).show()
                return
            }
            val json = JSONObject(normalizePifPayload(existing))
            if (key == "FINGERPRINT") {
                val trimmedFp = value.trim()
                require(FINGERPRINT_FORMAT_REGEX.matches(trimmedFp)) {
                    "Invalid fingerprint format (expected brand/product/device:ver/id/inc:type/tags)"
                }
                DERIVED_FINGERPRINT_KEYS.forEach { json.remove(it) }
                json.put(key, trimmedFp)
            } else if (key == "DEVICE_INITIAL_SDK_INT") {
                val sdk = value.trim().toIntOrNull()
                require(sdk != null && sdk in 21..45) { "Initial SDK must be an integer (21..45)" }
                json.put(key, sdk.toString())
            } else {
                json.put(key, value.trim())
            }
            Settings.Secure.putString(context.contentResolver, PIF_CONFIG_KEY, json.toString(2))
            refreshStatus()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update $key", e)
            Toast.makeText(context, context.getString(R.string.failed_to_update, e.message ?: ""), Toast.LENGTH_SHORT).show()
        }
    }

    fun fetchPixelBetaPif(
        series: PixelSeries = selectedSeries,
        channel: PifChannel = selectedChannel,
        specificDevice: String = selectedDevice
    ) {
        scope.launch {
            isFetching = true
            fetchStatus = context.getString(R.string.fetching)

            try {
                val result = withContext(Dispatchers.IO) {
                    fetchPifFromGoogle(series, channel, specificDevice)
                }
                when (result) {
                    is PifFetchResult.Success -> {
                        val existing = readCurrentConfig()
                        PRESERVED_KEYS.forEach { key ->
                            existing[key]?.let { value -> result.pifData.put(key, value) }
                        }
                        result.pifData.putDefaultSpoofFlags()
                        Settings.Secure.putString(
                            context.contentResolver,
                            PIF_CONFIG_KEY,
                            result.pifData.toString(2)
                        )
                        Toast.makeText(context, context.getString(R.string.fetched_model, result.model), Toast.LENGTH_SHORT).show()
                        fetchStatus = ""
                        refreshStatus()
                    }
                    is PifFetchResult.Error -> {
                        Toast.makeText(context, context.getString(R.string.failed_message, result.message), Toast.LENGTH_LONG).show()
                        fetchStatus = ""
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch PIF config: ${e.message}")
                Toast.makeText(context, context.getString(R.string.failed_message, e.message ?: ""), Toast.LENGTH_LONG).show()
                fetchStatus = ""
            } finally {
                isFetching = false
            }
        }
    }
    
    val pifPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes()
                    } ?: ByteArray(0)
                    require(bytes.isNotEmpty()) { "Config file is empty" }
                    require(bytes.size <= MAX_PIF_IMPORT_BYTES) { "Config file exceeds 64 KB limit" }
                    require(!bytes.contains(0.toByte())) { "Binary files cannot be imported as PIF config" }
                    val raw = bytes.toString(StandardCharsets.UTF_8)

                    val normalized = normalizePifPayload(raw)
                    Settings.Secure.putString(context.contentResolver, PIF_CONFIG_KEY, normalized)
                    Toast.makeText(context, context.getString(R.string.imported_as, PIF_CONFIG_NAME), Toast.LENGTH_SHORT).show()
                    refreshStatus()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to import PIF config: ${e.message}")
                    Toast.makeText(context, context.getString(R.string.failed_message, e.message ?: ""), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(context.getString(R.string.delete_file_title, deleteTargetFile)) },
            text = { Text(context.getString(R.string.delete_config_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        try {
                            Settings.Secure.putString(context.contentResolver, PIF_CONFIG_KEY, null)
                            Toast.makeText(context, context.getString(R.string.deleted_file, deleteTargetFile), Toast.LENGTH_SHORT).show()
                            refreshStatus()
                        } catch (e: Exception) {
                            Toast.makeText(context, context.getString(R.string.failed_message, e.message ?: ""), Toast.LENGTH_LONG).show()
                        }
                        showDeleteDialog = false
                        deleteTargetFile = ""
                    }
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false; deleteTargetFile = "" }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    editingFieldKey?.let { fieldKey ->
        AlertDialog(
            onDismissRequest = { editingFieldKey = null },
            title = { Text("Edit $fieldKey") },
            text = {
                OutlinedTextField(
                    value = editingFieldValue,
                    onValueChange = { editingFieldValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = fieldKey != "FINGERPRINT",
                    label = { Text(fieldKey) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        updateConfigFlag(fieldKey, editingFieldValue)
                        editingFieldKey = null
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingFieldKey = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    if (showSeriesDialog) {
        val devicesInSeries = remember(selectedSeries) {
            if (selectedSeries == PixelSeries.ALL) {
                DEVICE_MODEL_MAP.keys.toList()
            } else {
                selectedSeries.devices
            }
        }
        AlertDialog(
            onDismissRequest = { showSeriesDialog = false },
            title = { Text("Select Channel & Pixel Device") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Channel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PifChannel.entries.forEach { ch ->
                            FilterChip(
                                selected = selectedChannel == ch,
                                onClick = {
                                    selectedChannel = ch
                                    Settings.Secure.putString(
                                        context.contentResolver,
                                        PIF_CHANNEL_KEY,
                                        ch.id
                                    )
                                },
                                label = { Text(ch.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pixel Series Filter",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelSeries.entries.forEach { series ->
                            FilterChip(
                                selected = selectedSeries == series,
                                onClick = {
                                    selectedSeries = series
                                    Settings.Secure.putString(
                                        context.contentResolver,
                                        PIF_SERIES_KEY,
                                        series.id
                                    )
                                    if (selectedDevice.isNotEmpty()
                                        && series != PixelSeries.ALL
                                        && selectedDevice !in series.devices
                                    ) {
                                        selectedDevice = ""
                                        Settings.Secure.putString(
                                            context.contentResolver,
                                            PIF_DEVICE_KEY,
                                            ""
                                        )
                                    }
                                },
                                label = { Text(series.badge, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Specific Device",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(modifier = Modifier.selectableGroup()) {
                        if (devicesInSeries.size > 1) {
                            val isRandomSelected = selectedDevice.isEmpty()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .selectable(
                                        selected = isRandomSelected,
                                        onClick = {
                                            selectedDevice = ""
                                            Settings.Secure.putString(
                                                context.contentResolver,
                                                PIF_DEVICE_KEY,
                                                ""
                                            )
                                            showSeriesDialog = false
                                        },
                                        role = Role.RadioButton
                                    )
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = isRandomSelected, onClick = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Random (${selectedSeries.chipLabel.ifEmpty { "All Pixels" }})",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Pick any available device in this group",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        devicesInSeries.forEach { dev ->
                            val modelName = DEVICE_MODEL_MAP[dev] ?: dev
                            val sdk = resolveInitialSdkForDevice(dev)
                            val isSelected = selectedDevice == dev
                                || (devicesInSeries.size == 1 && dev == devicesInSeries.first())
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .selectable(
                                        selected = isSelected,
                                        onClick = {
                                            selectedDevice = dev
                                            Settings.Secure.putString(
                                                context.contentResolver,
                                                PIF_DEVICE_KEY,
                                                dev
                                            )
                                            showSeriesDialog = false
                                        },
                                        role = Role.RadioButton
                                    )
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = isSelected, onClick = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "$modelName ($dev)",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Launch SDK $sdk",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSeriesDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        val activeConfigFile = configFiles.find { it.isActive }

        Spacer(modifier = Modifier.height(8.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceBright
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text = stringResource(R.string.fingerprint_spoofing),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (activeConfig.isNotEmpty()) {
                                stringResource(R.string.active_config, activeConfig)
                            } else {
                                stringResource(R.string.no_config_loaded)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { fetchPixelBetaPif(selectedSeries, selectedChannel, selectedDevice) },
                        enabled = !isFetching,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (isFetching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(fetchStatus.ifEmpty { stringResource(R.string.fetching) })
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            val targetLabel = if (selectedDevice.isNotEmpty()) {
                                DEVICE_MODEL_MAP[selectedDevice] ?: selectedDevice
                            } else if (selectedSeries == PixelSeries.ALL) {
                                ""
                            } else {
                                selectedSeries.chipLabel
                            }
                            Text(
                                text = if (targetLabel.isEmpty()) {
                                    stringResource(R.string.fetch_pixel_beta)
                                } else {
                                    stringResource(R.string.fetch_pixel_beta_series, targetLabel)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = { showSeriesDialog = true },
                        enabled = !isFetching,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        val badgeLabel = if (selectedDevice.isNotEmpty()) {
                            selectedDevice
                        } else {
                            selectedSeries.badge
                        }
                        Text(
                            text = "$badgeLabel · ${selectedChannel.id.uppercase()}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = stringResource(R.string.select_pixel_series),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                            }
                            pifPicker.launch(intent)
                        },
                        enabled = !isFetching,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.import_text_verb))
                    }

                    OutlinedButton(
                        onClick = {
                            if (activeConfigFile != null) {
                                deleteTargetFile = activeConfigFile.fileName
                                showDeleteDialog = true
                            }
                        },
                        enabled = !isFetching && activeConfigFile != null,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.delete))
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        SecureSettingSwitch(
            settingKey = PIF_PHOTOS_KEY,
            title = stringResource(R.string.spoof_google_photos),
            summary = stringResource(R.string.unlimited_backup),
            icon = Icons.Default.Image,
            defaultValue = true,
            position = PreferencePosition.Single,
        )

        if (activeConfigFile != null) {
            fun flagValue(key: String): Boolean =
                isTrue(activeConfigFile.data[key] ?: DEFAULT_SPOOF_FLAGS[key] ?: "false")

            Spacer(modifier = Modifier.height(16.dp))

            PreferenceGroup(
                title = stringResource(R.string.pif_flags_title),
                collapsible = true,
                initiallyExpanded = false,
            ) {
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pif_flag_spoof_build_title),
                        summary = stringResource(R.string.pif_flag_spoof_build_summary),
                        checked = flagValue("spoofBuild"),
                        onCheckedChange = { updateConfigFlag("spoofBuild", it.toString()) },
                    )
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pif_flag_spoof_props_title),
                        summary = stringResource(R.string.pif_flag_spoof_props_summary),
                        checked = flagValue("spoofProps"),
                        onCheckedChange = { updateConfigFlag("spoofProps", it.toString()) },
                    )
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pif_flag_spoof_provider_title),
                        summary = stringResource(R.string.pif_flag_spoof_provider_summary),
                        checked = flagValue("spoofProvider"),
                        onCheckedChange = { updateConfigFlag("spoofProvider", it.toString()) },
                    )
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pif_flag_spoof_signature_title),
                        summary = stringResource(R.string.pif_flag_spoof_signature_summary),
                        checked = flagValue("spoofSignature"),
                        onCheckedChange = { updateConfigFlag("spoofSignature", it.toString()) },
                    )
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pif_flag_spoof_vending_build_title),
                        summary = stringResource(R.string.pif_flag_spoof_vending_build_summary),
                        checked = flagValue(KEY_VENDING_BUILD),
                        onCheckedChange = { updateConfigFlag(KEY_VENDING_BUILD, it.toString()) },
                    )
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pif_flag_spoof_vending_sdk_title),
                        summary = stringResource(R.string.pif_flag_spoof_vending_sdk_summary),
                        checked = flagValue("spoofVendingSdk"),
                        enabled = !flagValue(KEY_VENDING_BUILD),
                        onCheckedChange = { updateConfigFlag("spoofVendingSdk", it.toString()) },
                    )
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pif_flag_debug_title),
                        summary = stringResource(R.string.pif_flag_debug_summary),
                        checked = flagValue("DEBUG"),
                        onCheckedChange = { updateConfigFlag("DEBUG", it.toString()) },
                    )
                }
                item {
                    val verboseOptions = listOf(
                        "0" to stringResource(R.string.pif_verbose_logs_off),
                        "1" to stringResource(R.string.pif_verbose_logs_basic),
                        "2" to stringResource(R.string.pif_verbose_logs_detailed),
                        "3" to stringResource(R.string.pif_verbose_logs_full),
                    )
                    val storedVerbose = activeConfigFile.data[KEY_VERBOSE_LOGS] ?: DEFAULT_VERBOSE_LOGS
                    val verboseVal = if (verboseOptions.any { it.first == storedVerbose }) storedVerbose else DEFAULT_VERBOSE_LOGS
                    ListPreference(
                        title = stringResource(R.string.pif_flag_verbose_logs_title),
                        options = verboseOptions,
                        value = verboseVal,
                        onValueChange = { updateConfigFlag(KEY_VERBOSE_LOGS, it) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            PreferenceGroup(
                title = stringResource(R.string.active_config_title),
                collapsible = true,
                initiallyExpanded = false,
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = preferenceShape(LocalPreferencePosition.current),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeConfigFile.fileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                activeConfigFile.data["MODEL"]?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                describeBuildFreshnessLines(activeConfigFile.data).forEach { statusLine ->
                                    Text(
                                        text = statusLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeConfigFile.data.isNotEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = preferenceShape(LocalPreferencePosition.current),
                            color = MaterialTheme.colorScheme.surfaceBright,
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                val displayKeys = listOf(
                                    "MODEL", "SECURITY_PATCH", "RELEASE_DATE", "ESTIMATED_EXPIRY",
                                    "RELEASE_TRACK", "FINGERPRINT", "MANUFACTURER", "BRAND",
                                    "PRODUCT", "DEVICE", "DEVICE_INITIAL_SDK_INT",
                                )
                                displayKeys.forEach { key ->
                                    activeConfigFile.data[key]?.let { value ->
                                        ConfigValueRow(
                                            key = key,
                                            value = value,
                                            onClick = {
                                                editingFieldKey = key
                                                editingFieldValue = value
                                            }
                                        )
                                    }
                                }

                                val settingKeys = activeConfigFile.data.keys.filter {
                                    it.startsWith("spoof") || it == "DEBUG" || it == "verboseLogs"
                                }
                                if (settingKeys.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    settingKeys.forEach { key ->
                                        activeConfigFile.data[key]?.let { ConfigValueRow(key, it) }
                                    }
                                }
                            }
                        }
                    }
                }

            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun ConfigValueRow(key: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = key,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Icon(
                Icons.Default.Edit,
                contentDescription = stringResource(R.string.edit),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun parseBuildDateFromIdOrFingerprint(data: Map<String, String>): LocalDate? {
    val source = data["ID"] ?: data["FINGERPRINT"] ?: return null
    val m = Regex("""[A-Z0-9]+\.(\d{2})(\d{2})(\d{2})\.""").find(source) ?: return null
    return try {
        val year = 2000 + m.groupValues[1].toInt()
        val month = m.groupValues[2].toInt()
        val day = m.groupValues[3].toInt()
        LocalDate.of(year, month, day)
    } catch (_: Exception) {
        null
    }
}

private fun parseReleaseDate(data: Map<String, String>): LocalDate? {
    data["RELEASE_DATE"]?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
        try {
            return LocalDate.parse(raw)
        } catch (_: Exception) {
        }
    }
    return parseBuildDateFromIdOrFingerprint(data)
}

private fun describeBuildFreshnessLines(data: Map<String, String>): List<String> {
    val lines = mutableListOf<String>()
    val fp = data["FINGERPRINT"] ?: return lines
    val isCanary = fp.contains(":CANARY/", ignoreCase = true)
    val relDate = parseReleaseDate(data)
    if (relDate != null) {
        val ageDays = ChronoUnit.DAYS.between(relDate, LocalDate.now()).coerceAtLeast(0)
        if (isCanary) {
            val expDate = data["ESTIMATED_EXPIRY"]?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { null }
            } ?: relDate.plusDays(CANARY_EXPIRY_DAYS)
            val daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), expDate)
            if (daysLeft < 0) {
                lines.add("Released: $relDate · Expiry: $expDate (EXPIRED ${-daysLeft}d ago)")
            } else {
                lines.add("Released: $relDate · Est. Expiry: $expDate (~${daysLeft}d left)")
            }
        } else {
            lines.add("Released: $relDate (${ageDays}d old) · Beta/Stable (no 6-week Canary expiry)")
        }
    }
    data["SECURITY_PATCH"]?.trim()?.takeIf { it.isNotEmpty() }?.let { patch ->
        try {
            val patchDate = LocalDate.parse(patch)
            val patchAge = ChronoUnit.DAYS.between(patchDate, LocalDate.now()).coerceAtLeast(0)
            lines.add("Security Patch: $patch (${patchAge}d old)")
        } catch (_: Exception) {
        }
    }
    return lines
}

private sealed class PifFetchResult {
    data class Success(val model: String, val pifData: JSONObject) : PifFetchResult()
    data class Error(val message: String) : PifFetchResult()
}

private fun normalizePifPayload(raw: String): String {
    val trimmed = raw.trim()
    require(trimmed.isNotEmpty()) { "Config file is empty" }

    val json = if (trimmed.startsWith("{")) {
        JSONObject(trimmed)
    } else {
        JSONObject().apply {
            trimmed.lines().forEach { line ->
                val stripped = line.trim()
                if (stripped.isEmpty() || stripped.startsWith("#") || stripped.startsWith("//")) return@forEach
                val eq = stripped.indexOf('=')
                if (eq > 0) {
                    val key = stripped.substring(0, eq).trim()
                    val value = stripped.substring(eq + 1).trim().substringBefore('#').trim()
                    if (key.isNotEmpty()) put(key, value)
                }
            }
        }
    }

    require(json.length() > 0) { "Config file has no valid entries" }
    val fp = json.optString("FINGERPRINT", "").trim()
    if (fp.isNotEmpty()) {
        require(FINGERPRINT_FORMAT_REGEX.matches(fp)) {
            "Invalid FINGERPRINT format: $fp"
        }
    }
    return json.toString(2)
}

private fun parseDeviceTable(html: String): List<Triple<String, String, String>> {
    val devices = mutableListOf<Triple<String, String, String>>()
    val seen = mutableSetOf<String>()
    DEVICE_ROW_REGEX.findAll(html).forEach { match ->
        val device = match.groupValues[1]
        if (!seen.add(device)) return@forEach
        val model = match.groupValues[2].trim().ifEmpty { device }
        devices.add(Triple(model, "${device}_beta", device))
    }
    return devices
}

private fun extractFlashApiKey(html: String): String? {
    val clientConfig = Regex("""data-client-config="([^"]*)"""").find(html)?.groupValues?.get(1)
    return clientConfig?.let { API_KEY_REGEX.find(it)?.value }
        ?: API_KEY_REGEX.find(html)?.value
}

private data class CandidateBuild(
    val model: String,
    val product: String,
    val device: String,
    val id: String,
    val incremental: String,
    val release: String,
    val trackId: String,
    val trackName: String = "",
    val factoryImageUrl: String = "",
    val isCanary: Boolean,
    val isActive: Boolean,
    val explicitFingerprint: String? = null,
    val explicitSecurityPatch: String? = null
) {
    fun buildDate(): LocalDate? {
        val m = Regex("""[A-Z0-9]+\.(\d{2})(\d{2})(\d{2})\.""").find(id) ?: return null
        return try {
            LocalDate.of(
                2000 + m.groupValues[1].toInt(),
                m.groupValues[2].toInt(),
                m.groupValues[3].toInt()
            )
        } catch (_: Exception) {
            null
        }
    }

    fun isExpiredCanary(resolvedReleaseDate: LocalDate? = null): Boolean {
        if (!isCanary) return false
        val date = resolvedReleaseDate
            ?: fetchFactoryImageReleaseDate(factoryImageUrl)
            ?: buildDate()
            ?: return false
        return ChronoUnit.DAYS.between(date, LocalDate.now()) > CANARY_EXPIRY_DAYS
    }
}

private fun fetchFactoryImageReleaseDate(factoryImageUrl: String): LocalDate? {
    if (factoryImageUrl.isBlank()) return null
    var conn: HttpURLConnection? = null
    return try {
        conn = (URL(factoryImageUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        val lastMod = conn.getHeaderField("Last-Modified") ?: return null
        ZonedDateTime.parse(lastMod, DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDate()
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

private fun fetchDeviceBuilds(
    model: String,
    product: String,
    device: String,
    apiKey: String
): List<CandidateBuild> {
    return try {
        val buildsUrl = "$FLASH_API?product=$product&key=$apiKey"
        val buildsConn = URL(buildsUrl).openConnection().apply {
            setRequestProperty("Referer", FLASH_URL)
            setRequestProperty("X-Goog-Api-Key", apiKey)
            connectTimeout = 15000
            readTimeout = 15000
        }
        val buildsJson = buildsConn.getInputStream().use { it.readBytes().toString(StandardCharsets.UTF_8) }
        val root = JSONObject(buildsJson)
        val buildsArray = root.optJSONArray("flashstationBuild") ?: return emptyList()

        val result = mutableListOf<CandidateBuild>()
        for (i in buildsArray.length() - 1 downTo 0) {
            val b = buildsArray.optJSONObject(i) ?: continue
            val meta = b.optJSONObject("previewMetadata") ?: continue
            val rc = b.optString("releaseCandidateName")
            val bid = b.optString("buildId")
            if (rc.isEmpty() || bid.isEmpty()) continue

            val isCanary = meta.optBoolean("canary", false)
            val isActive = meta.optBoolean("active", true)
            val trackId = meta.optString("id")
            val trackName = meta.optString("releaseTrackName")
            val trackVerName = meta.optString("releaseTrackVersionName")
            val factoryUrl = b.optString("factoryImageDownloadUrl")
            val fullTrack = listOf(trackName, trackVerName).filter { it.isNotEmpty() }.joinToString(" · ")
            val release = if (isCanary) {
                "CANARY"
            } else if (rc.startsWith("DP2", ignoreCase = true) || trackId.startsWith("daifuku", ignoreCase = true)) {
                "DEV"
            } else {
                Regex("""Android\s+(\d+)""").find(trackName)?.groupValues?.get(1) ?: "17"
            }
            result.add(
                CandidateBuild(
                    model = model,
                    product = product,
                    device = device,
                    id = rc,
                    incremental = bid,
                    release = release,
                    trackId = trackId,
                    trackName = fullTrack.ifEmpty { trackId },
                    factoryImageUrl = factoryUrl,
                    isCanary = isCanary,
                    isActive = isActive
                )
            )
        }
        result
    } catch (e: Exception) {
        Log.w(TAG, "Failed to query FlashStation for $product: ${e.message}")
        emptyList()
    }
}

private fun fetchPartialOtaMetadata(otaUrl: String): Pair<String, String>? {
    var conn: HttpURLConnection? = null
    return try {
        conn = (URL(otaUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Range", "bytes=0-${OTA_HEADER_READ_BYTES - 1}")
        }
        val bytes = conn.inputStream.use { input ->
            val buf = ByteArray(OTA_HEADER_READ_BYTES)
            var total = 0
            while (total < buf.size) {
                val n = input.read(buf, total, buf.size - total)
                if (n <= 0) break
                total += n
            }
            buf.copyOf(total)
        }
        val text = String(bytes, StandardCharsets.ISO_8859_1)
        val fp = Regex("""(?m)^post-build=(.+)$""").find(text)?.groupValues?.get(1)?.trim()
            ?: return null
        val patch = Regex("""(?m)^(?:post-)?security-patch-level=(.+)$""")
            .find(text)?.groupValues?.get(1)?.trim()
            ?: return null
        if (FINGERPRINT_FORMAT_REGEX.matches(fp)) fp to patch else null
    } catch (e: Exception) {
        Log.w(TAG, "Failed to read OTA header from $otaUrl: ${e.message}")
        null
    } finally {
        conn?.disconnect()
    }
}

private fun selectBestBuildForDevices(
    candidates: List<Triple<String, String, String>>,
    apiKey: String,
    channel: PifChannel,
    otaUrlsByDevice: Map<String, String>
): CandidateBuild? {
    val ordered = if (candidates.size <= 1) candidates else candidates.shuffled()

    if (channel == PifChannel.BETA) {
        for ((model, product, device) in ordered) {
            val builds = fetchDeviceBuilds(model, product, device, apiKey)
            val flashBeta = builds.firstOrNull { !it.isCanary && it.isActive && it.release != "DEV" }
                ?: builds.firstOrNull { !it.isCanary && it.isActive }
            val otaBeta = otaUrlsByDevice[device]?.let { otaUrl ->
                fetchPartialOtaMetadata(otaUrl)?.let { (fp, patch) ->
                    val parts = fp.split("/", ":")
                    val release = parts.getOrNull(3) ?: "17"
                    val id = parts.getOrNull(4) ?: ""
                    val inc = parts.getOrNull(5) ?: ""
                    CandidateBuild(
                        model = model,
                        product = product,
                        device = device,
                        id = id,
                        incremental = inc,
                        release = release,
                        trackId = "beta-ota",
                        isCanary = false,
                        isActive = true,
                        explicitFingerprint = fp,
                        explicitSecurityPatch = patch
                    )
                }
            }
            if (flashBeta != null && otaBeta != null) {
                val flashInc = flashBeta.incremental.toLongOrNull() ?: 0L
                val otaInc = otaBeta.incremental.toLongOrNull() ?: 0L
                return if (flashInc >= otaInc) flashBeta else otaBeta
            }
            (flashBeta ?: otaBeta)?.let { return it }
        }
    }

    var fallbackFreshBeta: CandidateBuild? = null
    var fallbackExpiredCanary: CandidateBuild? = null
    var fallbackNewestCanary: CandidateBuild? = null

    for ((model, product, device) in ordered) {
        val builds = fetchDeviceBuilds(model, product, device, apiKey)
        if (builds.isEmpty()) continue

        val otaBeta = if (channel == PifChannel.AUTO) {
            otaUrlsByDevice[device]?.let { otaUrl ->
                fetchPartialOtaMetadata(otaUrl)?.let { (fp, patch) ->
                    val parts = fp.split("/", ":")
                    CandidateBuild(
                        model = model,
                        product = product,
                        device = device,
                        id = parts.getOrNull(4) ?: "",
                        incremental = parts.getOrNull(5) ?: "",
                        release = parts.getOrNull(3) ?: "17",
                        trackId = "beta-ota",
                        isCanary = false,
                        isActive = true,
                        explicitFingerprint = fp,
                        explicitSecurityPatch = patch
                    )
                }
            }
        } else null
        val flashBeta = builds.firstOrNull { !it.isCanary && it.isActive && it.release != "DEV" }
            ?: builds.firstOrNull { !it.isCanary && it.isActive }
        val newestBeta = if (flashBeta != null && otaBeta != null) {
            val flashInc = flashBeta.incremental.toLongOrNull() ?: 0L
            val otaInc = otaBeta.incremental.toLongOrNull() ?: 0L
            if (otaInc >= flashInc) otaBeta else flashBeta
        } else {
            otaBeta ?: flashBeta
        }

        val activeCanary = builds.firstOrNull { it.isCanary && it.isActive }
        if (activeCanary != null) {
            if (channel == PifChannel.CANARY) {
                return activeCanary
            }
            if (!activeCanary.isExpiredCanary()) {
                if (newestBeta != null) {
                    val betaInc = newestBeta.incremental.toLongOrNull() ?: 0L
                    val canaryInc = activeCanary.incremental.toLongOrNull() ?: 0L
                    if (betaInc > canaryInc) {
                        return newestBeta
                    }
                }
                return activeCanary
            }
            if (fallbackExpiredCanary == null) {
                fallbackExpiredCanary = activeCanary
            }
        }

        if (channel == PifChannel.AUTO && newestBeta != null && fallbackFreshBeta == null) {
            fallbackFreshBeta = newestBeta
        }

        if (channel == PifChannel.AUTO && fallbackFreshBeta == null) {
            otaUrlsByDevice[device]?.let { otaUrl ->
                fetchPartialOtaMetadata(otaUrl)?.let { (fp, patch) ->
                    val parts = fp.split("/", ":")
                    fallbackFreshBeta = CandidateBuild(
                        model = model,
                        product = product,
                        device = device,
                        id = parts.getOrNull(4) ?: "",
                        incremental = parts.getOrNull(5) ?: "",
                        release = parts.getOrNull(3) ?: "17",
                        trackId = "beta-ota",
                        isCanary = false,
                        isActive = true,
                        explicitFingerprint = fp,
                        explicitSecurityPatch = patch
                    )
                }
            }
            if (fallbackFreshBeta == null) {
                fallbackFreshBeta = builds.firstOrNull { !it.isCanary && it.isActive }
            }
        }

        builds.firstOrNull { it.isCanary }?.let { candidate ->
            val currentBest = fallbackNewestCanary?.incremental?.toLongOrNull() ?: -1L
            val nextVal = candidate.incremental.toLongOrNull() ?: 0L
            if (nextVal > currentBest) {
                fallbackNewestCanary = candidate
            }
        }

        if (fallbackFreshBeta == null) {
            fallbackFreshBeta = builds.firstOrNull { it.isActive }
        }
    }

    return if (channel == PifChannel.CANARY) {
        fallbackExpiredCanary ?: fallbackNewestCanary ?: fallbackFreshBeta
    } else {
        fallbackFreshBeta ?: fallbackExpiredCanary ?: fallbackNewestCanary
    }
}

private fun derivePatchMonth(build: CandidateBuild): String? {
    Regex("""canary-(\d{4})(\d{2})""").find(build.trackId)?.let { m ->
        return "${m.groupValues[1]}-${m.groupValues[2]}"
    }
    Regex("""\.(\d{2})(\d{2})\d{2}\.""").find(build.id)?.let { m ->
        return "20${m.groupValues[1]}-${m.groupValues[2]}"
    }
    return null
}

private fun resolveInitialSdkForDevice(device: String, model: String = ""): String = when (device) {
    "oriole", "raven" -> "31"
    "bluejay" -> "32"
    "panther", "cheetah", "lynx", "felix", "tangorpro" -> "33"
    "shiba", "husky", "akita", "tokay", "caiman", "komodo", "comet" -> "34"
    "tegu", "stallion" -> "35"
    "frankel", "blazer", "mustang", "rango" -> "36"
    "cubs", "grizzly", "kodiak", "yogi", "formosan" -> "37"
    "galago", "sasquatch", "silverback", "capuchin" -> "38"
    else -> {
        val gen = Regex("""Pixel\s+(\d+)""").find(model)?.groupValues?.get(1)?.toIntOrNull()
        if (gen != null && gen >= 10) (26 + gen).toString() else "32"
    }
}

private fun parseFlashStationDeviceCatalog(flashHtml: String): List<Triple<String, String, String>> {
    return try {
        val jsUrl = Regex("""src="(https://www\.gstatic\.com/_/flashstation/_/js/[^"]+)"""")
            .find(flashHtml)?.groupValues?.get(1) ?: return emptyList()
        val js = URL(jsUrl).readText(StandardCharsets.UTF_8)
        val result = mutableListOf<Triple<String, String, String>>()
        val seen = mutableSetOf<String>()
        Regex("""displayName:"(Pixel[^"]+)"[^}]{0,300}?la:"([a-z0-9_]+)"""")
            .findAll(js)
            .forEach { m ->
                val device = m.groupValues[2].trim()
                if (device.isEmpty() || !seen.add(device)) return@forEach
                val rawModel = m.groupValues[1].replace(Regex("""\s*\([^)]*\)\s*$"""), "").trim()
                val model = DEVICE_MODEL_MAP[device] ?: rawModel.ifEmpty { device }
                result.add(Triple(model, "${device}_beta", device))
            }
        result
    } catch (_: Exception) {
        emptyList()
    }
}

private fun fetchPifFromGoogle(
    selectedSeries: PixelSeries = PixelSeries.ALL,
    selectedChannel: PifChannel = PifChannel.AUTO,
    specificDevice: String = ""
): PifFetchResult {
    return try {
        Log.d(TAG, "Fetching Pixel PIF metadata (series=${selectedSeries.id}, device=$specificDevice, channel=${selectedChannel.id})...")
        val flashHtml = URL(FLASH_URL).readText(StandardCharsets.UTF_8)
        val apiKey = extractFlashApiKey(flashHtml)
            ?: return PifFetchResult.Error("Failed to extract Flash Tool API key")

        val discoveredByDevice = LinkedHashMap<String, Triple<String, String, String>>()
        val otaUrlsByDevice = LinkedHashMap<String, String>()
        try {
            val versionsHtml = URL("$GOOGLE_URL/about/versions").readText(StandardCharsets.UTF_8)
            val knownVersions = VERSIONS_REGEX.findAll(versionsHtml)
                .map { it.groupValues[1].toInt() }
                .toSet()
                .sortedDescending()
            val maxVersion = knownVersions.firstOrNull()
            val versions = if (maxVersion != null) listOf(maxVersion + 1) + knownVersions else emptyList()

            var firstHitVersion = -1
            for (version in versions) {
                if (firstHitVersion > 0 && version < firstHitVersion - 1) break
                try {
                    val latestHtml = URL("$GOOGLE_URL/about/versions/$version").readText(StandardCharsets.UTF_8)
                    val pages = Regex(
                        """href="(/about/versions/$version(?:/qpr(\d+))?/download(?:-ota)?)""""
                    ).findAll(latestHtml)
                        .map { it.groupValues[1] to (it.groupValues[2].toIntOrNull() ?: 0) }
                        .toList()
                    if (pages.isEmpty()) continue

                    val linkedQprs = pages.map { it.second }.toSet()
                    val probedQprs = (linkedQprs + listOf(4, 3, 2, 1, 0)).distinct().sortedDescending()
                    for (qpr in probedQprs) {
                        val linkedPaths = pages.filter { it.second == qpr }.map { it.first }
                        val defaultPaths = if (qpr > 0) {
                            listOf("/about/versions/$version/qpr$qpr/download-ota", "/about/versions/$version/qpr$qpr/download")
                        } else {
                            listOf("/about/versions/$version/download-ota", "/about/versions/$version/download")
                        }
                        val qprPages = (linkedPaths + defaultPaths).distinct()
                        for (path in qprPages) {
                            try {
                                val html = URL("$GOOGLE_URL$path").readText(StandardCharsets.UTF_8)
                                parseDeviceTable(html).forEach { triple ->
                                    discoveredByDevice.putIfAbsent(triple.third, triple)
                                }
                                BETA_OTA_LINK_REGEX.findAll(html).forEach { m ->
                                    otaUrlsByDevice.putIfAbsent(m.groupValues[2], m.groupValues[1])
                                }
                                if (firstHitVersion < 0 && discoveredByDevice.isNotEmpty()) {
                                    firstHitVersion = version
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                } catch (_: Exception) {
                    continue
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Version page scrape failed, using FlashStation/known Pixel catalog fallback: ${e.message}")
        }

        parseFlashStationDeviceCatalog(flashHtml).forEach { triple ->
            discoveredByDevice.putIfAbsent(triple.third, triple)
        }

        DEVICE_MODEL_MAP.forEach { (dev, model) ->
            discoveredByDevice.putIfAbsent(dev, Triple(model, "${dev}_beta", dev))
        }

        val primaryPool: List<Triple<String, String, String>> =
            if (specificDevice.isNotEmpty()) {
                listOfNotNull(discoveredByDevice[specificDevice])
            } else if (selectedSeries == PixelSeries.ALL) {
                discoveredByDevice.values.toList()
            } else {
                selectedSeries.devices.mapNotNull { discoveredByDevice[it] }
            }

        var chosenBuild = selectBestBuildForDevices(
            primaryPool, apiKey, selectedChannel, otaUrlsByDevice
        )

        if (chosenBuild == null && specificDevice.isEmpty() && selectedSeries != PixelSeries.ALL) {
            Log.w(TAG, "No builds found for series ${selectedSeries.id}, falling back to other Pixel series")
            val fallbackPool = discoveredByDevice.values.filter { it.third !in selectedSeries.devices }
            chosenBuild = selectBestBuildForDevices(
                fallbackPool, apiKey, selectedChannel, otaUrlsByDevice
            )
        }
        val build = chosenBuild
            ?: return PifFetchResult.Error("No active beta/canary build found")

        val fingerprint = build.explicitFingerprint
            ?: "google/${build.product}/${build.device}:${build.release}/${build.id}/${build.incremental}:user/release-keys"
        Log.d(TAG, "Selected: ${build.model} ($fingerprint)")

        val securityPatch = build.explicitSecurityPatch ?: run {
            val patchMonth = derivePatchMonth(build)
            if (patchMonth != null) {
                try {
                    val bulletinHtml = URL(PIXEL_BULLETIN_URL).readText(StandardCharsets.UTF_8)
                    Regex("""<td>($patchMonth-\d{2})</td>""").find(bulletinHtml)?.groupValues?.get(1)
                        ?: "$patchMonth-05"
                } catch (_: Exception) {
                    "$patchMonth-05"
                }
            } else {
                LocalDate.now().withDayOfMonth(5).format(DateTimeFormatter.ISO_LOCAL_DATE)
            }
        }

        val initialSdkInt = resolveInitialSdkForDevice(build.device, build.model)
        val releaseDate = fetchFactoryImageReleaseDate(build.factoryImageUrl) ?: build.buildDate()
        val expiryDate = if (build.isCanary && releaseDate != null) {
            releaseDate.plusDays(CANARY_EXPIRY_DAYS)
        } else {
            null
        }
        val trackSummary = build.trackName.ifEmpty {
            if (build.isCanary) "Android Canary (${build.trackId})" else "Android ${build.release} Beta (${build.trackId})"
        }

        val pifJson = JSONObject().apply {
            put("MANUFACTURER", "Google")
            put("BRAND", "google")
            put("MODEL", build.model)
            put("PRODUCT", build.product)
            put("DEVICE", build.device)
            put("FINGERPRINT", fingerprint)
            put("SECURITY_PATCH", securityPatch)
            put("DEVICE_INITIAL_SDK_INT", initialSdkInt)
            put("ro.board.first_api_level", "32")
            put("ro.product.first_api_level", initialSdkInt)
            releaseDate?.let { put("RELEASE_DATE", it.format(DateTimeFormatter.ISO_LOCAL_DATE)) }
            expiryDate?.let { put("ESTIMATED_EXPIRY", it.format(DateTimeFormatter.ISO_LOCAL_DATE)) }
            if (trackSummary.isNotEmpty()) put("RELEASE_TRACK", trackSummary)
        }

        PifFetchResult.Success("${build.model} (${build.id})", pifJson)
    } catch (e: Exception) {
        Log.e(TAG, "PIF fetch failed", e)
        PifFetchResult.Error("Failed to fetch PIF: ${e.message}")
    }
}
