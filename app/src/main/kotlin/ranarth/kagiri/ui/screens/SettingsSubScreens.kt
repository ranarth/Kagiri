package ranarth.kagiri.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.auth.TrackerAuthClient
import ranarth.kagiri.auth.TrackerAuthStore
import ranarth.kagiri.auth.TrackerId
import ranarth.kagiri.auth.TrackerOAuth
import ranarth.kagiri.auth.TrackerSyncModes
import ranarth.kagiri.auth.authMetadata
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.TranslationLimitTemplate
import ranarth.kagiri.core.TranslationLimits
import ranarth.kagiri.core.TranslationLimitsStore
import ranarth.kagiri.core.TranslationProviderIds
import ranarth.kagiri.core.TranslationProviderOptions
import ranarth.kagiri.core.normalizeTranslationFallbackProvider
import ranarth.kagiri.core.normalizeTranslationProvider
import ranarth.kagiri.core.translationPromptRowLabel
import ranarth.kagiri.models.ModelInstallState
import ranarth.kagiri.models.ModelManager
import ranarth.kagiri.models.ModelManifest
import ranarth.kagiri.models.ModelPackageStatus
import ranarth.kagiri.network.DohProvider
import ranarth.kagiri.network.KagiriHttpClient
import ranarth.kagiri.network.DohValidationResult
import ranarth.kagiri.network.DohValidator
import ranarth.kagiri.ui.DownloadItemUi
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.components.KagiriBlurSource
import ranarth.kagiri.ui.components.KagiriGlassDialogOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.OcrFlagChip
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.KagiriColors
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors

@Composable
private fun SubScreenHeader(title: String, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = KagiriDimens.PageMargin, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.glassSurface)
                .border(0.75.dp, colors.glassBorder, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(KagiriIcons.ArrowBack, contentDescription = "Back", tint = colors.onSurface, modifier = Modifier.size(20.dp))
        }
        Text(title, color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun NetworkSettingsScreen(settingsStore: KagiriSettingsStore, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    var selectedProvider by remember { mutableStateOf(settingsStore.dohProvider) }
    var customUrl by remember { mutableStateOf(settingsStore.customDohUrl) }
    var userAgent by remember { mutableStateOf(settingsStore.scraperUserAgent) }
    var timeoutSeconds by remember { mutableIntStateOf(settingsStore.requestTimeoutSeconds) }
    var autoRetry by remember { mutableStateOf(settingsStore.autoRetry) }
    var downloadDelayMs by remember { mutableIntStateOf(settingsStore.downloadDelayMs) }
    var cloudflareBypass by remember { mutableStateOf(settingsStore.cloudflareBypass) }
    var coverBackfill by remember { mutableStateOf(settingsStore.coverBackfill) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Network", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("Requests", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("How the app introduces itself to sites", color = colors.onSurfaceVariant, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Cloudflare bypass", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text("Solve Cloudflare challenges automatically", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(checked = cloudflareBypass, onCheckedChange = { cloudflareBypass = it; settingsStore.cloudflareBypass = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Catalogue cover backfill", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text("Load missing covers with one extra request per book", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(checked = coverBackfill, onCheckedChange = { coverBackfill = it; settingsStore.coverBackfill = it })
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Scraper User-Agent", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("Empty = the built-in browser identity.", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            OutlinedTextField(
                                value = userAgent,
                                onValueChange = { userAgent = it; settingsStore.scraperUserAgent = it },
                                placeholder = { Text("Default browser identity", color = colors.onSurfaceVariant) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.cyan,
                                    unfocusedBorderColor = colors.glassBorder,
                                    focusedTextColor = colors.onSurface,
                                    unfocusedTextColor = colors.onSurface,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Request timeout", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15, 30, 60).forEach { seconds ->
                                    FilterPill(
                                        label = "${seconds}s",
                                        selected = timeoutSeconds == seconds,
                                        onClick = { timeoutSeconds = seconds; settingsStore.requestTimeoutSeconds = seconds },
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto retry", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text("Retry failed requests automatically", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(
                                checked = autoRetry,
                                onCheckedChange = { autoRetry = it; settingsStore.autoRetry = it },
                            )
                        }
                    }
                }
            }

            item {
                Text("DNS Over HTTPS", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DohProvider.entries.forEach { provider ->
                            val selected = provider == selectedProvider
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) colors.secondaryContainer.copy(alpha = 0.65f) else Color.Transparent,
                                    )
                                    .border(
                                        0.75.dp,
                                        if (selected) colors.activeBorder else colors.glassBorder,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        selectedProvider = provider
                                        if (provider != DohProvider.CUSTOM) settingsStore.dohProvider = provider
                                        statusMessage = null
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(provider.displayName, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                if (selected) {
                                    Icon(KagiriIcons.Check, contentDescription = "Selected", tint = colors.cyan, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (selectedProvider == DohProvider.CUSTOM) {
                            OutlinedTextField(
                                value = customUrl,
                                onValueChange = { customUrl = it; statusMessage = null },
                                placeholder = { Text("https://dns.example.com/dns-query", color = colors.onSurfaceVariant) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.cyan,
                                    unfocusedBorderColor = colors.glassBorder,
                                    focusedTextColor = colors.onSurface,
                                    unfocusedTextColor = colors.onSurface,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            KagiriPrimaryButton(
                                text = "Apply",
                                onClick = {
                                    when (DohValidator.validateCustomUrl(customUrl)) {
                                        is DohValidationResult.Valid -> {
                                            settingsStore.customDohUrl = customUrl.trim()
                                            settingsStore.dohProvider = DohProvider.CUSTOM
                                            isError = false
                                            statusMessage = DohValidator.MESSAGE_APPLIED
                                        }
                                        is DohValidationResult.Invalid -> {
                                            isError = true
                                            statusMessage = DohValidator.MESSAGE_INVALID
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (statusMessage != null) {
                            Text(
                                text = statusMessage.orEmpty(),
                                color = if (isError) colors.danger else colors.success,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            item {
                Text("Delays", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("Be polite to sources to avoid blocks", color = colors.onSurfaceVariant, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Download delay", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Between downloading chapters, to avoid rate limiting", color = colors.onSurfaceVariant, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 500, 1000, 2000).forEach { ms ->
                                FilterPill(
                                    label = "$ms ms",
                                    selected = downloadDelayMs == ms,
                                    onClick = { downloadDelayMs = ms; settingsStore.downloadDelayMs = ms },
                                )
                            }
                        }
                    }
                }
            }

            item {
                val context = LocalContext.current
                val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
                val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
                Text("Background work", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Disable battery optimization", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (ignoringBattery) "Battery optimization is off for Kagiri" else "Optimization is on: tap to turn it off",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                        }
                        if (!ignoringBattery) {
                            FilterPill(label = "Fix", selected = false, onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                            Uri.parse("package:" + context.packageName),
                                        ),
                                    )
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                    }
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun TranslationSettingsScreen(
    settingsStore: KagiriSettingsStore,
    onTestTranslate: suspend (String) -> Result<String>,
    onBack: () -> Unit,
    initialSection: String = "provider",
) {
    val colors = LocalKagiriColors.current
    val scope = rememberCoroutineScope()
    var activeTab by remember(initialSection) {
        mutableStateOf(
            when (initialSection) {
                "manga" -> "Manga"
                "prompt" -> "Setup"
                else -> "Provider & API"
            },
        )
    }
    val providers = TranslationProviderOptions.map { it.id to it.label }
    var selectedProvider by remember {
        mutableStateOf(normalizeTranslationProvider(settingsStore.translationProvider))
    }
    var sourceLang by remember {
        mutableStateOf(settingsStore.translationSourceLang.trim().ifBlank { "auto" })
    }
    var targetLang by remember {
        mutableStateOf(settingsStore.translationTargetLang.trim().ifBlank { "id" })
    }
    var apiKeys by remember(selectedProvider) {
        mutableStateOf(settingsStore.translationApiKeysFor(selectedProvider))
    }
    var showPairEditor by remember(initialSection) {
        mutableStateOf(initialSection == "language")
    }
    var pagesAhead by remember { mutableIntStateOf(settingsStore.pagesAhead) }
    var translationEnabled by remember { mutableStateOf(settingsStore.translationEnabled) }
    var fallbackProvider by remember {
        mutableStateOf(
            normalizeTranslationFallbackProvider(
                settingsStore.translationFallbackProvider,
            ).takeUnless { it == selectedProvider } ?: "off",
        )
    }
    var endpoint by remember(selectedProvider) {
        mutableStateOf(
            settingsStore.translationProviderField(selectedProvider, "endpoint"),
        )
    }
    var modelName by remember(selectedProvider) {
        mutableStateOf(
            settingsStore.translationProviderField(selectedProvider, "model"),
        )
    }
    var fallbackModelList by remember(selectedProvider) {
        mutableStateOf(
            settingsStore.translationProviderField(selectedProvider, "fallback_models")
                .lineSequence()
                .map { it.trim() }.filter { it.isNotEmpty() }.take(5).toList(),
        )
    }
    var responsePath by remember(selectedProvider) {
        mutableStateOf(
            settingsStore.translationProviderField(selectedProvider, "response_path"),
        )
    }
    var folderId by remember(selectedProvider) {
        mutableStateOf(
            settingsStore.translationProviderField(selectedProvider, "folder_id"),
        )
    }
    var formality by remember(selectedProvider) {
        mutableStateOf(
            settingsStore.translationProviderField(selectedProvider, "formality"),
        )
    }
    var maxTokens by remember(selectedProvider) {
        mutableStateOf(
            settingsStore.translationProviderField(selectedProvider, "max_tokens"),
        )
    }
    var deepThinkingLevel by remember { mutableStateOf(settingsStore.deepThinkingLevel) }
    var tuningJson by remember { mutableStateOf(settingsStore.translationTuningJson) }
    var mangaMode by remember { mutableStateOf(settingsStore.mangaTranslationMode) }
    var showDeleteVisionDialog by remember { mutableStateOf(false) }
    var showPromptOverlay by remember(initialSection) {
        mutableStateOf(initialSection == "prompt")
    }
    var promptRowLabel by remember {
        mutableStateOf(
            translationPromptRowLabel(
                prompt = settingsStore.translationPrompt,
                englishNames = settingsStore.promptEnglishNames,
                selectedPresetId = settingsStore.selectedTranslationPromptPresetId,
                presets = settingsStore.translationPromptPresets,
            ),
        )
    }
    fun refreshPromptRowLabel() {
        promptRowLabel = translationPromptRowLabel(
            prompt = settingsStore.translationPrompt,
            englishNames = settingsStore.promptEnglishNames,
            selectedPresetId = settingsStore.selectedTranslationPromptPresetId,
            presets = settingsStore.translationPromptPresets,
        )
    }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testError by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var modelManager by remember { mutableStateOf<ModelManager?>(null) }
    var modelManifest by remember { mutableStateOf<ModelManifest?>(null) }
    var modelStatuses by remember { mutableStateOf<List<ModelPackageStatus>>(emptyList()) }
    var modelMessage by remember { mutableStateOf<String?>(null) }
    var modelBusyId by remember { mutableStateOf<String?>(null) }
    var modelProgress by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var renderedCacheBytes by remember { mutableStateOf(0L) }

    fun refreshRenderedCacheSize() {
        renderedCacheBytes = directoryBytes(java.io.File(context.cacheDir, "rendered-pages"))
    }

    suspend fun refreshModelStatuses(manifest: ModelManifest) {
        val manager = modelManager ?: return
        val cached = withContext(Dispatchers.IO) { manager.loadCachedManifest() }
        modelStatuses = manager.statuses(manifest, cached)
    }

    LaunchedEffect(settingsStore) {
        settingsStore.deepThinking = deepThinkingLevel.lowercase() != "off"
        settingsStore.translationTuning = tuningJson.isNotBlank()
        refreshRenderedCacheSize()
        val manager = withContext(Dispatchers.IO) {
            ModelManager(
                modelsDir = java.io.File(context.filesDir, "models"),
                httpClient = KagiriHttpClient.fromSettings(settingsStore),
            )
        }
        modelManager = manager
        val cached = withContext(Dispatchers.IO) { manager.loadCachedManifest() }
        if (cached != null) {
            modelManifest = cached
            refreshModelStatuses(cached)
        }
    }

    val installedOcrCodes = modelStatuses
        .filter { it.state == ModelInstallState.INSTALLED }
        .mapNotNull { it.pkg.languageCode?.uppercase() }
        .toSet()
    val ocrLanguages = listOf(
        Triple("Japanese", "JP", "JP" in installedOcrCodes || "JA" in installedOcrCodes),
        Triple("English", "EN", "EN" in installedOcrCodes),
        Triple("Chinese", "ZH", "ZH" in installedOcrCodes),
        Triple("Korean", "KO", "KO" in installedOcrCodes),
    )

    fun runProviderTest() {
        if (isTesting) return
        isTesting = true
        testResult = null
        testError = null
        scope.launch {
            onTestTranslate("Hello, how are you?")
                .onSuccess { testResult = it }
                .onFailure { testError = it.message ?: "Translation failed." }
            isTesting = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TranslationHeader(onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                TranslationCard(contentPadding = PaddingValues(0.dp)) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Turn on translation",
                                    color = colors.onSurface,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "Translation is on everywhere with the pair below",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            TranslationSwitch(
                                checked = translationEnabled,
                                onCheckedChange = {
                                    translationEnabled = it
                                    settingsStore.translationEnabled = it
                                },
                            )
                        }
                        ProviderDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPairEditor = !showPairEditor }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "GLOBAL PAIR",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "${translationLanguageName(sourceLang)} \u2192 ${translationLanguageName(targetLang)}",
                                    color = colors.cyan,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Icon(
                                    KagiriIcons.ChevronRight,
                                    contentDescription = "Change language pair",
                                    tint = colors.cyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (showPairEditor) {
                            ProviderDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                ProviderDropdown(
                                    label = "Source language",
                                    options = translationLanguageOptions(sourceLang, includeAuto = true),
                                    selectedKey = sourceLang.lowercase(),
                                    onSelect = { code ->
                                        sourceLang = code
                                        settingsStore.translationSourceLang = code
                                    },
                                )
                                ProviderDropdown(
                                    label = "Target language",
                                    options = translationLanguageOptions(targetLang, includeAuto = false),
                                    selectedKey = targetLang.lowercase(),
                                    onSelect = { code ->
                                        targetLang = code
                                        settingsStore.translationTargetLang = code
                                    },
                                )
                            }
                        }
                    }
                }
            }
            item {
                TranslationSegmentedTabs(
                    tabs = listOf("Provider & API", "Manga", "Setup"),
                    selected = activeTab,
                    onSelect = { activeTab = it },
                )
            }
            when (activeTab) {
                "Provider & API" -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProviderSectionTitle(
                                title = "Translation service",
                                subtitle = "Who translates the text",
                            )
                            TranslationCard {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    ProviderDropdown(
                                        label = "Selected provider",
                                        options = providers,
                                        selectedKey = selectedProvider,
                                        onSelect = { key ->
                                            selectedProvider = key
                                            settingsStore.translationProvider = key
                                            if (fallbackProvider == key) {
                                                fallbackProvider = "off"
                                                settingsStore.translationFallbackProvider = "off"
                                            }
                                            testResult = null
                                            testError = null
                                        },
                                    )
                                    ProviderDropdown(
                                        label = "Fallback provider",
                                        helper = "Optional. If the selected provider fails mid-chapter, " +
                                            "the remaining chunks continue on this provider.",
                                        options = listOf("off" to "Off") +
                                            providers.filter { it.first != selectedProvider },
                                        selectedKey = fallbackProvider,
                                        onSelect = { key ->
                                            fallbackProvider = key
                                            settingsStore.translationFallbackProvider = key
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        val testReady = when (selectedProvider) {
                            TranslationProviderIds.OPENAI_COMPATIBLE ->
                                endpoint.isNotBlank() && modelName.isNotBlank()
                            TranslationProviderIds.OPENAI ->
                                endpoint.isNotBlank() && modelName.isNotBlank() &&
                                    apiKeys.isNotBlank()
                            TranslationProviderIds.GEMINI,
                            TranslationProviderIds.ANTHROPIC ->
                                modelName.isNotBlank() && apiKeys.isNotBlank()
                            TranslationProviderIds.GOOGLE_ADVANCED,
                            TranslationProviderIds.DEEPL,
                            TranslationProviderIds.YANDEX_CLOUD ->
                                apiKeys.isNotBlank()
                            else -> true
                        }
                        val testTitle = if (
                            TranslationProviderOptions.first {
                                it.id == selectedProvider
                            }.isLlm
                        ) {
                            "Test model"
                        } else {
                            "Test provider"
                        }
                        val testHelper = when {
                            isTesting -> "Testing\u2026"
                            selectedProvider in setOf(
                                TranslationProviderIds.OPENAI,
                                TranslationProviderIds.OPENAI_COMPATIBLE,
                            ) && !testReady ->
                                "Set the endpoint, model and API key first"
                            selectedProvider in setOf(
                                TranslationProviderIds.GEMINI,
                                TranslationProviderIds.ANTHROPIC,
                            ) && !testReady ->
                                "Set the model and API key first"
                            selectedProvider !in setOf(
                                TranslationProviderIds.GOOGLE,
                                TranslationProviderIds.YANDEX_FREE,
                            ) && !testReady ->
                                "Set an API key first"
                            else -> "Send a short test translation"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProviderSectionTitle(
                                title = providers.first { it.first == selectedProvider }.second,
                            )
                            TranslationCard {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    when (selectedProvider) {

                                        TranslationProviderIds.OPENAI,
                                        TranslationProviderIds.GEMINI,
                                        TranslationProviderIds.ANTHROPIC -> {
                                            if (selectedProvider == TranslationProviderIds.OPENAI) {
                                                ProviderField(
                                                    label = "API endpoint (base URL)",
                                                    helper = "Official OpenAI API base URL.",
                                                ) {
                                                    ProviderTextField(
                                                        value = endpoint,
                                                        onValueChange = {
                                                            endpoint = it
                                                            settingsStore.setTranslationProviderField(
                                                                selectedProvider,
                                                                "endpoint",
                                                                it,
                                                            )
                                                        },
                                                        placeholder = "https://api.openai.com/v1",
                                                        keyboardType = KeyboardType.Uri,
                                                    )
                                                }
                                                ProviderDivider()
                                            }
                                            ApiKeysField(
                                                value = apiKeys,
                                                placeholder = "API key",
                                                helper = "Your own key. Several keys are rotated " +
                                                    "round-robin when rate limits are hit.",
                                                onValueChange = {
                                                    apiKeys = it
                                                    settingsStore.setTranslationApiKeysFor(
                                                        selectedProvider,
                                                        it,
                                                    )
                                                },
                                            )
                                            ProviderDivider()
                                            ProviderField(
                                                label = "Model name",
                                                helper = "Required. Use a model ID available " +
                                                    "to your API key.",
                                            ) {
                                                ProviderTextField(
                                                    value = modelName,
                                                    onValueChange = {
                                                        modelName = it
                                                        settingsStore.setTranslationProviderField(
                                                            selectedProvider,
                                                            "model",
                                                            it,
                                                        )
                                                    },
                                                    placeholder = "Model ID",
                                                )
                                            }
                                            ProviderDivider()
                                            FallbackModelsField(
                                                models = fallbackModelList,
                                                onModelsChange = { models ->
                                                    fallbackModelList = models
                                                    settingsStore.setTranslationProviderField(
                                                        selectedProvider,
                                                        "fallback_models",
                                                        models.map { it.trim() }
                                                            .filter { it.isNotEmpty() }
                                                            .joinToString("\n"),
                                                    )
                                                },
                                            )
                                            if (selectedProvider ==
                                                TranslationProviderIds.ANTHROPIC
                                            ) {
                                                ProviderDivider()
                                                ProviderField(
                                                    label = "Max output tokens",
                                                    helper = "Required by the Anthropic " +
                                                        "Messages API.",
                                                ) {
                                                    ProviderTextField(
                                                        value = maxTokens,
                                                        onValueChange = {
                                                            maxTokens = it
                                                            settingsStore
                                                                .setTranslationProviderField(
                                                                    selectedProvider,
                                                                    "max_tokens",
                                                                    it,
                                                                )
                                                        },
                                                        placeholder = "4096",
                                                        keyboardType = KeyboardType.Number,
                                                    )
                                                }
                                            }
                                            ProviderDivider()
                                            ProviderField(
                                                label = "Translation Tuning",
                                                helper = "Extra JSON merged into the request. " +
                                                    "Empty = off.",
                                            ) {
                                                ProviderTextField(
                                                    value = tuningJson,
                                                    onValueChange = {
                                                        tuningJson = it
                                                        settingsStore.translationTuningJson = it
                                                        settingsStore.translationTuning =
                                                            it.isNotBlank()
                                                    },
                                                    placeholder = "{\"temperature\": 0.3}",
                                                    shape = RoundedCornerShape(16.dp),
                                                    singleLine = false,
                                                    minHeight = 58.dp,
                                                )
                                            }
                                        }
                                        TranslationProviderIds.DEEPL -> {
                                            ApiKeysField(
                                                value = apiKeys,
                                                placeholder = "DeepL API key",
                                                helper = "Your own DeepL key. Free keys ending " +
                                                    "in :fx use the Free endpoint automatically.",
                                                onValueChange = {
                                                    apiKeys = it
                                                    settingsStore.setTranslationApiKeysFor(
                                                        selectedProvider,
                                                        it,
                                                    )
                                                },
                                            )
                                            ProviderDivider()
                                            ProviderDropdown(
                                                label = "Formality",
                                                helper = "Applied only when the target " +
                                                    "language supports it.",
                                                options = listOf(
                                                    "" to "Default",
                                                    "more" to "More formal",
                                                    "less" to "Less formal",
                                                    "prefer_more" to "Prefer formal",
                                                    "prefer_less" to "Prefer informal",
                                                ),
                                                selectedKey = formality,
                                                onSelect = {
                                                    formality = it
                                                    settingsStore.setTranslationProviderField(
                                                        selectedProvider,
                                                        "formality",
                                                        it,
                                                    )
                                                },
                                            )
                                        }
                                        TranslationProviderIds.YANDEX_CLOUD -> {
                                            ApiKeysField(
                                                value = apiKeys,
                                                placeholder = "Yandex Cloud API key",
                                                helper = "Your own service-account API key " +
                                                    "with Translate permission.",
                                                onValueChange = {
                                                    apiKeys = it
                                                    settingsStore.setTranslationApiKeysFor(
                                                        selectedProvider,
                                                        it,
                                                    )
                                                },
                                            )
                                            ProviderDivider()
                                            ProviderField(
                                                label = "Folder ID",
                                                helper = "Optional for a service-account " +
                                                    "API key; required for some IAM tokens.",
                                            ) {
                                                ProviderTextField(
                                                    value = folderId,
                                                    onValueChange = {
                                                        folderId = it
                                                        settingsStore.setTranslationProviderField(
                                                            selectedProvider,
                                                            "folder_id",
                                                            it,
                                                        )
                                                    },
                                                    placeholder = "Folder ID",
                                                )
                                            }
                                        }
                                        TranslationProviderIds.YANDEX_FREE -> {
                                            Text(
                                                "Experimental unofficial Yandex translation. " +
                                                    "No API key is needed, but Yandex may " +
                                                    "block or stop this service at any time.",
                                                color = colors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                lineHeight = 19.5.sp,
                                            )
                                        }
                                        "openai_compatible" -> {
                                            ProviderField(
                                                label = "API endpoint (base URL)",
                                                helper = "Any http(s) base URL. /v1 is optional (the common OpenAI " +
                                                    "form), e.g. http://192.168.1.10:11434/v1; router paths " +
                                                    "like /openai/v1 also work.",
                                            ) {
                                                ProviderTextField(
                                                    value = endpoint,
                                                    onValueChange = {
                                                        endpoint = it
                                                        settingsStore.setTranslationProviderField(
                                                            selectedProvider,
                                                            "endpoint",
                                                            it,
                                                        )
                                                    },
                                                    placeholder = "https://api.openai.com/v1",
                                                    keyboardType = KeyboardType.Uri,
                                                )
                                            }
                                            ProviderDivider()
                                            ApiKeysField(
                                                value = apiKeys,
                                                placeholder = "sk-...",
                                                helper = "Several keys are rotated round-robin when rate limits are hit.",
                                                onValueChange = {
                                                    apiKeys = it
                                                    settingsStore.setTranslationApiKeysFor(selectedProvider, it)
                                                },
                                            )
                                            ProviderDivider()
                                            ProviderField(
                                                label = "Model name",
                                                helper = "Required. For example: deepseek-chat.",
                                            ) {
                                                ProviderTextField(
                                                    value = modelName,
                                                    onValueChange = {
                                                        modelName = it
                                                        settingsStore.setTranslationProviderField(
                                                            selectedProvider,
                                                            "model",
                                                            it,
                                                        )
                                                    },
                                                    placeholder = "deepseek-chat",
                                                )
                                            }
                                            ProviderDivider()
                                            FallbackModelsField(
                                                models = fallbackModelList,
                                                onModelsChange = { models ->
                                                    fallbackModelList = models
                                                    settingsStore.setTranslationProviderField(
                                                        selectedProvider,
                                                        "fallback_models",
                                                        models.map { it.trim() }
                                                            .filter { it.isNotEmpty() }
                                                            .joinToString("\n"),
                                                    )
                                                },
                                            )
                                            ProviderDivider()
                                            ProviderField(
                                                label = "Response path",
                                                helper = "Where the translated text lives in the JSON response, " +
                                                    "e.g. choices[0].message.content. Blank = automatic.",
                                            ) {
                                                ProviderTextField(
                                                    value = responsePath,
                                                    onValueChange = {
                                                        responsePath = it
                                                        settingsStore.setTranslationProviderField(
                                                            selectedProvider,
                                                            "response_path",
                                                            it,
                                                        )
                                                    },
                                                    placeholder = "choices[0].message.content",
                                                )
                                            }
                                            ProviderDivider()
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        "Deep Thinking",
                                                        color = colors.onSurface,
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                    Text(
                                                        "Let the model think longer before translating. Slower and " +
                                                            "uses more tokens; only reasoning models support it.",
                                                        color = colors.onSurfaceVariant,
                                                        fontSize = 12.sp,
                                                        lineHeight = 19.5.sp,
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    listOf(
                                                        "off" to "Off",
                                                        "low" to "Low",
                                                        "medium" to "Medium",
                                                        "high" to "High",
                                                    ).forEach { (value, label) ->
                                                        val selected =
                                                            deepThinkingLevel.lowercase() == value
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(36.dp)
                                                                .clip(RoundedCornerShape(999.dp))
                                                                .background(
                                                                    if (selected) {
                                                                        providerGradient(colors)
                                                                    } else {
                                                                        Brush.horizontalGradient(
                                                                            listOf(
                                                                                colors.backgroundDeep.copy(alpha = 0.6f),
                                                                                colors.backgroundDeep.copy(alpha = 0.6f),
                                                                            ),
                                                                        )
                                                                    },
                                                                )
                                                                .border(
                                                                    1.dp,
                                                                    if (selected) {
                                                                        Color.Transparent
                                                                    } else {
                                                                        colors.onSurface.copy(alpha = 0.14f)
                                                                    },
                                                                    RoundedCornerShape(999.dp),
                                                                )
                                                                .clickable {
                                                                    deepThinkingLevel = value
                                                                    settingsStore.deepThinkingLevel = value
                                                                    settingsStore.deepThinking = value != "off"
                                                                }
                                                                .padding(horizontal = 8.dp),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                label,
                                                                color = if (selected) {
                                                                    Color(0xFFF5F7FF)
                                                                } else {
                                                                    colors.onSurfaceVariant
                                                                },
                                                                fontSize = 12.5.sp,
                                                                fontWeight = if (selected) {
                                                                    FontWeight.SemiBold
                                                                } else {
                                                                    FontWeight.Medium
                                                                },
                                                                maxLines = 1,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            ProviderDivider()
                                            ProviderField(
                                                label = "Translation Tuning",
                                                helper = "Extra JSON merged into the request body, e.g. " +
                                                    "temperature or top_p. Empty = off.",
                                            ) {
                                                ProviderTextField(
                                                    value = tuningJson,
                                                    onValueChange = {
                                                        tuningJson = it
                                                        settingsStore.translationTuningJson = it
                                                        settingsStore.translationTuning = it.isNotBlank()
                                                    },
                                                    placeholder = "{\"temperature\": 0.3}",
                                                    shape = RoundedCornerShape(16.dp),
                                                    singleLine = false,
                                                    minHeight = 58.dp,
                                                )
                                            }
                                        }
                                        TranslationProviderIds.GOOGLE_ADVANCED -> {
                                            ApiKeysField(
                                                value = apiKeys,
                                                placeholder = "API key",
                                                helper = "Your own key. Several keys are rotated " +
                                                    "round-robin when rate limits are hit.",
                                                onValueChange = {
                                                    apiKeys = it
                                                    settingsStore.setTranslationApiKeysFor(
                                                        selectedProvider,
                                                        it,
                                                    )
                                                },
                                            )
                                        }
                                        else -> {
                                            Text(
                                                "Translates with Google Translate and needs no API key. " +
                                                    "The global pair above sets the languages.",
                                                color = colors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                lineHeight = 19.5.sp,
                                            )
                                        }
                                    }
                                    ProviderDivider()
                                    TestProviderRow(
                                        title = testTitle,
                                        helper = testHelper,
                                        buttonText = testTitle,
                                        enabled = testReady && !isTesting,
                                        onClick = { runProviderTest() },
                                    )
                                    if (testResult != null) {
                                        Text(
                                            testResult.orEmpty(),
                                            color = colors.onSurface,
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp,
                                        )
                                    }
                                    if (testError != null) {
                                        Text(
                                            testError.orEmpty(),
                                            color = colors.danger,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                "Manga" -> {
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("OCR Languages", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(ocrLanguages) { (name, code, downloaded) ->
                                        OcrFlagChip(languageName = name, code = code, downloaded = downloaded)
                                    }
                                }
                                Text("Manga translation", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterPill(label = "Per page", selected = mangaMode == "per_page", onClick = { mangaMode = "per_page"; settingsStore.mangaTranslationMode = mangaMode })
                                    FilterPill(label = "Whole chapter", selected = mangaMode == "whole_chapter", onClick = { mangaMode = "whole_chapter"; settingsStore.mangaTranslationMode = mangaMode })
                                }
                                Text("Translates the whole chapter up front; the first page waits for the engine to start", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                Text("Pages ahead: $pagesAhead", color = colors.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 2, 3, 4).forEach { count ->
                                        FilterPill(label = "$count", selected = pagesAhead == count, onClick = { pagesAhead = count; settingsStore.pagesAhead = count })
                                    }
                                }
                                if (!BuildConfig.HAS_KAGIRI_VISION) {
                                    Text("Kagiri Vision is not included in the Lite build, so no OCR models can be downloaded here.", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                } else {
                                    Text("OCR and core engine packages download from Kagiri-Models and are verified by SHA-256 before use. None are bundled.", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                    KagiriSecondaryButton(
                                        text = if (modelBusyId == "manifest") "Checking\u2026" else "Check for models",
                                        onClick = {
                                            if (modelBusyId == null) {
                                                modelBusyId = "manifest"
                                                modelMessage = null
                                                scope.launch {
                                                    val previous = modelManifest
                                                    val manager = modelManager
                                                    if (manager == null) {
                                                        modelMessage = "Model manager is still starting. Try again in a moment."
                                                        modelBusyId = null
                                                        return@launch
                                                    }
                                                    manager.fetchManifest()
                                                        .onSuccess { manifest ->
                                                            modelManifest = manifest
                                                            refreshModelStatuses(manifest)
                                                            modelMessage = if (manifest.packages.isEmpty()) {
                                                                "The model manifest lists no packages yet."
                                                            } else {
                                                                null
                                                            }
                                                        }
                                                        .onFailure { error ->
                                                            modelMessage = (error.message ?: "Could not fetch the model manifest.") +
                                                                if (previous != null) " Showing the last downloaded manifest." else ""
                                                        }
                                                    modelBusyId = null
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (modelMessage != null) {
                                        Text(modelMessage.orEmpty(), color = colors.danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    modelStatuses.forEach { status ->
                                        val pkg = status.pkg
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(pkg.name, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                    Text(
                                                        "v${pkg.version} \u00b7 ${formatModelSize(pkg.sizeBytes)} \u00b7 " + when (status.state) {
                                                            ModelInstallState.INSTALLED -> "Installed"
                                                            ModelInstallState.UPDATE_AVAILABLE -> "Update available"
                                                            ModelInstallState.CORRUPT -> "Downloaded file does not match its checksum"
                                                            ModelInstallState.NOT_INSTALLED -> "Not downloaded"
                                                        },
                                                        color = colors.onSurfaceVariant,
                                                        fontSize = 11.sp,
                                                    )
                                                    if (modelBusyId == pkg.id && modelProgress != null) {
                                                        val (done, total) = modelProgress!!
                                                        Text(
                                                            "Downloading ${formatModelSize(done)} of ${formatModelSize(total)}",
                                                            color = colors.cyan,
                                                            fontSize = 11.sp,
                                                        )
                                                    }
                                                }
                                                FilterPill(
                                                    label = when {
                                                        modelBusyId == pkg.id -> "Working\u2026"
                                                        status.state == ModelInstallState.INSTALLED -> "Delete"
                                                        status.state == ModelInstallState.NOT_INSTALLED -> "Download"
                                                        else -> "Re-download"
                                                    },
                                                    selected = status.state == ModelInstallState.INSTALLED,
                                                    onClick = {
                                                        if (modelBusyId == null) {
                                                            modelBusyId = pkg.id
                                                            modelMessage = null
                                                            scope.launch {
                                                                if (status.state == ModelInstallState.INSTALLED) {
                                                                    modelManager?.delete(pkg)
                                                                } else {
                                                                    modelProgress = 0L to pkg.sizeBytes
                                                                    modelManager?.downloadAndVerify(pkg) { done, total ->
                                                                        modelProgress = done to total
                                                                    }?.onFailure { error ->
                                                                        modelMessage = error.message ?: "Model download failed."
                                                                    }
                                                                    modelProgress = null
                                                                }
                                                                modelManifest?.let { refreshModelStatuses(it) }
                                                                modelBusyId = null
                                                            }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Rendered Page Cache", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "WebP cache \u00b7 300 MB cap, 15d expiry \u00b7 ${formatModelSize(renderedCacheBytes)} used",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                                KagiriSecondaryButton(
                                    text = "Clear rendered page cache",
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                java.io.File(context.cacheDir, "rendered-pages").deleteRecursively()
                                            }
                                            refreshRenderedCacheSize()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    if (BuildConfig.HAS_KAGIRI_VISION) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ProviderSectionTitle(
                                    title = "Kagiri Vision",
                                    subtitle = "Downloaded OCR and core engine packages",
                                )
                                TranslationCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            "Removing Kagiri Vision deletes the downloaded " +
                                                "ONNX core engine and OCR packages from this " +
                                                "device. Translations and glossary terms " +
                                                "are kept.",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                        )
                                        KagiriSecondaryButton(
                                            text = "Delete Kagiri Vision",
                                            onClick = { showDeleteVisionDialog = true },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                "Setup" -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProviderSectionTitle(
                                title = "Translation prompt",
                                subtitle = "Instructions for AI translation providers",
                            )
                            KagiriGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(0.dp),
                                borderWidth = 1.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showPromptOverlay = true }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Translation Prompt",
                                        color = colors.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            promptRowLabel,
                                            color = colors.cyan,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 160.dp),
                                        )
                                        Icon(
                                            KagiriIcons.ChevronRight,
                                            contentDescription = "Open translation prompt",
                                            tint = colors.cyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        val limitsStore = remember(settingsStore) {
                            TranslationLimitsStore(settingsStore)
                        }
                        var limits by remember { mutableStateOf(limitsStore.load()) }
                        var showTemplateDialog by remember { mutableStateOf(false) }
                        fun updateLimits(updated: TranslationLimits) {
                            limits = limitsStore.save(updated)
                        }
                        val currentTemplate = TranslationLimitTemplate.matching(limits)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProviderSectionTitle(
                                title = "Advanced limits",
                                subtitle = "Applies to every translation request",
                            )
                            TranslationCard(contentPadding = PaddingValues(0.dp)) {
                                Column {
                                    LimitSliderRow(
                                        title = "Request timeout",
                                        description = "Seconds before a request is " +
                                            "cancelled. Default: 180",
                                        valueText = "${limits.timeoutSeconds} s",
                                        value = limits.timeoutSeconds.toFloat(),
                                        range = TranslationLimits.MIN_TIMEOUT_SECONDS
                                            .toFloat()..TranslationLimits
                                            .MAX_TIMEOUT_SECONDS.toFloat(),
                                        steps = 56,
                                        onChange = { raw ->
                                            updateLimits(
                                                limits.copy(
                                                    timeoutSeconds = TranslationLimits
                                                        .snapTimeoutSeconds(raw.toInt()),
                                                ),
                                            )
                                        },
                                    )
                                    ProviderDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                    LimitSliderRow(
                                        title = "Retry attempts",
                                        description = "Attempts per request when the " +
                                            "service fails. Default: 6",
                                        valueText = limits.retryAttempts.toString(),
                                        value = limits.retryAttempts.toFloat(),
                                        range = TranslationLimits.MIN_RETRY_ATTEMPTS
                                            .toFloat()..TranslationLimits
                                            .MAX_RETRY_ATTEMPTS.toFloat(),
                                        steps = 8,
                                        onChange = { raw ->
                                            updateLimits(
                                                limits.copy(
                                                    retryAttempts = raw.toInt(),
                                                ),
                                            )
                                        },
                                    )
                                    ProviderDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                    LimitSliderRow(
                                        title = "Characters per request",
                                        description = "Auto derives the limit from " +
                                            "the model or endpoint. Default: Auto",
                                        valueText = if (limits.charsPerRequest == 0) {
                                            "Auto"
                                        } else {
                                            limits.charsPerRequest.toString()
                                        },
                                        value = limits.charsPerRequest.toFloat(),
                                        range = 0f..TranslationLimits
                                            .MAX_CHARS_PER_REQUEST.toFloat(),
                                        steps = 49,
                                        onChange = { raw ->
                                            updateLimits(
                                                limits.copy(
                                                    charsPerRequest = TranslationLimits
                                                        .snapCharsPerRequest(raw.toInt()),
                                                ),
                                            )
                                        },
                                    )
                                    ProviderDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                    LimitSliderRow(
                                        title = "Parallel requests",
                                        description = "Chunks translated at once.",
                                        valueText = limits.parallelRequests.toString(),
                                        value = limits.parallelRequests.toFloat(),
                                        range = TranslationLimits.MIN_PARALLEL_REQUESTS
                                            .toFloat()..TranslationLimits
                                            .MAX_PARALLEL_REQUESTS.toFloat(),
                                        steps = 30,
                                        onChange = { raw ->
                                            updateLimits(
                                                limits.copy(
                                                    parallelRequests = raw.toInt(),
                                                ),
                                            )
                                        },
                                    )
                                    ProviderDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    ) {
                                        FilterPill(
                                            label = "Limit Template",
                                            selected = false,
                                            icon = KagiriIcons.SlidersHorizontal,
                                            onClick = { showTemplateDialog = true },
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = currentTemplate?.label ?: "Custom",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 13.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                        if (showTemplateDialog) {
                            LimitTemplateDialog(
                                current = currentTemplate,
                                onClose = { showTemplateDialog = false },
                                onApply = { template ->
                                    updateLimits(template.limits)
                                    showTemplateDialog = false
                                },
                            )
                        }
                    }
                    item {
                        var readingMode by remember {
                            mutableStateOf(settingsStore.readingTranslationMode)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProviderSectionTitle(
                                title = "Translation while reading",
                                subtitle = "Show the translation together with " +
                                    "the original and choose which text comes first",
                            )
                            TranslationCard {
                                ReadingTranslationSegmented(
                                    selected = readingMode,
                                    onSelect = { mode ->
                                        readingMode = mode
                                        settingsStore.readingTranslationMode = mode
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPromptOverlay) {
        TranslationPromptOverlay(
            settingsStore = settingsStore,
            onClose = { showPromptOverlay = false },
            onApplied = { refreshPromptRowLabel() },
            onPresetsChanged = { refreshPromptRowLabel() },
        )
    }

    if (showDeleteVisionDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteVisionDialog = false },
            title = { Text("Delete Kagiri Vision?") },
            text = { Text("Removes downloaded ONNX core engine and OCR packages. Translations and glossary terms are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        modelManager?.deleteAll()
                            ?: withContext(Dispatchers.IO) {
                                java.io.File(context.filesDir, "models").deleteRecursively()
                            }
                        modelManifest = null
                        modelStatuses = emptyList()
                        modelMessage = "Kagiri Vision models deleted."
                    }
                    showDeleteVisionDialog = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteVisionDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun DownloadsScreen(
    items: List<DownloadItemUi>,
    onRemoveDownload: (Long) -> Unit,
    onClearCompleted: () -> Unit,
    onBack: () -> Unit,
    onPauseDownload: (Long) -> Unit = {},
    onResumeDownload: (Long) -> Unit = {},
    onCancelDownload: (Long) -> Unit = {},
    onRetryDownload: (Long) -> Unit = {},
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    var tab by remember { mutableStateOf("Queue") }
    var showCleanup by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    fun dirSize(file: java.io.File): Long =
        if (!file.exists()) 0L else if (file.isFile) file.length()
        else file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    val categories = remember(refreshTick) {
        listOf(
            "Manga cache" to dirSize(java.io.File(context.cacheDir, "manga")),
            "Manga translations" to dirSize(java.io.File(context.filesDir, "translations")),
            "Images" to dirSize(java.io.File(context.filesDir, "images")),
            "Original texts" to dirSize(java.io.File(context.filesDir, "imports")),
            "Downloads" to dirSize(java.io.File(context.filesDir, "downloads")),
        )
    }
    val downloaded = items.filter { it.status == "COMPLETED" }
    val queue = items.filter { it.status != "COMPLETED" }
    val visible = if (tab == "Downloaded") downloaded else queue
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Downloads", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("Device storage", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Used: ${formatStorageSize(categories.sumOf { it.second })}", color = colors.onSurfaceVariant, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                    Column {
                        categories.forEach { (label, size) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(label, color = colors.onSurface, fontSize = 13.sp)
                                Text(formatStorageSize(size), color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth().clickable { showCleanup = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manage download", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Page cache and cleanup", color = colors.onSurfaceVariant, fontSize = 11.sp)
                        }
                        Icon(KagiriIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SegmentTab("Downloaded (${downloaded.size})", tab == "Downloaded", { tab = "Downloaded" }, Modifier.weight(1f))
                        SegmentTab("Queue (${queue.size})", tab == "Queue", { tab = "Queue" }, Modifier.weight(1f))
                    }
                }
                if (downloaded.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FilterPill(label = "Clear completed", selected = false, onClick = onClearCompleted)
                }
            }
            if (visible.isEmpty()) {
                item {
                    KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(KagiriIcons.Download, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(36.dp))
                            Text("Nothing downloaded yet.", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Chapters you download will appear here.", color = colors.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
            }
            items(visible, key = { it.id }) { item ->
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.bookTitle, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(item.chapterTitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                            Icon(KagiriIcons.Trash, contentDescription = "Remove download", tint = colors.danger,
                                modifier = Modifier.size(20.dp).clickable { onRemoveDownload(item.id) })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (item.status == "COMPLETED") "Completed" else item.status,
                                color = if (item.status == "COMPLETED") colors.success else colors.cyan,
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                            )
                            Text("${item.progressPercent}%", color = colors.onSurfaceVariant, fontSize = 11.sp)
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(colors.glassBorder)) {
                            Box(
                                modifier = Modifier.fillMaxWidth(item.progressPercent.coerceIn(0, 100) / 100f).height(4.dp)
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(listOf(colors.indigo, colors.cyan))),
                            )
                        }
                        if (item.status != "COMPLETED") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                when (item.status) {
                                    "PENDING", "DOWNLOADING" -> {
                                        FilterPill("Pause", false) { onPauseDownload(item.id) }
                                        FilterPill("Cancel", false) { onCancelDownload(item.id) }
                                    }
                                    "PAUSED" -> {
                                        FilterPill("Resume", true) { onResumeDownload(item.id) }
                                        FilterPill("Cancel", false) { onCancelDownload(item.id) }
                                    }
                                    "FAILED", "CANCELLED" -> {
                                        FilterPill("Retry", true) { onRetryDownload(item.id) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showCleanup) {
        AlertDialog(
            onDismissRequest = { showCleanup = false },
            title = { Text("Manage download") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Manga page cache and cleanup", fontSize = 12.sp)
                    listOf(
                        Triple("Manga cache only", "Page cache; downloaded chapters stay", java.io.File(context.cacheDir, "manga")),
                        Triple("Manga chapters", "Downloaded manga chapters and their cache", java.io.File(context.filesDir, "downloads")),
                        Triple("Manga translations", "Translated manga pages; downloaded chapters stay", java.io.File(context.filesDir, "translations")),
                        Triple("Novel texts", "Originals and translations", java.io.File(context.filesDir, "imports")),
                    ).forEach { (label, desc, dir) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(desc, fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                dir.deleteRecursively()
                                refreshTick++
                            }) { Text("Clean") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCleanup = false }) { Text("Close") } },
        )
    }
}

@Composable
fun TrackerSettingsScreen(settingsStore: KagiriSettingsStore, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authStore = remember(context) { TrackerAuthStore(context) }
    var syncMode by remember { mutableStateOf(settingsStore.trackerSyncMode) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var busyTracker by remember { mutableStateOf<TrackerId?>(null) }
    var expandedTracker by remember { mutableStateOf<TrackerId?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(context) {
        val activity = context as? androidx.activity.ComponentActivity
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                refreshTick++
                authStore.lastAuthMessage.takeIf { it.isNotBlank() }?.let { statusMessage = it }
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    val sessions = remember(refreshTick) {
        TrackerId.entries.associateWith { authStore.session(it) }
    }
    val connected = TrackerId.entries.filter { tracker ->
        sessions[tracker]?.let { !it.isExpired } == true
    }
    val available = TrackerId.entries.filter { it !in connected }
    val afterReading = TrackerSyncModes.afterReadingEnabled(syncMode)
    val markedRead = TrackerSyncModes.markedRead(syncMode)

    fun updateSyncMode(after: Boolean, marked: TrackerSyncModes.MarkedRead) {
        syncMode = TrackerSyncModes.encode(after, marked)
        settingsStore.trackerSyncMode = syncMode
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TrackerHeader(onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProviderSectionTitle(
                        title = "Sync behavior",
                        subtitle = "Choose when reading progress is sent",
                    )
                    TranslationCard(contentPadding = PaddingValues(0.dp)) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Update progress after reading",
                                        color = colors.onSurface,
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        "Automatically sync chapter when finished",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                TrackerSwitch(
                                    checked = afterReading,
                                    onCheckedChange = { updateSyncMode(it, markedRead) },
                                )
                            }
                            ProviderDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = when (markedRead) {
                                            TrackerSyncModes.MarkedRead.ALWAYS ->
                                                TrackerSyncModes.MarkedRead.ASK_FIRST
                                            TrackerSyncModes.MarkedRead.ASK_FIRST ->
                                                TrackerSyncModes.MarkedRead.NEVER
                                            TrackerSyncModes.MarkedRead.NEVER ->
                                                TrackerSyncModes.MarkedRead.ALWAYS
                                        }
                                        updateSyncMode(afterReading, next)
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Update when marked read",
                                    color = colors.onSurface,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        when (markedRead) {
                                            TrackerSyncModes.MarkedRead.ALWAYS -> "Always"
                                            TrackerSyncModes.MarkedRead.ASK_FIRST -> "Ask first"
                                            TrackerSyncModes.MarkedRead.NEVER -> "Never"
                                        },
                                        color = colors.cyan,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Icon(
                                        KagiriIcons.ChevronRight,
                                        contentDescription = "Change update when marked read",
                                        tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (statusMessage != null) {
                item {
                    Text(
                        statusMessage.orEmpty(),
                        color = colors.cyan,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            if (connected.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "Connected",
                                color = colors.onSurface,
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val emerald = if (colors.isDark) Color(0xFF34D399) else Color(0xFF059669)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(emerald.copy(alpha = 0.15f))
                                    .border(1.dp, emerald.copy(alpha = 0.3f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    "${connected.size} active",
                                    color = emerald,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        connected.forEach { tracker ->
                            val session = sessions[tracker]
                            TranslationCard(contentPadding = PaddingValues(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    TrackerBadge(tracker)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            tracker.displayName,
                                            color = colors.onSurface,
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 2.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (colors.isDark) {
                                                            Color(0xFF34D399)
                                                        } else {
                                                            Color(0xFF059669)
                                                        },
                                                    ),
                                            )
                                            Text(
                                                session?.username?.takeIf { it.isNotBlank() }
                                                    ?: "Connected",
                                                color = colors.onSurfaceVariant,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(colors.onSurface.copy(alpha = 0.06f))
                                                .border(
                                                    1.dp,
                                                    colors.onSurface.copy(alpha = 0.12f),
                                                    CircleShape,
                                                )
                                                .clickable(enabled = busyTracker == null && session != null) {
                                                    if (session == null) return@clickable
                                                    busyTracker = tracker
                                                    scope.launch {
                                                        val result = withContext(Dispatchers.IO) {
                                                            val client = TrackerAuthClient(authStore)
                                                            if (tracker.authMetadata.supportsRefresh ||
                                                                tracker == TrackerId.HIKKA
                                                            ) {
                                                                client.refreshBlocking(tracker)
                                                            } else {
                                                                val identity =
                                                                    client.fetchIdentityBlocking(session)
                                                                if (identity.first.isBlank() &&
                                                                    identity.second.isBlank()
                                                                ) {
                                                                    Result.failure(
                                                                        IllegalStateException(
                                                                            "${tracker.displayName} session " +
                                                                                "could not be verified. " +
                                                                                "Log in again.",
                                                                        ),
                                                                    )
                                                                } else {
                                                                    val updated = session.copy(
                                                                        username = identity.first
                                                                            .ifBlank { session.username },
                                                                        remoteUserId = identity.second
                                                                            .ifBlank { session.remoteUserId },
                                                                    )
                                                                    authStore.saveSession(updated)
                                                                    Result.success(updated)
                                                                }
                                                            }
                                                        }
                                                        statusMessage = result.fold(
                                                            onSuccess = {
                                                                "${tracker.displayName} session is active."
                                                            },
                                                            onFailure = {
                                                                it.message
                                                                    ?: "${tracker.displayName} sync failed."
                                                            },
                                                        )
                                                        busyTracker = null
                                                        refreshTick++
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                KagiriIcons.Refresh,
                                                contentDescription = "Sync ${tracker.displayName}",
                                                tint = colors.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                        val errorColor = if (colors.isDark) {
                                            Color(0xFFFFB4AB)
                                        } else {
                                            colors.danger
                                        }
                                        Box(
                                            modifier = Modifier
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(colors.onSurface.copy(alpha = 0.04f))
                                                .border(
                                                    1.dp,
                                                    errorColor.copy(alpha = 0.3f),
                                                    RoundedCornerShape(999.dp),
                                                )
                                                .clickable {
                                                    authStore.clearSession(tracker)
                                                    authStore.lastAuthMessage = ""
                                                    if (expandedTracker == tracker) {
                                                        expandedTracker = null
                                                    }
                                                    statusMessage =
                                                        "Disconnected from ${tracker.displayName}."
                                                    refreshTick++
                                                }
                                                .padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                "Disconnect",
                                                color = errorColor,
                                                fontSize = 12.5.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProviderSectionTitle(
                        title = "Available trackers",
                        subtitle = "${available.size} available",
                    )
                    TranslationCard(contentPadding = PaddingValues(0.dp)) {
                        Column {
                            available.forEachIndexed { index, tracker ->
                                val session = sessions[tracker]
                                val expanded = expandedTracker == tracker
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 64.dp)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    TrackerBadge(tracker)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            tracker.displayName,
                                            color = colors.onSurface,
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            if (session?.isExpired == true) {
                                                "Session expired"
                                            } else {
                                                "Not connected"
                                            },
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.padding(top = 2.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        colors.cyan.copy(alpha = 0.2f),
                                                        colors.indigo.copy(alpha = 0.25f),
                                                    ),
                                                ),
                                            )
                                            .border(
                                                1.dp,
                                                colors.cyan.copy(alpha = 0.35f),
                                                RoundedCornerShape(999.dp),
                                            )
                                            .clickable {
                                                expandedTracker = if (expanded) null else tracker
                                                formError = null
                                            }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            if (expanded) "Close" else "Log in",
                                            color = colors.onSurface,
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                if (expanded) {
                                    TrackerLoginForm(
                                        tracker = tracker,
                                        authStore = authStore,
                                        busy = busyTracker == tracker,
                                        error = formError,
                                        onBusyChange = { busy ->
                                            busyTracker = if (busy) tracker else null
                                        },
                                        onError = { formError = it },
                                        onStatus = { statusMessage = it },
                                        onConnected = { message ->
                                            statusMessage = message
                                            expandedTracker = null
                                            formError = null
                                            refreshTick++
                                        },
                                    )
                                }
                                if (index < available.lastIndex) {
                                    ProviderDivider(
                                        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerHeader(onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 10.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                KagiriIcons.ArrowBack,
                contentDescription = "Back",
                tint = colors.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Column {
            Text(
                "Tracker",
                color = colors.onSurface,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Sync reading progress automatically",
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun TrackerSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalKagiriColors.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        label = "trackerSwitchThumb",
    )
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (checked) {
                    Brush.horizontalGradient(listOf(colors.cyan, colors.indigo))
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            colors.onSurface.copy(alpha = 0.15f),
                            colors.onSurface.copy(alpha = 0.15f),
                        ),
                    )
                },
            )
            .semantics {
                role = Role.Switch
                contentDescription = "Update progress after reading"
            }
            .clickable { onCheckedChange(!checked) },
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 2.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0xFFF5F7FF)),
        )
    }
}

@Composable
private fun TrackerBadge(tracker: TrackerId) {
    val colors = LocalKagiriColors.current
    val tertiary = Color(0xFFFFB780)
    val amber = Color(0xFFFBBF24)
    val sky = Color(0xFF38BDF8)
    val (background, border, textColor, fontSize) = when (tracker) {
        TrackerId.MYANIMELIST -> TrackerBadgeStyle(
            colors.primary.copy(alpha = 0.3f),
            colors.primary.copy(alpha = 0.5f),
            colors.onSurface,
            12f,
        )
        TrackerId.MANGABAKA -> TrackerBadgeStyle(
            colors.indigo.copy(alpha = 0.2f),
            colors.indigo.copy(alpha = 0.3f),
            if (colors.isDark) Color(0xFF2DD4BF) else Color(0xFF0F766E),
            13f,
        )
        TrackerId.ANILIST -> TrackerBadgeStyle(
            colors.cyan.copy(alpha = 0.2f),
            colors.cyan.copy(alpha = 0.35f),
            colors.cyan,
            13f,
        )
        TrackerId.KITSU -> TrackerBadgeStyle(
            tertiary.copy(alpha = 0.2f),
            tertiary.copy(alpha = 0.35f),
            if (colors.isDark) tertiary else Color(0xFFB45309),
            14f,
        )
        TrackerId.MANGAUPDATES -> TrackerBadgeStyle(
            amber.copy(alpha = 0.2f),
            amber.copy(alpha = 0.35f),
            if (colors.isDark) amber else Color(0xFFB45309),
            13f,
        )
        TrackerId.SHIKIMORI -> TrackerBadgeStyle(
            colors.onSurface.copy(alpha = 0.1f),
            colors.onSurface.copy(alpha = 0.2f),
            colors.onSurface,
            13f,
        )
        TrackerId.BANGUMI -> TrackerBadgeStyle(
            colors.indigo.copy(alpha = 0.25f),
            colors.indigo.copy(alpha = 0.35f),
            if (colors.isDark) Color(0xFFE6DEFF) else colors.indigo,
            12.5f,
        )
        TrackerId.HIKKA -> TrackerBadgeStyle(
            colors.primary.copy(alpha = 0.25f),
            colors.indigo.copy(alpha = 0.4f),
            if (colors.isDark) sky else Color(0xFF0369A1),
            13f,
        )
        TrackerId.COMICK -> TrackerBadgeStyle(
            sky.copy(alpha = 0.2f),
            sky.copy(alpha = 0.35f),
            if (colors.isDark) sky else Color(0xFF0369A1),
            13f,
        )
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            tracker.badge,
            color = textColor,
            fontSize = fontSize.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
        )
    }
}

private data class TrackerBadgeStyle(
    val background: Color,
    val border: Color,
    val textColor: Color,
    val fontSize: Float,
)

@Composable
private fun TrackerTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val colors = LocalKagiriColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.cyan,
            unfocusedBorderColor = colors.glassBorder,
            focusedTextColor = colors.onSurface,
            unfocusedTextColor = colors.onSurface,
            focusedLabelColor = colors.cyan,
            unfocusedLabelColor = colors.onSurfaceVariant,
            cursorColor = colors.cyan,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TrackerLoginForm(
    tracker: TrackerId,
    authStore: TrackerAuthStore,
    busy: Boolean,
    error: String?,
    onBusyChange: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onStatus: (String) -> Unit,
    onConnected: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val metadata = tracker.authMetadata
    var clientId by remember(tracker) { mutableStateOf(authStore.userClientId(tracker)) }
    var clientSecret by remember(tracker) { mutableStateOf(authStore.userClientSecret(tracker)) }
    var accessToken by remember(tracker) { mutableStateOf("") }
    var username by remember(tracker) { mutableStateOf("") }
    var password by remember(tracker) { mutableStateOf("") }

    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (metadata.setupHint.isNotBlank()) {
            Text(
                metadata.setupHint,
                color = colors.onSurfaceVariant,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }
        if (metadata.needsUsernamePassword) {
            TrackerTextField(
                value = username,
                onValueChange = { username = it },
                label = if (tracker == TrackerId.KITSU) "Username or email" else "Username",
                keyboardType = if (tracker == TrackerId.KITSU) {
                    KeyboardType.Email
                } else {
                    KeyboardType.Text
                },
            )
            TrackerTextField(
                value = password,
                onValueChange = { password = it },
                label = "Password",
                isPassword = true,
                keyboardType = KeyboardType.Password,
            )
            if (tracker == TrackerId.KITSU) {
                TrackerTextField(
                    value = clientId,
                    onValueChange = {
                        clientId = it
                        authStore.setUserClientId(tracker, it)
                    },
                    label = "Client ID (optional)",
                )
                TrackerTextField(
                    value = clientSecret,
                    onValueChange = {
                        clientSecret = it
                        authStore.setUserClientSecret(tracker, it)
                    },
                    label = "Client secret (optional)",
                    isPassword = true,
                    keyboardType = KeyboardType.Password,
                )
            }
            KagiriPrimaryButton(
                text = if (busy) "Logging in\u2026" else "Log in to ${tracker.displayName}",
                onClick = {
                    if (!busy) {
                        onBusyChange(true)
                        onError(null)
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                TrackerAuthClient(authStore)
                                    .loginCredentialsBlocking(tracker, username, password)
                            }
                            onBusyChange(false)
                            result.fold(
                                onSuccess = { session ->
                                    password = ""
                                    onConnected(
                                        "Connected to ${tracker.displayName}" +
                                            session.username.takeIf { it.isNotBlank() }
                                                ?.let { " as $it" }.orEmpty() + ".",
                                    )
                                },
                                onFailure = {
                                    onError(it.message ?: "${tracker.displayName} login failed.")
                                },
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = username.isNotBlank() && password.isNotBlank() && !busy,
            )
        } else {
            if (metadata.needsClientId) {
                TrackerTextField(
                    value = clientId,
                    onValueChange = {
                        clientId = it
                        authStore.setUserClientId(tracker, it)
                    },
                    label = "Client ID",
                )
            }
            if (metadata.needsClientSecret) {
                TrackerTextField(
                    value = clientSecret,
                    onValueChange = {
                        clientSecret = it
                        authStore.setUserClientSecret(tracker, it)
                    },
                    label = "Client secret",
                    isPassword = true,
                    keyboardType = KeyboardType.Password,
                )
            }
            KagiriPrimaryButton(
                text = "Log in with ${tracker.displayName}",
                onClick = {
                    authStore.setUserClientId(tracker, clientId)
                    authStore.setUserClientSecret(tracker, clientSecret)
                    onError(null)
                    TrackerOAuth.buildAuthorizeUrl(authStore, tracker)
                        .onSuccess { url ->
                            onStatus("Opening ${tracker.displayName} login\u2026")
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                onError("No browser available to open ${tracker.displayName} login.")
                            }
                        }
                        .onFailure { onError(it.message) }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = clientId.isNotBlank() &&
                    (!metadata.needsClientSecret || clientSecret.isNotBlank()) && !busy,
            )
            if (metadata.needsAccessToken) {
                TrackerTextField(
                    value = accessToken,
                    onValueChange = { accessToken = it },
                    label = "Access token",
                    isPassword = true,
                    keyboardType = KeyboardType.Password,
                )
                KagiriSecondaryButton(
                    text = if (busy) "Logging in\u2026" else "Log in with access token",
                    onClick = {
                        if (accessToken.isBlank()) {
                            onError("Paste your ${tracker.displayName} access token.")
                        } else if (!busy) {
                            onBusyChange(true)
                            onError(null)
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    TrackerAuthClient(authStore)
                                        .loginWithTokenBlocking(tracker, accessToken)
                                }
                                onBusyChange(false)
                                result.fold(
                                    onSuccess = { session ->
                                        accessToken = ""
                                        onConnected(
                                            "Connected to ${tracker.displayName}" +
                                                session.username.takeIf { it.isNotBlank() }
                                                    ?.let { " as $it" }.orEmpty() + ".",
                                        )
                                    },
                                    onFailure = {
                                        onError(
                                            it.message ?: "${tracker.displayName} login failed.",
                                        )
                                    },
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (error != null) {
            Text(
                error,
                color = if (colors.isDark) Color(0xFFFFB4AB) else colors.danger,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) {
                    providerGradient(colors)
                } else {
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                },
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun providerGradient(colors: KagiriColors): Brush =
    if (colors.isDark) {
        Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary))
    } else {
        Brush.horizontalGradient(listOf(colors.primary, colors.indigo))
    }

@Composable
private fun TranslationHeader(onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 10.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                KagiriIcons.ArrowBack,
                contentDescription = "Back",
                tint = colors.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Column {
            Text(
                "Translation",
                color = colors.onSurface,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Providers, prompts and language pairs",
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun TranslationCard(
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit,
) {
    KagiriGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = contentPadding,
        borderWidth = 1.dp,
    ) {
        content()
    }
}

@Composable
private fun ProviderSectionTitle(title: String, subtitle: String? = null) {
    val colors = LocalKagiriColors.current
    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(
            title,
            color = colors.onSurface,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (subtitle != null) {
            Text(
                subtitle,
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun ProviderDivider(modifier: Modifier = Modifier) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.onSurface.copy(alpha = 0.06f)),
    )
}

@Composable
private fun TranslationSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalKagiriColors.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        label = "translationSwitchThumb",
    )
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (checked) {
                    providerGradient(colors)
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            colors.onSurface.copy(alpha = 0.2f),
                            colors.onSurface.copy(alpha = 0.2f),
                        ),
                    )
                },
            )
            .semantics { role = Role.Switch }
            .clickable { onCheckedChange(!checked) },
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 2.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0xFFF5F7FF)),
        )
    }
}

@Composable
private fun TranslationSegmentedTabs(
    tabs: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    KagiriGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(4.dp),
        borderWidth = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isSelected) {
                                providerGradient(colors)
                            } else {
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.Transparent),
                                )
                            },
                        )
                        .border(
                            1.dp,
                            if (isSelected) colors.cyan.copy(alpha = 0.3f) else Color.Transparent,
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { onSelect(tab) }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tab,
                        color = if (isSelected) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}


@Composable
private fun LimitSliderRow(
    title: String,
    description: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                color = colors.onSurface,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                valueText,
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
        Text(
            description,
            color = colors.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFF5F7FF),
                activeTrackColor = colors.indigo,
                inactiveTrackColor = colors.glassBorder,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// Preset selector: single-select chips, nothing is written until APPLY.
// A Custom current state starts with no chip selected.
@Composable
private fun LimitTemplateDialog(
    current: TranslationLimitTemplate?,
    onClose: () -> Unit,
    onApply: (TranslationLimitTemplate) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var selected by remember(current) { mutableStateOf(current) }
    KagiriGlassDialogOverlay(onDismiss = onClose, horizontalPadding = 20.dp, maxWidth = 350.dp) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(20.dp),
            borderWidth = 1.dp,
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 24.dp,
            tintAlpha = 0.52f,
            frostingAlphaFactor = 0.25f,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Limit Template",
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Select a preset to update Request timeout, Retry " +
                            "attempts, Characters per request, and Parallel requests.",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TranslationLimitTemplate.entries.forEach { template ->
                        FilterPill(
                            label = template.label,
                            selected = selected == template,
                            filledWhenSelected = true,
                            onClick = { selected = template },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onClose) {
                        Text("Cancel", color = colors.onSurfaceVariant)
                    }
                    TextButton(
                        onClick = { selected?.let(onApply) },
                        enabled = selected != null,
                    ) {
                        Text(
                            "APPLY",
                            color = if (selected != null) {
                                colors.cyan
                            } else {
                                colors.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingTranslationSegmented(
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val options = listOf(
        "off" to "Off",
        "translation_first" to "Translation first",
        "original_first" to "Original first",
    )
    KagiriGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(4.dp),
        borderWidth = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected ||
                    (value == "off" && selected !in options.map { it.first })
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isSelected) {
                                providerGradient(colors)
                            } else {
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.Transparent),
                                )
                            },
                        )
                        .border(
                            1.dp,
                            if (isSelected) {
                                colors.cyan.copy(alpha = 0.3f)
                            } else {
                                Color.Transparent
                            },
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { onSelect(value) }
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (isSelected) {
                            Color(0xFFF5F7FF)
                        } else {
                            colors.onSurfaceVariant
                        },
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Medium
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProviderField(
    label: String,
    helper: String? = null,
    trailingLabel: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = colors.onSurface,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
            if (trailingLabel != null) {
                Text(
                    trailingLabel,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
        content()
        if (helper != null) {
            Text(
                helper,
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 19.5.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun ProviderTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(999.dp),
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp = 44.dp,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalKagiriColors.current
    val textStyle = TextStyle(
        color = colors.onSurface,
        fontSize = 12.5.sp,
        fontFamily = FontFamily.Monospace,
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(shape)
            .background(colors.backgroundDeep.copy(alpha = 0.6f))
            .border(1.dp, colors.onSurface.copy(alpha = 0.14f), shape),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = textStyle,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 6,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = visualTransformation,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.cyan),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 14.dp,
                    end = if (trailing != null) 44.dp else 14.dp,
                    top = if (singleLine) 0.dp else 10.dp,
                    bottom = if (singleLine) 0.dp else 10.dp,
                ),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = textStyle.copy(
                                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
            },
        )
        if (trailing != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp),
            ) {
                trailing()
            }
        }
    }
}

@Composable
private fun ProviderDropdown(
    label: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    helper: String? = null,
) {
    val colors = LocalKagiriColors.current
    var expanded by remember { mutableStateOf(false) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val selectedLabel = options.firstOrNull { it.first == selectedKey }?.second
        ?: selectedKey
    ProviderField(label = label, helper = helper) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .onGloballyPositioned { fieldWidthPx = it.size.width }
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.backgroundDeep.copy(alpha = 0.6f))
                    .border(1.dp, colors.onSurface.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                    .clickable { expanded = true }
                    .padding(start = 14.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    selectedLabel,
                    color = colors.onSurface,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    KagiriIcons.ChevronDown,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = colors.glassFallback,
                shape = RoundedCornerShape(16.dp),
                modifier = if (fieldWidthPx > 0) {
                    Modifier.width(with(density) { fieldWidthPx.toDp() })
                } else {
                    Modifier
                },
            ) {
                options.forEach { (key, optionLabel) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                optionLabel,
                                color = colors.onSurface,
                                fontSize = 13.5.sp,
                            )
                        },
                        trailingIcon = if (key == selectedKey) {
                            {
                                Icon(
                                    KagiriIcons.Check,
                                    contentDescription = "Selected",
                                    tint = colors.cyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            expanded = false
                            onSelect(key)
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ApiKeysField(
    value: String,
    placeholder: String,
    helper: String,
    onValueChange: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var visible by remember { mutableStateOf(false) }
    ProviderField(label = "API keys (one per line)", helper = helper) {
        ProviderTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            shape = RoundedCornerShape(16.dp),
            singleLine = false,
            keyboardType = KeyboardType.Password,
            visualTransformation = if (visible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailing = {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { visible = !visible },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (visible) KagiriIcons.Eye else KagiriIcons.EyeOff,
                        contentDescription = if (visible) "Hide API keys" else "Show API keys",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
        )
    }
}

@Composable
private fun FallbackModelsField(
    models: List<String>,
    onModelsChange: (List<String>) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val filled = models.count { it.isNotBlank() }
    ProviderField(
        label = "Fallback models",
        trailingLabel = "$filled/5",
        helper = "Optional. Tried in order if the primary model fails (up to 5 models).",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            models.forEachIndexed { index, model ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProviderTextField(
                        value = model,
                        onValueChange = { updated ->
                            onModelsChange(models.toMutableList().also { it[index] = updated })
                        },
                        placeholder = "Fallback model",
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                onModelsChange(models.filterIndexed { i, _ -> i != index })
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.Close,
                            contentDescription = "Remove fallback model",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            if (models.size < 5) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.backgroundDeep.copy(alpha = 0.6f))
                        .border(
                            1.dp,
                            colors.onSurface.copy(alpha = 0.14f),
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { onModelsChange(models + "") }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
providerGradient(colors),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.Plus,
                            contentDescription = null,
                            tint = Color(0xFFF5F7FF),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        if (models.isEmpty()) {
                            "Add up to 5 fallback models..."
                        } else {
                            "Add another fallback model..."
                        },
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun TestProviderRow(
    title: String,
    helper: String,
    buttonText: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = colors.onSurface,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                helper,
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Box(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.onSurface.copy(alpha = if (enabled) 0.08f else 0.04f))
                .border(
                    1.dp,
                    colors.onSurface.copy(alpha = if (enabled) 0.16f else 0.08f),
                    RoundedCornerShape(999.dp),
                )
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                buttonText,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

private fun translationLanguageName(code: String): String =
    when (code.trim().lowercase()) {
        "", "auto" -> "Auto detect"
        "en" -> "English"
        "id" -> "Indonesian"
        "ja", "jp" -> "Japanese"
        "ko" -> "Korean"
        "zh" -> "Chinese"
        "ar" -> "Arabic"
        "es" -> "Spanish"
        "fr" -> "French"
        "ru" -> "Russian"
        else -> code.trim().uppercase()
    }

private fun translationLanguageOptions(
    current: String,
    includeAuto: Boolean,
): List<Pair<String, String>> {
    val base = listOf(
        "en" to "English",
        "id" to "Indonesian",
        "ja" to "Japanese",
        "ko" to "Korean",
        "zh" to "Chinese",
        "ar" to "Arabic",
        "es" to "Spanish",
        "fr" to "French",
        "ru" to "Russian",
    )
    val withAuto = if (includeAuto) listOf("auto" to "Auto detect") + base else base
    val code = current.trim().lowercase()
    return if (code.isBlank() || withAuto.any { it.first == code }) {
        withAuto
    } else {
        withAuto + (code to translationLanguageName(code))
    }
}

@Composable
private fun SmallChip(label: String, background: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(label, color = textColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun directoryBytes(file: java.io.File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    return file.listFiles()?.sumOf { directoryBytes(it) } ?: 0L
}

private fun formatModelSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
