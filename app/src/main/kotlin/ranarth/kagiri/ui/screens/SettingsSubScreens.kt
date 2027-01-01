package ranarth.kagiri.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.network.DohProvider
import ranarth.kagiri.network.DohValidationResult
import ranarth.kagiri.network.DohValidator
import ranarth.kagiri.ui.DownloadItemUi
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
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
        Text(title, color = colors.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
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
        }
    }
}

@Composable
fun GlossarySettingsScreen(
    items: List<GlossaryItemUi>,
    onAddTerm: (GlossaryItemUi) -> Unit,
    onDeleteTerm: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var showGlobal by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val bookItems = items.filter { it.bookId != null }
    val globalItems = items.filter { it.bookId == null }
    val visibleItems = (if (showGlobal) globalItems else bookItems).filter {
        search.isBlank() ||
            it.sourceTerm.contains(search, ignoreCase = true) ||
            it.targetTerm.contains(search, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Glossary", onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = KagiriDimens.PageMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Segmented This book (count) / Global (count)
            KagiriGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(4.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    SegmentTab(
                        label = "This book (${bookItems.size})",
                        selected = !showGlobal,
                        onClick = { showGlobal = false },
                        modifier = Modifier.weight(1f),
                    )
                    SegmentTab(
                        label = "Global (${globalItems.size})",
                        selected = showGlobal,
                        onClick = { showGlobal = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                text = if (showGlobal) "Global" else "Per-book",
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search glossary terms", color = colors.onSurfaceVariant) },
                leadingIcon = { Icon(KagiriIcons.Search, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.cyan.copy(alpha = 0.6f),
                    unfocusedBorderColor = colors.glassBorder,
                    focusedTextColor = colors.onSurface,
                    unfocusedTextColor = colors.onSurface,
                    focusedContainerColor = colors.glassSurface,
                    unfocusedContainerColor = colors.glassSurface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                if (visibleItems.isEmpty()) {
                    item {
                        Text(
                            text = if (showGlobal) {
                                "No global terms yet. Add a term to keep names and terms consistent."
                            } else {
                                "No per-book terms yet."
                            },
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                }
                items(visibleItems, key = { it.id }) { entry ->
                    KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${entry.sourceTerm} → ${entry.targetTerm.ifBlank { "(keep as is)" }}",
                                    color = colors.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallChip(entry.pairLabel, colors.secondaryContainer, colors.cyan)
                                    SmallChip(entry.type, colors.glassSurface, colors.onSurfaceVariant)
                                }
                                if (entry.note.isNotBlank()) {
                                    Text(entry.note, color = colors.onSurfaceVariant, fontSize = 12.sp)
                                }
                            }
                            Icon(
                                KagiriIcons.Trash,
                                contentDescription = "Delete term",
                                tint = colors.danger,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { onDeleteTerm(entry.id) },
                            )
                        }
                    }
                }
            }
        }

        // Footer buttons side by side in one row: Add term (left) and Close (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KagiriDimens.PageMargin, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KagiriPrimaryButton(
                text = "Add term",
                onClick = { showAddDialog = true },
                modifier = Modifier.weight(1f),
            )
            KagiriSecondaryButton(
                text = "Close",
                onClick = onBack,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showAddDialog) {
        var sourceTerm by remember { mutableStateOf("") }
        var targetTerm by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add glossary term") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sourceTerm, onValueChange = { sourceTerm = it }, label = { Text("Source") }, singleLine = true)
                    OutlinedTextField(
                        value = targetTerm,
                        onValueChange = { targetTerm = it },
                        label = { Text("Translation") },
                        placeholder = { Text("Leave blank to keep as is") },
                        singleLine = true,
                    )
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (sourceTerm.isNotBlank()) {
                            onAddTerm(
                                GlossaryItemUi(
                                    id = 0L,
                                    bookId = null,
                                    sourceTerm = sourceTerm.trim(),
                                    targetTerm = targetTerm.trim(),
                                    pairLabel = "",
                                    type = "Term",
                                    note = note.trim(),
                                ),
                            )
                            showAddDialog = false
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun TranslationSettingsScreen(
    settingsStore: KagiriSettingsStore,
    onTestTranslate: suspend (String) -> Result<String>,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf("Provider & API") }
    val providers = listOf(
        "google" to "Google Translate",
        "google_cloud" to "Google Cloud Translation",
        "google_advance" to "Google Translate Advance",
    )
    var selectedProvider by remember {
        mutableStateOf(
            providers.firstOrNull { (key, label) ->
                key == settingsStore.translationProvider || label == settingsStore.translationProvider
            }?.first ?: providers.first().first,
        )
    }
    var sourceLang by remember {
        mutableStateOf(settingsStore.translationSourceLang.takeUnless { it.isBlank() || it == "auto" } ?: "")
    }
    var targetLang by remember { mutableStateOf(settingsStore.translationTargetLang) }
    var apiKeys by remember { mutableStateOf(settingsStore.translationApiKeys) }
    var deepThinking by remember { mutableStateOf(settingsStore.deepThinking) }
    var translationTuning by remember { mutableStateOf(settingsStore.translationTuning) }
    var pagesAhead by remember { mutableIntStateOf(2) }
    var showDeleteVisionDialog by remember { mutableStateOf(false) }
    var testInput by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testError by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    val ocrLanguages = listOf(
        Triple("Japanese", "JP", true),
        Triple("English", "EN", true),
        Triple("Chinese", "ZH", false),
        Triple("Korean", "KO", false),
    )

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Translation", onBack)

        LazyRow(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(listOf("Provider & API", "Manga", "Setup")) { tab ->
                FilterPill(label = tab, selected = activeTab == tab, onClick = { activeTab = tab })
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                "Provider & API" -> {
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Provider", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                providers.forEach { (providerKey, provider) ->
                                    val selected = selectedProvider == providerKey
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) colors.secondaryContainer.copy(alpha = 0.65f) else Color.Transparent)
                                            .border(0.75.dp, if (selected) colors.activeBorder else colors.glassBorder, RoundedCornerShape(14.dp))
                                            .clickable {
                                                selectedProvider = providerKey
                                                settingsStore.translationProvider = providerKey
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(provider, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        if (selected) Icon(KagiriIcons.Check, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Languages", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Source language", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    OutlinedTextField(
                                        value = sourceLang,
                                        onValueChange = {
                                            sourceLang = it
                                            settingsStore.translationSourceLang = it.trim().ifBlank { "auto" }
                                        },
                                        placeholder = { Text("Auto detect", color = colors.onSurfaceVariant) },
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
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterPill(
                                            label = "Auto detect",
                                            selected = sourceLang.isBlank(),
                                            onClick = {
                                                sourceLang = ""
                                                settingsStore.translationSourceLang = "auto"
                                            },
                                        )
                                        listOf("en", "id", "ja").forEach { code ->
                                            FilterPill(
                                                label = code.uppercase(),
                                                selected = sourceLang == code,
                                                onClick = {
                                                    sourceLang = code
                                                    settingsStore.translationSourceLang = code
                                                },
                                            )
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Target language", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    OutlinedTextField(
                                        value = targetLang,
                                        onValueChange = {
                                            targetLang = it
                                            settingsStore.translationTargetLang = it.trim()
                                        },
                                        placeholder = { Text("id", color = colors.onSurfaceVariant) },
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
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("id", "en").forEach { code ->
                                            FilterPill(
                                                label = code.uppercase(),
                                                selected = targetLang == code,
                                                onClick = {
                                                    targetLang = code
                                                    settingsStore.translationTargetLang = code
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("API keys", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "One key per line. Used by Google Cloud Translation with your own key.",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                                OutlinedTextField(
                                    value = apiKeys,
                                    onValueChange = {
                                        apiKeys = it
                                        settingsStore.translationApiKeys = it
                                    },
                                    placeholder = { Text("API keys (one per line)", color = colors.onSurfaceVariant) },
                                    minLines = 2,
                                    visualTransformation = PasswordVisualTransformation(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.cyan,
                                        unfocusedBorderColor = colors.glassBorder,
                                        focusedTextColor = colors.onSurface,
                                        unfocusedTextColor = colors.onSurface,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Deep Thinking", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("Let the provider think longer before translating", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = deepThinking,
                                        onCheckedChange = {
                                            deepThinking = it
                                            settingsStore.deepThinking = it
                                        },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Translation Tuning", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("Tune wording for a more natural result", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = translationTuning,
                                        onCheckedChange = {
                                            translationTuning = it
                                            settingsStore.translationTuning = it
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Test translation", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                OutlinedTextField(
                                    value = testInput,
                                    onValueChange = { testInput = it },
                                    placeholder = { Text("Text to translate", color = colors.onSurfaceVariant) },
                                    minLines = 2,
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
                                    text = if (isTesting) "Translating..." else "Test translation",
                                    onClick = {
                                        if (!isTesting && testInput.isNotBlank()) {
                                            isTesting = true
                                            testResult = null
                                            testError = null
                                            scope.launch {
                                                onTestTranslate(testInput.trim())
                                                    .onSuccess { testResult = it }
                                                    .onFailure { testError = it.message ?: "Translation failed." }
                                                isTesting = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !isTesting && testInput.isNotBlank(),
                                )
                                if (testResult != null) {
                                    Text(testResult.orEmpty(), color = colors.onSurface, fontSize = 14.sp)
                                }
                                if (testError != null) {
                                    Text(testError.orEmpty(), color = colors.danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                                        val shape = RoundedCornerShape(14.dp)
                                        Row(
                                            modifier = Modifier
                                                .clip(shape)
                                                .background(
                                                    if (downloaded) {
                                                        Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary))
                                                    } else {
                                                        Brush.horizontalGradient(listOf(colors.glassSurface.copy(alpha = 0.35f), colors.glassSurface.copy(alpha = 0.35f)))
                                                    },
                                                )
                                                .border(0.75.dp, if (downloaded) colors.activeBorder else colors.glassBorder, shape)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (downloaded) {
                                                Icon(KagiriIcons.Check, contentDescription = name, tint = colors.cyan, modifier = Modifier.size(14.dp))
                                            }
                                            Text(code, color = if (downloaded) Color(0xFFF5F7FF) else colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                Text("Pages ahead: $pagesAhead", color = colors.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 2, 3, 4).forEach { count ->
                                        FilterPill(label = "$count", selected = pagesAhead == count, onClick = { pagesAhead = count })
                                    }
                                }
                            }
                        }
                    }
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Rendered Page Cache", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("WebP cache \u00b7 300 MB cap, 15d expiry", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                        }
                    }
                }
                "Setup" -> {
                    item {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            var selectedPreset by remember { mutableStateOf("Balanced") }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Limit Template", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("Presets for requests, context budget, and fallback models.", color = colors.onSurfaceVariant, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Conservative", "Balanced", "Fast").forEach { preset ->
                                        FilterPill(label = preset, selected = selectedPreset == preset, onClick = { selectedPreset = preset })
                                    }
                                }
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
    }

    if (showDeleteVisionDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteVisionDialog = false },
            title = { Text("Delete Kagiri Vision?") },
            text = { Text("Removes downloaded ONNX core engine and OCR packages. Translations and glossary terms are kept.") },
            confirmButton = {
                TextButton(onClick = { showDeleteVisionDialog = false }) { Text("Delete") }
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
) {
    val colors = LocalKagiriColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Downloads", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (items.any { it.status == "COMPLETED" }) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Queue (${items.size})",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FilterPill(label = "Clear completed", selected = false, onClick = onClearCompleted)
                    }
                }
            }
            if (items.isEmpty()) {
                item {
                    KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(KagiriIcons.Download, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(40.dp))
                            Text(
                                "Nothing downloaded yet",
                                color = colors.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Chapters you download will appear here.",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            items(items, key = { it.id }) { item ->
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.bookTitle, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(item.chapterTitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                            Icon(
                                KagiriIcons.Trash,
                                contentDescription = "Remove download",
                                tint = colors.danger,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { onRemoveDownload(item.id) },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (item.status == "COMPLETED") "Completed" else item.status,
                                color = if (item.status == "COMPLETED") colors.success else colors.cyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text("${item.progressPercent}%", color = colors.onSurfaceVariant, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.glassBorder),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(item.progressPercent.coerceIn(0, 100) / 100f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (item.status == "COMPLETED") {
                                            Brush.horizontalGradient(listOf(colors.success, colors.success))
                                        } else {
                                            Brush.horizontalGradient(listOf(colors.indigo, colors.cyan))
                                        },
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrackerSettingsScreen(onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    val trackers = listOf(
        Triple("AniList", "kagiri://auth/anilist", BuildConfig.ANILIST_CLIENT_ID.isNotBlank()),
        Triple("MyAnimeList", "kagiri://auth/myanimelist", BuildConfig.MAL_CLIENT_ID.isNotBlank()),
        Triple("MangaUpdates", "kagiri://auth/mangaupdates", BuildConfig.MANGAUPDATES_CLIENT_ID.isNotBlank()),
    )

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Tracker", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "OAuth Client IDs are injected only from local.properties or Actions Secrets via BuildConfig.",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
            items(trackers) { (name, redirectUri, isConfigured) ->
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            SmallChip(
                                label = if (isConfigured) "Ready" else "Not configured",
                                background = if (isConfigured) colors.secondaryContainer else colors.glassFallback,
                                textColor = if (isConfigured) colors.cyan else colors.onSurfaceVariant,
                            )
                        }
                        Text("Redirect: $redirectUri", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }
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
                    Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary))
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
