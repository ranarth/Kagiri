package ranarth.kagiri.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import ranarth.kagiri.auth.TrackerAuthKind
import ranarth.kagiri.auth.TrackerAuthStore
import ranarth.kagiri.auth.TrackerId
import ranarth.kagiri.auth.TrackerOAuth
import ranarth.kagiri.core.KagiriSettingsStore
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
fun GlossarySettingsScreen(
    items: List<GlossaryItemUi>,
    books: List<ranarth.kagiri.ui.SampleBookUi> = emptyList(),
    pairLabel: String = "English \u2192 Indonesian",
    onAddTerm: (GlossaryItemUi) -> Unit,
    onDeleteTerm: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var tab by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<GlossaryItemUi?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addBookId by remember { mutableStateOf<Long?>(null) }

    val bookItems = items.filter { it.bookId != null }
    val globalItems = items.filter { it.bookId == null }
    val visibleItems = when (tab) {
        "Global" -> globalItems
        "Per book" -> bookItems
        else -> items
    }.filter {
        search.isBlank() ||
            it.sourceTerm.contains(search, ignoreCase = true) ||
            it.targetTerm.contains(search, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Glossary", onBack)
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = KagiriDimens.PageMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ACTIVE GLOBAL PAIR", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(pairLabel, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Default language pair for global terms", color = colors.onSurfaceVariant, fontSize = 11.sp)
                    }
                    SmallChip("Active", colors.secondaryContainer, colors.cyan)
                }
            }
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    SegmentTab("All", tab == "All", { tab = "All" }, Modifier.weight(1f))
                    SegmentTab("Global (${globalItems.size})", tab == "Global", { tab = "Global" }, Modifier.weight(1f))
                    SegmentTab("Per book (${bookItems.size})", tab == "Per book", { tab = "Per book" }, Modifier.weight(1f))
                }
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search book title or glossary term...", color = colors.onSurfaceVariant) },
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
                if (tab == "Per book") {
                    item {
                        Text("Per-book Glossary", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Tap a book to add terms that override global rules.", color = colors.onSurfaceVariant, fontSize = 11.sp)
                    }
                    if (books.isEmpty()) {
                        item { Text("No books in your library yet.", color = colors.onSurfaceVariant, fontSize = 12.sp) }
                    }
                    items(books, key = { it.id }) { book ->
                        val count = bookItems.count { it.bookId == book.dbId }
                        KagiriGlassSurface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                addBookId = book.dbId.takeIf { it != 0L }
                                showAddDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(book.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("${book.source} \u00b7 $count terms", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                }
                                Icon(KagiriIcons.Plus, contentDescription = "Add term for this book", tint = colors.cyan, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (visibleItems.isEmpty() && tab != "Per book") {
                    item {
                        Text("No terms yet. Add a term to keep names and terms consistent.", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                items(visibleItems, key = { it.id }) { entry ->
                    KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${entry.sourceTerm} \u2192 ${entry.targetTerm.ifBlank { "(keep as is)" }}",
                                    color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallChip(entry.pairLabel, colors.secondaryContainer, colors.cyan)
                                    SmallChip(if (entry.bookId == null) "Global" else "Per book", colors.glassSurface, colors.onSurfaceVariant)
                                    if (entry.caseSensitive) SmallChip("Case-sensitive", colors.glassSurface, colors.onSurfaceVariant)
                                }
                                if (entry.note.isNotBlank()) Text(entry.note, color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Edit", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { editing = entry })
                                Icon(KagiriIcons.Trash, contentDescription = "Delete term", tint = colors.danger,
                                    modifier = Modifier.size(20.dp).clickable { onDeleteTerm(entry.id) })
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = KagiriDimens.PageMargin, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KagiriPrimaryButton(text = "Add term", onClick = { addBookId = null; showAddDialog = true }, modifier = Modifier.weight(1f))
            KagiriSecondaryButton(text = "Close", onClick = onBack, modifier = Modifier.weight(1f))
        }
    }

    val dialogItem = editing
    if (showAddDialog || dialogItem != null) {
        var sourceTerm by remember(dialogItem?.id, showAddDialog) { mutableStateOf(dialogItem?.sourceTerm.orEmpty()) }
        var targetTerm by remember(dialogItem?.id, showAddDialog) { mutableStateOf(dialogItem?.targetTerm.orEmpty()) }
        var note by remember(dialogItem?.id, showAddDialog) { mutableStateOf(dialogItem?.note.orEmpty()) }
        var keepAsIs by remember(dialogItem?.id, showAddDialog) { mutableStateOf(dialogItem != null && dialogItem.targetTerm.isBlank()) }
        var caseSensitive by remember(dialogItem?.id, showAddDialog) { mutableStateOf(dialogItem?.caseSensitive ?: false) }
        var sourceLang by remember(dialogItem?.id, showAddDialog) { mutableStateOf(dialogItem?.sourceLang ?: "en") }
        var targetLang by remember(dialogItem?.id, showAddDialog) { mutableStateOf(dialogItem?.targetLang ?: "id") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false; editing = null },
            title = { Text(if (dialogItem == null) "Add term" else "Edit term") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LANGUAGE PAIR \u00b7 ${sourceLang.uppercase()} \u2192 ${targetLang.uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("en", "id", "ja", "zh", "ko").forEach { code ->
                            FilterPill(label = code.uppercase(), selected = sourceLang == code, onClick = { sourceLang = code })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("id", "en").forEach { code ->
                            FilterPill(label = code.uppercase(), selected = targetLang == code, onClick = { targetLang = code })
                        }
                    }
                    OutlinedTextField(value = sourceTerm, onValueChange = { sourceTerm = it }, label = { Text("Term") }, singleLine = true)
                    OutlinedTextField(
                        value = targetTerm, onValueChange = { targetTerm = it },
                        label = { Text("Replacement (optional)") },
                        placeholder = { Text("Leave blank to keep as is") },
                        singleLine = true, enabled = !keepAsIs,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Keep as is", fontSize = 14.sp)
                        Switch(checked = keepAsIs, onCheckedChange = { keepAsIs = it; if (it) targetTerm = "" })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Case-sensitive", fontSize = 14.sp)
                        Switch(checked = caseSensitive, onCheckedChange = { caseSensitive = it })
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Context note (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (sourceTerm.isNotBlank()) {
                            onAddTerm(
                                GlossaryItemUi(
                                    id = dialogItem?.id ?: 0L,
                                    bookId = dialogItem?.bookId ?: addBookId,
                                    sourceTerm = sourceTerm.trim(),
                                    targetTerm = if (keepAsIs) "" else targetTerm.trim(),
                                    pairLabel = "",
                                    type = dialogItem?.type ?: "Term",
                                    note = note.trim(),
                                    sourceLang = sourceLang,
                                    targetLang = targetLang,
                                    caseSensitive = caseSensitive,
                                ),
                            )
                            showAddDialog = false
                            editing = null
                        }
                    },
                ) { Text("Save term") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false; editing = null }) { Text("Close") }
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
        "openai_compatible" to "OpenAI-compatible API",
    )
    var selectedProvider by remember {
        mutableStateOf(
            when (settingsStore.translationProvider.trim().lowercase()) {
                "cloud", "google_cloud", "google cloud translation" -> "google_cloud"
                "advance", "google_advance", "google translate advance" -> "google_advance"
                "openai", "openai_compatible", "llm", "openai-compatible api",
                "openai-compatible (llm)" -> "openai_compatible"
                else -> "google"
            },
        )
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
    var showPairEditor by remember { mutableStateOf(false) }
    var pagesAhead by remember { mutableIntStateOf(settingsStore.pagesAhead) }
    var translationEnabled by remember { mutableStateOf(settingsStore.translationEnabled) }
    var fallbackProvider by remember {
        mutableStateOf(
            when (settingsStore.translationFallbackProvider.trim().lowercase()) {
                "google", "google_translate", "gtx" -> "google"
                "cloud", "google_cloud" -> "google_cloud"
                "advance", "google_advance" -> "google_advance"
                "openai", "openai_compatible", "llm" -> "openai_compatible"
                else -> "off"
            }.takeUnless { it == selectedProvider } ?: "off",
        )
    }
    var endpoint by remember { mutableStateOf(settingsStore.translationEndpoint) }
    var modelName by remember { mutableStateOf(settingsStore.translationModel) }
    var fallbackModelList by remember {
        mutableStateOf(
            settingsStore.translationFallbackModels.lineSequence()
                .map { it.trim() }.filter { it.isNotEmpty() }.take(5).toList(),
        )
    }
    var responsePath by remember { mutableStateOf(settingsStore.translationResponsePath) }
    var deepThinkingLevel by remember { mutableStateOf(settingsStore.deepThinkingLevel) }
    var tuningJson by remember { mutableStateOf(settingsStore.translationTuningJson) }
    var mangaMode by remember { mutableStateOf(settingsStore.mangaTranslationMode) }
    var showDeleteVisionDialog by remember { mutableStateOf(false) }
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
                            "openai_compatible" -> endpoint.isNotBlank() && modelName.isNotBlank()
                            "google_cloud", "google_advance" -> apiKeys.isNotBlank()
                            else -> true
                        }
                        val testTitle = if (selectedProvider == "openai_compatible") {
                            "Test model"
                        } else {
                            "Test provider"
                        }
                        val testHelper = when {
                            isTesting -> "Testing\u2026"
                            selectedProvider == "openai_compatible" && !testReady ->
                                "Set the endpoint and model first"
                            selectedProvider != "google" && !testReady ->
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
                                                        settingsStore.translationEndpoint = it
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
                                                        settingsStore.translationModel = it
                                                    },
                                                    placeholder = "deepseek-chat",
                                                )
                                            }
                                            ProviderDivider()
                                            FallbackModelsField(
                                                models = fallbackModelList,
                                                onModelsChange = { models ->
                                                    fallbackModelList = models
                                                    settingsStore.translationFallbackModels =
                                                        models.map { it.trim() }
                                                            .filter { it.isNotEmpty() }
                                                            .joinToString("\n")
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
                                                        settingsStore.translationResponsePath = it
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
                                        "google_cloud" -> {
                                            ApiKeysField(
                                                value = apiKeys,
                                                placeholder = "AIza...",
                                                helper = "Your own Google Cloud Translation key. Several keys " +
                                                    "are rotated round-robin when rate limits are hit.",
                                                onValueChange = {
                                                    apiKeys = it
                                                    settingsStore.setTranslationApiKeysFor(selectedProvider, it)
                                                },
                                            )
                                        }
                                        "google_advance" -> {
                                            ApiKeysField(
                                                value = apiKeys,
                                                placeholder = "API key",
                                                helper = "Several keys are rotated round-robin when rate limits are hit.",
                                                onValueChange = {
                                                    apiKeys = it
                                                    settingsStore.setTranslationApiKeysFor(selectedProvider, it)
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
                }
                "Setup" -> {
                    item {
                        var prompt by remember { mutableStateOf(settingsStore.translationPrompt) }
                        var englishNames by remember { mutableStateOf(settingsStore.promptEnglishNames) }
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Translation Prompt", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    FilterPill(label = "Reset", selected = false, onClick = { prompt = ""; settingsStore.translationPrompt = "" })
                                }
                                Text("The instruction sent with every batch of paragraphs. Placeholders: {source_language}, {target_language}", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                OutlinedTextField(value = prompt, onValueChange = { prompt = it; settingsStore.translationPrompt = it },
                                    placeholder = { Text("Default prompt", color = colors.onSurfaceVariant) }, minLines = 3, shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.cyan, unfocusedBorderColor = colors.glassBorder, focusedTextColor = colors.onSurface, unfocusedTextColor = colors.onSurface),
                                    modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("English language names in prompt", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("Use \"Chinese\" or \"Japanese\" instead of localized names", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                    Switch(checked = englishNames, onCheckedChange = { englishNames = it; settingsStore.promptEnglishNames = it })
                                }
                            }
                        }
                    }
                    item {
                        var timeout by remember { mutableIntStateOf(settingsStore.translationTimeoutSeconds) }
                        var retries by remember { mutableIntStateOf(settingsStore.translationRetryAttempts) }
                        var chars by remember { mutableIntStateOf(settingsStore.translationCharsPerRequest) }
                        var parallel by remember { mutableIntStateOf(settingsStore.translationParallelRequests) }
                        var template by remember { mutableStateOf(settingsStore.limitTemplate) }
                        var readingMode by remember { mutableStateOf(settingsStore.readingTranslationMode) }
                        fun applyTemplate(name: String, t: Int, r: Int, c: Int, par: Int) {
                            template = name; timeout = t; retries = r; chars = c; parallel = par
                            settingsStore.limitTemplate = name
                            settingsStore.translationTimeoutSeconds = t
                            settingsStore.translationRetryAttempts = r
                            settingsStore.translationCharsPerRequest = c
                            settingsStore.translationParallelRequests = par
                        }
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Request limits", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("Batching, retries and concurrency", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                Text("Request timeout: $timeout s", color = colors.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(60, 180, 500, 600).forEach { value ->
                                        FilterPill(label = "${value}s", selected = timeout == value, onClick = { timeout = value; settingsStore.translationTimeoutSeconds = value })
                                    }
                                }
                                Text("Retry attempts: $retries", color = colors.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 4, 6, 10).forEach { value ->
                                        FilterPill(label = "$value", selected = retries == value, onClick = { retries = value; settingsStore.translationRetryAttempts = value })
                                    }
                                }
                                Text("Characters per request: ${if (chars == 0) "Auto" else chars}", color = colors.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0, 1000, 3000).forEach { value ->
                                        FilterPill(label = if (value == 0) "Auto" else "$value", selected = chars == value, onClick = { chars = value; settingsStore.translationCharsPerRequest = value })
                                    }
                                }
                                Text("Parallel requests: $parallel", color = colors.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 2, 3, 4).forEach { value ->
                                        FilterPill(label = "$value", selected = parallel == value, onClick = { parallel = value; settingsStore.translationParallelRequests = value })
                                    }
                                }
                                Text("Limit Template", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Choose a preset for timeout, retries, batch size and concurrency", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        Triple("Default", "180s \u00b7 6 retries \u00b7 Auto \u00b7 2 parallel", listOf(180, 6, 0, 2)),
                                        Triple("OpenRouter", "500s \u00b7 4 retries \u00b7 1000 chars \u00b7 2 parallel", listOf(500, 4, 1000, 2)),
                                        Triple("Gemini", "180s \u00b7 6 retries \u00b7 3000 chars \u00b7 3 parallel", listOf(180, 6, 3000, 3)),
                                        Triple("Paid API", "180s \u00b7 6 retries \u00b7 3000 chars \u00b7 4 parallel", listOf(180, 6, 3000, 4)),
                                        Triple("Slower FREE API", "600s \u00b7 4 retries \u00b7 1000 chars \u00b7 1 parallel", listOf(600, 4, 1000, 1)),
                                    ).forEach { (name, desc, values) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                                .background(if (template == name) colors.secondaryContainer.copy(alpha = 0.65f) else Color.Transparent)
                                                .border(0.75.dp, if (template == name) colors.activeBorder else colors.glassBorder, RoundedCornerShape(14.dp))
                                                .clickable { applyTemplate(name, values[0], values[1], values[2], values[3]) }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(name, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                Text(desc, color = colors.onSurfaceVariant, fontSize = 11.sp)
                                            }
                                            if (template == name) Icon(KagiriIcons.Check, contentDescription = "Selected", tint = colors.cyan, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text("Translation while reading", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("off" to "Off", "translation_first" to "Translation first", "original_first" to "Original first").forEach { (value, label) ->
                                        FilterPill(label = label, selected = readingMode == value, onClick = { readingMode = value; settingsStore.readingTranslationMode = value })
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
                TextButton(onClick = {
                    scope.launch {
                        modelManager?.deleteAll()
                            ?: withContext(Dispatchers.IO) {
                                java.io.File(context.filesDir, "models").deleteRecursively()
                            }
                        modelManifest = null
                        modelStatuses = emptyList()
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
    val connectedCount = sessions.values.count { it != null }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Tracker", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Sync behavior", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("Choose when reading progress is sent", color = colors.onSurfaceVariant, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "after_reading" to "Update progress after reading",
                            "marked_read" to "Update when marked read",
                            "always" to "Always",
                        ).forEach { (value, label) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (syncMode == value) colors.secondaryContainer.copy(alpha = 0.65f) else Color.Transparent)
                                    .border(0.75.dp, if (syncMode == value) colors.activeBorder else colors.glassBorder, RoundedCornerShape(14.dp))
                                    .clickable { syncMode = value; settingsStore.trackerSyncMode = value }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                if (syncMode == value) Icon(KagiriIcons.Check, contentDescription = "Selected", tint = colors.cyan, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            "Progress is sent for titles linked from Book Detail to MyAnimeList, AniList, or MangaUpdates.",
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
            item {
                Text("Available trackers", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${TrackerId.entries.size} available \u00b7 $connectedCount connected",
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
                if (statusMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(statusMessage.orEmpty(), color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            items(TrackerId.entries) { tracker ->
                val session = sessions[tracker]
                var clientId by remember(tracker, refreshTick) {
                    mutableStateOf(authStore.userClientId(tracker))
                }
                var username by remember(tracker) { mutableStateOf("") }
                var password by remember(tracker) { mutableStateOf("") }
                var expanded by remember(tracker) { mutableStateOf(false) }
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.primary.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(tracker.badge, color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tracker.displayName, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    when {
                                        session == null && tracker.authKind == TrackerAuthKind.UNSUPPORTED ->
                                            "Login not implemented yet"
                                        session == null -> "Not connected"
                                        session.isExpired -> "Session expired, log in again"
                                        session.username.isNotBlank() -> "Connected as ${session.username}"
                                        else -> "Connected"
                                    },
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                            }
                            when {
                                session != null && !session.isExpired -> FilterPill(label = "Log out", selected = false, onClick = {
                                    authStore.clearSession(tracker)
                                    authStore.lastAuthMessage = ""
                                    statusMessage = "Disconnected from ${tracker.displayName}."
                                    refreshTick++
                                })
                                tracker.authKind == TrackerAuthKind.UNSUPPORTED -> FilterPill(
                                    label = "Log in",
                                    selected = false,
                                    onClick = {
                                        statusMessage = "${tracker.displayName} login is not implemented yet."
                                    },
                                )
                                else -> FilterPill(
                                    label = if (expanded) "Close" else "Log in",
                                    selected = expanded,
                                    onClick = { expanded = !expanded },
                                )
                            }
                        }
                        if (expanded && (session == null || session.isExpired) && tracker.authKind != TrackerAuthKind.UNSUPPORTED) {
                            when (tracker.authKind) {
                                TrackerAuthKind.OAUTH_PKCE, TrackerAuthKind.OAUTH_IMPLICIT -> {
                                    Text(
                                        "Kagiri does not bundle a ${tracker.displayName} client ID. Create your own API client with redirect URI ${tracker.redirectUri}, then paste its client ID here.",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                    OutlinedTextField(
                                        value = clientId,
                                        onValueChange = { clientId = it; authStore.setUserClientId(tracker, it) },
                                        label = { Text("Your ${tracker.displayName} client ID") },
                                        placeholder = { Text("Client ID", color = colors.onSurfaceVariant) },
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
                                        text = "Log in with ${tracker.displayName}",
                                        onClick = {
                                            TrackerOAuth.buildAuthorizeUrl(authStore, tracker)
                                                .onSuccess { url ->
                                                    statusMessage = "Opening ${tracker.displayName} login\u2026"
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                    }.onFailure {
                                                        statusMessage = "No browser available to open ${tracker.displayName} login."
                                                    }
                                                }
                                                .onFailure { error ->
                                                    statusMessage = error.message
                                                }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = clientId.isNotBlank(),
                                    )
                                }
                                TrackerAuthKind.CREDENTIALS -> {
                                    Text(
                                        "MangaUpdates uses your account username and password to create a session. Your password is sent only to MangaUpdates and is not stored.",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                    OutlinedTextField(
                                        value = username,
                                        onValueChange = { username = it },
                                        label = { Text("MangaUpdates username") },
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
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = { Text("MangaUpdates password") },
                                        singleLine = true,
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
                                    KagiriPrimaryButton(
                                        text = if (busyTracker == tracker) "Logging in\u2026" else "Log in to MangaUpdates",
                                        onClick = {
                                            if (busyTracker == null) {
                                                busyTracker = tracker
                                                scope.launch {
                                                    val result = withContext(Dispatchers.IO) {
                                                        TrackerAuthClient(authStore)
                                                            .loginMangaUpdatesBlocking(username, password)
                                                    }
                                                    password = ""
                                                    statusMessage = result.fold(
                                                        onSuccess = { "Connected to MangaUpdates as ${it.username}." },
                                                        onFailure = { it.message ?: "MangaUpdates login failed." },
                                                    )
                                                    busyTracker = null
                                                    refreshTick++
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = username.isNotBlank() && password.isNotBlank() && busyTracker == null,
                                    )
                                }
                                TrackerAuthKind.UNSUPPORTED -> Unit
                            }
                        }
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
