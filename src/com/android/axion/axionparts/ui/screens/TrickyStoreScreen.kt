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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.android.axion.axionparts.ui.screens

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.security.trickystore.KeyBoxManager
import android.security.trickystore.TrickyStoreService
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.android.axion.axionparts.R
import com.android.axion.compose.applist.AppFilter
import com.android.axion.compose.applist.rememberAppList
import com.android.axion.compose.preferences.*
import android.provider.Settings
import android.util.Base64
import com.android.axion.compose.scaffold.AxionScaffold
import com.android.axion.compose.sheet.BottomSheetDialog
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val KEYBOX_KEY = "spoof_trickystore_keybox"
private const val TARGET_KEY = "spoof_trickystore_target"
private const val VENDING_PACKAGE = "com.android.vending"
private const val MAX_IMPORT_BYTES = 256 * 1024
private const val GOOGLE_STATUS_URL = "https://android.googleapis.com/attestation/status?encrypted=0"

private val PACKAGE_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$""")
private val VALID_TARGET_MODES = setOf("AUTO", "LEAF_HACK", "GENERATE", "SKIP")
private val CERT_PEM_REGEX = Regex("""-----BEGIN CERTIFICATE-----([\s\S]+?)-----END CERTIFICATE-----""")
private val DEFAULT_TARGET_MAP: Map<String, TargetMode> by lazy {
    parseTargetList(TrickyStoreService.DEFAULT_TARGET_LIST)
}

private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
    if (pkg == "android") return true
    return try {
        pm.getApplicationInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}

private fun installedTargets(pm: PackageManager, targets: Map<String, TargetMode>): Map<String, TargetMode> =
    targets.filterKeys { isPackageInstalled(pm, it) }

private fun parseTargetList(list: String?): Map<String, TargetMode> {
    val result = LinkedHashMap<String, TargetMode>()
    if (list.isNullOrEmpty()) return result
    val trimmed = list.trim()
    if (trimmed.startsWith("[")) {
        try {
            val array = JSONArray(trimmed)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val pkg = obj.optString("package").trim()
                if (pkg.isEmpty()) continue
                when (obj.optString("mode", "AUTO").uppercase()) {
                    "LEAF_HACK" -> result[pkg] = TargetMode.LEAF_HACK
                    "GENERATE" -> result[pkg] = TargetMode.CERT_GEN
                    "SKIP" -> result[pkg] = TargetMode.SKIP
                    else -> result[pkg] = TargetMode.AUTO
                }
            }
            return result
        } catch (_: Exception) {
        }
    }
    trimmed.lines().forEach { raw ->
        val t = raw.trim()
        if (t.isEmpty() || t.startsWith("#")) return@forEach
        when {
            t.endsWith("?") -> result[t.dropLast(1).trim()] = TargetMode.LEAF_HACK
            t.endsWith("!") -> result[t.dropLast(1).trim()] = TargetMode.CERT_GEN
            t.endsWith("-") -> result[t.dropLast(1).trim()] = TargetMode.SKIP
            else -> result[t] = TargetMode.AUTO
        }
    }
    return result
}

private fun validateTargetListPayload(raw: String): String {
    val text = raw.trim()
    require(text.isNotEmpty()) { "Target list is empty" }
    if (text.startsWith("[")) {
        val array = JSONArray(text)
        require(array.length() > 0) { "Target list is empty" }
        for (i in 0 until array.length()) {
            val obj = array.get(i) as JSONObject
            val pkg = obj.getString("package")
            require(PACKAGE_REGEX.matches(pkg)) { pkg }
            obj.optString("mode").takeIf { it.isNotEmpty() }?.let { mode ->
                require(mode.uppercase() in VALID_TARGET_MODES) { "mode: $mode" }
            }
        }
        return text
    }
    val parsed = parseTargetList(text)
    require(parsed.isNotEmpty()) { "Target list has no valid packages" }
    parsed.keys.forEach { pkg ->
        require(pkg == "android" || PACKAGE_REGEX.matches(pkg)) { pkg }
    }
    return text
}

private data class KeyboxSummary(
    val algorithms: List<String>,
    val certCount: Int,
    val earliestExpiry: String?,
    val serials: List<String>
)

private fun summarizeKeybox(xml: String?): KeyboxSummary? {
    if (xml.isNullOrBlank()) return null
    return try {
        val factory = CertificateFactory.getInstance("X.509")
        val algos = LinkedHashSet<String>()
        val serials = ArrayList<String>()
        var certCount = 0
        var minNotAfter: java.util.Date? = null
        CERT_PEM_REGEX.findAll(xml).forEach { match ->
            val der = Base64.decode(match.groupValues[1].replace(Regex("\\s"), ""), Base64.DEFAULT)
            val cert = factory.generateCertificate(ByteArrayInputStream(der)) as X509Certificate
            certCount++
            algos.add(cert.publicKey.algorithm.uppercase(Locale.US))
            serials.add(cert.serialNumber.toString(16).lowercase(Locale.US))
            serials.add(cert.serialNumber.toString())
            val na = cert.notAfter
            if (na != null && (minNotAfter == null || na.before(minNotAfter))) {
                minNotAfter = na
            }
        }
        if (certCount == 0) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        KeyboxSummary(
            algorithms = algos.toList(),
            certCount = certCount,
            earliestExpiry = minNotAfter?.let { fmt.format(it) },
            serials = serials
        )
    } catch (_: Exception) {
        null
    }
}

private fun decodeKeyboxPayload(bytes: ByteArray): String? {
    if (bytes.isEmpty() || bytes.size > MAX_IMPORT_BYTES) return null
    val text = bytes.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF").trim()
    if (text.isEmpty()) return null
    if (text.startsWith("<")) return text
    return try {
        val decoded = Base64.decode(text, Base64.DEFAULT)
            .toString(StandardCharsets.UTF_8)
            .removePrefix("\uFEFF")
            .trim()
        if (decoded.startsWith("<")) decoded else null
    } catch (_: Exception) {
        null
    }
}

enum class TargetMode(val symbol: String) {
    AUTO(""),
    LEAF_HACK("?"),
    CERT_GEN("!"),
    SKIP("-"),
}
data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    var targetMode: TargetMode = TargetMode.AUTO,
    var isInTarget: Boolean = false,
)

@Composable
fun TrickyStoreScreen(onBackClick: (() -> Unit)? = null, showTopBar: Boolean = true) {
    if (showTopBar) {
        AxionScaffold(
            title = stringResource(R.string.trickystore),
            onBackClick = { onBackClick?.invoke() },
        ) { innerPadding ->
            TrickyStoreContent(modifier = Modifier.padding(innerPadding))
        }
    } else {
        TrickyStoreContent(modifier = Modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrickyStoreContent(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var keyboxExists by remember { mutableStateOf(false) }
    var keyboxXml by remember { mutableStateOf<String?>(null) }
    var keyboxSummary by remember { mutableStateOf<KeyboxSummary?>(null) }
    var revocationStatus by remember { mutableStateOf<String?>(null) }
    var isCheckingRevocation by remember { mutableStateOf(false) }
    var targetExists by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var targetAppCount by remember { mutableStateOf(0) }

    fun refreshStatus() {
        val rawKeybox = Settings.Secure.getString(context.contentResolver, KEYBOX_KEY)
        keyboxExists = !rawKeybox.isNullOrEmpty()
        keyboxXml = rawKeybox?.let { decodeKeyboxPayload(it.toByteArray(StandardCharsets.UTF_8)) }
        keyboxSummary = summarizeKeybox(keyboxXml)
        val targetContent = Settings.Secure.getString(context.contentResolver, TARGET_KEY)
        val parsedTargets = parseTargetList(targetContent)
        targetExists = parsedTargets.isNotEmpty()
        targetAppCount = installedTargets(context.packageManager, parsedTargets).size
    }

    LaunchedEffect(Unit) {
        refreshStatus()
    }

    val keyboxPicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { uri ->
                    try {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: ByteArray(0)
                        require(bytes.size <= MAX_IMPORT_BYTES) { "Keybox file exceeds 256 KB limit" }
                        val xml = decodeKeyboxPayload(bytes)
                            ?: throw IllegalArgumentException("File is not a valid XML keybox")
                        KeyBoxManager.validate(xml)?.let { problem ->
                            throw IllegalArgumentException(problem)
                        }
                        val encoded = Base64.encodeToString(xml.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                        Settings.Secure.putString(context.contentResolver, KEYBOX_KEY, encoded)
                        revocationStatus = null

                        val am =
                            context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                        am.forceStopPackage(VENDING_PACKAGE)

                        Toast.makeText(
                                context,
                                context.getString(R.string.keybox_imported_success),
                                Toast.LENGTH_SHORT,
                            )
                            .show()
                        refreshStatus()
                    } catch (e: Exception) {
                        Log.e("TrickyStore", "Failed to import keybox: ${e.message}")
                        Toast.makeText(
                                context,
                                context.getString(R.string.keybox_import_failed, e.message),
                                Toast.LENGTH_LONG,
                            )
                            .show()
                    }
                }
            }
        }

    val keyboxExporter =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/xml")
        ) { uri ->
            if (uri != null) {
                try {
                    val xml = keyboxXml ?: throw IllegalStateException("No keybox loaded")
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(xml.toByteArray(StandardCharsets.UTF_8))
                    }
                    Toast.makeText(context, "Keybox exported", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

    val targetPicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { uri ->
                    try {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            input.readBytes()
                        } ?: ByteArray(0)
                        require(bytes.size <= MAX_IMPORT_BYTES) { "Target list exceeds 256 KB limit" }
                        val text = bytes.toString(StandardCharsets.UTF_8)
                        val validated = validateTargetListPayload(text)
                        Settings.Secure.putString(context.contentResolver, TARGET_KEY, validated)

                        Toast.makeText(
                                context,
                                context.getString(R.string.target_list_imported),
                                Toast.LENGTH_SHORT,
                            )
                            .show()
                        refreshStatus()
                    } catch (e: Exception) {
                        Toast.makeText(
                                context,
                                context.getString(R.string.target_list_import_failed, e.message),
                                Toast.LENGTH_LONG,
                            )
                            .show()
                    }
                }
            }
        }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_keybox_title)) },
            text = { Text(stringResource(R.string.delete_keybox_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        try {
                            Settings.Secure.putString(context.contentResolver, KEYBOX_KEY, null)
                            Toast.makeText(
                                    context,
                                    context.getString(R.string.keybox_deleted),
                                    Toast.LENGTH_SHORT,
                                )
                                .show()
                            refreshStatus()
                        } catch (e: Exception) {
                            Toast.makeText(
                                    context,
                                    context.getString(R.string.keybox_delete_failed, e.message),
                                    Toast.LENGTH_LONG,
                                )
                                .show()
                        }
                        showDeleteDialog = false
                    }
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showAppPicker) {
        AppPickerBottomSheet(
            onDismiss = {
                showAppPicker = false
                refreshStatus()
            }
        )
    }

    Column(
        modifier =
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        SettingsSection(
            title = stringResource(R.string.keybox_management),
            icon = Icons.Default.Key,
        ) {
            val kbSummaryText = if (keyboxExists) {
                val info = keyboxSummary?.let { s ->
                    val algos = s.algorithms.joinToString("+")
                    val exp = s.earliestExpiry?.let { " · exp $it" } ?: ""
                    "$algos (${s.certCount} certs$exp)"
                } ?: stringResource(R.string.keybox_installed)
                val rev = revocationStatus?.let { " · $it" } ?: ""
                info + rev
            } else {
                stringResource(R.string.no_keybox_found)
            }

            ClickablePreference(
                title = stringResource(R.string.import_keybox),
                summary = kbSummaryText,
                icon = Icons.Default.Upload,
                position = PreferencePosition.Top,
                onClick = {
                    val intent =
                        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                    keyboxPicker.launch(intent)
                },
            )

            ClickablePreference(
                title = "Check Revocation Status",
                summary = if (isCheckingRevocation) "Querying Google revocation list…"
                else (revocationStatus ?: "Verify certificate serials against Google CRL"),
                icon = Icons.Default.Refresh,
                enabled = keyboxExists && !isCheckingRevocation,
                position = PreferencePosition.Middle,
                onClick = {
                    val serials = keyboxSummary?.serials.orEmpty()
                    if (serials.isEmpty()) return@ClickablePreference
                    scope.launch {
                        isCheckingRevocation = true
                        try {
                            val status = withContext(Dispatchers.IO) {
                                checkGoogleRevocationList(serials)
                            }
                            revocationStatus = status
                        } finally {
                            isCheckingRevocation = false
                        }
                    }
                },
            )

            ClickablePreference(
                title = "Export Keybox",
                summary = "Save active keybox as XML",
                icon = Icons.Default.Key,
                enabled = keyboxExists && keyboxXml != null,
                position = PreferencePosition.Middle,
                onClick = { keyboxExporter.launch("keybox.xml") },
            )

            ClickablePreference(
                title = stringResource(R.string.delete_keybox),
                summary = stringResource(R.string.remove_keybox_file),
                icon = Icons.Default.Delete,
                enabled = keyboxExists,
                position = PreferencePosition.Bottom,
                onClick = { showDeleteDialog = true },
            )
        }

        SettingsSection(
            title = stringResource(R.string.target_configuration),
            icon = Icons.Default.Security,
        ) {
            ClickablePreference(
                title = stringResource(R.string.manage_target_apps),
                summary =
                    if (targetAppCount > 0)
                        stringResource(R.string.target_apps_configured, targetAppCount)
                    else stringResource(R.string.no_apps_configured),
                icon = Icons.Default.Add,
                position = PreferencePosition.Top,
                onClick = { showAppPicker = true },
            )

            ClickablePreference(
                title = stringResource(R.string.import_target_list),
                summary = stringResource(R.string.import_from_file),
                icon = Icons.Default.Upload,
                position = PreferencePosition.Bottom,
                onClick = {
                    val intent =
                        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "text/*"
                        }
                    targetPicker.launch(intent)
                },
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerBottomSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var showSystemApps by remember { mutableStateOf(false) }
    var hiddenTargets by remember { mutableStateOf<Map<String, TargetMode>>(emptyMap()) }
    var hiddenInstalledCount by remember { mutableStateOf(0) }
    val allApps = remember { mutableStateListOf<AppEntry>() }
    val sdkApps = rememberAppList(AppFilter.ALL, AppFilter.NO_OVERLAYS)

    fun saveTargetFile(extraHidden: Map<String, TargetMode> = hiddenTargets) {
        try {
            val visibleLines =
                allApps
                    .filter { it.isInTarget }
                    .map { app -> app.packageName + app.targetMode.symbol }
            val hiddenLines =
                extraHidden.map { (pkg, mode) -> pkg + mode.symbol }

            Settings.Secure.putString(
                context.contentResolver,
                TARGET_KEY,
                (visibleLines + hiddenLines).joinToString("\n")
            )
        } catch (e: Exception) {
            Log.e("TrickyStore", "Failed to save target list: ${e.message}")
        }
    }

    LaunchedEffect(sdkApps.value, showSystemApps) {
        val sourceApps = sdkApps.value
        if (sourceApps.isEmpty()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val targetMap = parseTargetList(
                Settings.Secure.getString(context.contentResolver, TARGET_KEY)
            )
            val installedApps = sourceApps
                .filter { it.packageName !in TrickyStoreService.XPOSED_PACKAGES }
                .map { entry ->
                    AppEntry(
                        packageName = entry.packageName,
                        label = entry.label,
                        icon = entry.icon,
                        targetMode = targetMap[entry.packageName] ?: TargetMode.AUTO,
                        isInTarget = targetMap.containsKey(entry.packageName),
                    ) to entry.isSystem
                }
                .sortedWith(compareBy({ !(it.first.isInTarget) }, { it.first.label.lowercase() }))
            val visibleList = installedApps
                .filter { !it.second || showSystemApps || it.first.isInTarget }
                .map { it.first }
            val visiblePkgs = visibleList.map { it.packageName }.toSet()
            val hiddenMap = targetMap.filterKeys { it !in visiblePkgs }
            val hiddenInst = installedTargets(context.packageManager, hiddenMap).size
            withContext(Dispatchers.Main) {
                hiddenTargets = hiddenMap
                hiddenInstalledCount = hiddenInst
                allApps.clear()
                allApps.addAll(visibleList)
                isLoading = false
            }
        }
    }

    val filteredApps =
        remember(searchQuery, allApps.toList()) {
            val query = searchQuery.lowercase()
            allApps.filter { app ->
                query.isEmpty() ||
                    app.label.lowercase().contains(query) ||
                    app.packageName.lowercase().contains(query)
            }
        }

    BottomSheetDialog(
        onDismiss = {
            saveTargetFile()
            onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.select_target_apps),
                style = MaterialTheme.typography.headlineSmall,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.choose_apps_for_attestation),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_apps)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showSystemApps,
                        onClick = {
                            showSystemApps = !showSystemApps
                        },
                        label = { Text(stringResource(R.string.show_system_apps)) },
                        leadingIcon =
                            if (showSystemApps) {
                                {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else null,
                    )

                    FilterChip(
                        selected = false,
                        onClick = {
                            val defaults = DEFAULT_TARGET_MAP
                            for (i in allApps.indices) {
                                val pkg = allApps[i].packageName
                                val defMode = defaults[pkg]
                                allApps[i] = allApps[i].copy(
                                    isInTarget = defMode != null,
                                    targetMode = defMode ?: TargetMode.AUTO,
                                )
                            }
                            val visiblePkgs = allApps.map { it.packageName }.toSet()
                            val newHidden = defaults.filterKeys { it !in visiblePkgs }
                            hiddenTargets = newHidden
                            hiddenInstalledCount =
                                installedTargets(context.packageManager, newHidden).size
                            saveTargetFile(newHidden)
                        },
                        label = { Text(stringResource(R.string.auto_select)) },
                    )
                }

                Text(
                    text = stringResource(
                        R.string.selected_count,
                        allApps.count { it.isInTarget } + hiddenInstalledCount
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(300.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(400.dp)) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        AppListItem(
                            app = app,
                            onToggle = {
                                val index =
                                    allApps.indexOfFirst { it.packageName == app.packageName }
                                if (index >= 0) {
                                    allApps[index] =
                                        allApps[index].copy(isInTarget = !allApps[index].isInTarget)
                                    saveTargetFile()
                                }
                            },
                            onModeChange = { mode ->
                                val index =
                                    allApps.indexOfFirst { it.packageName == app.packageName }
                                if (index >= 0) {
                                    allApps[index] = allApps[index].copy(targetMode = mode)
                                    saveTargetFile()
                                }
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppListItem(app: AppEntry, onToggle: () -> Unit, onModeChange: (TargetMode) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color =
            if (app.isInTarget) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onToggle() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon.toBitmap(48, 48).asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier.size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = app.label.firstOrNull()?.toString() ?: "?",
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier =
                        Modifier.size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (app.isInTarget) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (app.isInTarget) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            if (app.isInTarget) {
                Spacer(modifier = Modifier.height(8.dp))

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TargetMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = app.targetMode == mode,
                            onClick = { onModeChange(mode) },
                            shape =
                                SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = TargetMode.entries.size,
                                ),
                            label = {
                                Text(
                                    text =
                                        when (mode) {
                                            TargetMode.AUTO ->
                                                stringResource(R.string.target_mode_auto)
                                            TargetMode.LEAF_HACK ->
                                                stringResource(R.string.target_mode_leaf_hack)
                                            TargetMode.CERT_GEN ->
                                                stringResource(R.string.target_mode_cert_gen)
                                            TargetMode.SKIP ->
                                                "Skip -"
                                        },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun checkGoogleRevocationList(serials: List<String>): String {
    var conn: HttpURLConnection? = null
    return try {
        conn = (URL(GOOGLE_STATUS_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            useCaches = false
        }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) {
            return "CRL HTTP ${conn.responseCode}"
        }
        val body = conn.inputStream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
        val entries = JSONObject(body).optJSONObject("entries")
            ?: return "Invalid CRL response"
        for (serial in serials) {
            val entry = entries.optJSONObject(serial) ?: continue
            val status = entry.optString("status", "REVOKED").uppercase(Locale.US)
            val reason = entry.optString("reason", "")
            return if (reason.isNotEmpty()) "$status ($reason)" else status
        }
        "Valid (unrevoked)"
    } catch (e: Exception) {
        "CRL check failed: ${e.message}"
    } finally {
        conn?.disconnect()
    }
}
