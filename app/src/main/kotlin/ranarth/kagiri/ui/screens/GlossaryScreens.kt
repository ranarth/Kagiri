package ranarth.kagiri.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import ranarth.kagiri.core.TranslationLanguages
import ranarth.kagiri.core.normalizeGlossaryLanguageCode
import ranarth.kagiri.core.translationLanguageName
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.components.BoundedAsyncImage
import ranarth.kagiri.ui.components.KagiriGlassDialogOverlay
import ranarth.kagiri.ui.components.kagiriSwitchColors
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.ui.tr

internal fun glossaryPairBadge(source: String, target: String): String {
    fun badge(code: String): String =
        if (code.equals("auto", ignoreCase = true)) {
            "Auto"
        } else {
            code.trim().uppercase()
        }
    return "${badge(source)} \u2192 ${badge(target)}"
}

internal fun glossaryItemMatchesSearch(item: GlossaryItemUi, search: String): Boolean =
    search.isBlank() ||
        item.sourceTerm.contains(search, ignoreCase = true) ||
        item.targetTerm.contains(search, ignoreCase = true) ||
        item.note.contains(search, ignoreCase = true) ||
        item.sourceLang.contains(search, ignoreCase = true) ||
        item.targetLang.contains(search, ignoreCase = true) ||
        translationLanguageName(item.sourceLang).contains(search, ignoreCase = true) ||
        translationLanguageName(item.targetLang).contains(search, ignoreCase = true) ||
        tr(translationLanguageName(item.sourceLang)).contains(search, ignoreCase = true) ||
        tr(translationLanguageName(item.targetLang)).contains(search, ignoreCase = true)

internal data class GlossaryPerBookEntry(
    val book: SampleBookUi,
    val terms: List<GlossaryItemUi>,
)

internal fun glossaryPerBookEntries(
    books: List<SampleBookUi>,
    bookItems: List<GlossaryItemUi>,
    search: String,
): List<GlossaryPerBookEntry> = books.mapNotNull { book ->
    val terms = bookItems.filter { it.bookId == book.dbId }
    if (terms.isEmpty()) return@mapNotNull null
    val visible = if (search.isBlank() || book.title.contains(search, ignoreCase = true)) {
        terms
    } else {
        terms.filter { glossaryItemMatchesSearch(it, search) }
    }
    visible.takeIf { it.isNotEmpty() }?.let { GlossaryPerBookEntry(book, it) }
}

@Composable
fun GlossarySettingsScreen(
    items: List<GlossaryItemUi>,
    books: List<SampleBookUi> = emptyList(),
    defaultSourceLang: String = "auto",
    defaultTargetLang: String = "id",
    onGlobalPairChange: (String, String) -> Unit = { _, _ -> },
    onAddTerm: (GlossaryItemUi) -> Unit,
    onDeleteTerm: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var tab by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<GlossaryItemUi?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var formBookId by remember { mutableStateOf<Long?>(null) }
    var formKey by remember { mutableStateOf(0) }
    var globalSourceLang by remember(defaultSourceLang) {
        mutableStateOf(normalizeGlossaryLanguageCode(defaultSourceLang, "auto"))
    }
    var globalTargetLang by remember(defaultTargetLang) {
        mutableStateOf(
            normalizeGlossaryLanguageCode(defaultTargetLang, "id")
                .takeUnless { it == "auto" } ?: "id",
        )
    }
    var pairPicker by remember { mutableStateOf<String?>(null) }

    val globalItems = items.filter { it.bookId == null }
    val bookItems = items.filter { it.bookId != null }
    fun matches(item: GlossaryItemUi): Boolean = glossaryItemMatchesSearch(item, search)
    val visibleGlobal = globalItems.filter(::matches)
    val perBookEntries = glossaryPerBookEntries(books, bookItems, search)
    val visiblePerBookTermCount = perBookEntries.sumOf { it.terms.size }

    fun openForm(item: GlossaryItemUi? = null, bookId: Long? = null) {
        editing = item
        formBookId = item?.bookId ?: bookId
        formKey += 1
        showForm = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    KagiriIcons.ArrowBack,
                    contentDescription = tr("Back"),
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column {
                Text(
                    "Glossary",
                    color = colors.onSurface,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    tr("Global & per-book translation terms"),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = KagiriDimens.PageMargin,
                end = KagiriDimens.PageMargin,
                top = 8.dp,
                bottom = 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tr("ACTIVE GLOBAL PAIR"),
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            GlossaryBadge(tr("Active"))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    KagiriIcons.Globe,
                                    contentDescription = null,
                                    tint = colors.cyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "${tr(translationLanguageName(globalSourceLang))} \u2192 " +
                                        tr(translationLanguageName(globalTargetLang)),
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(
                                modifier = Modifier.clickable { pairPicker = "source" },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    tr("Change pair"),
                                    color = colors.cyan,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Icon(
                                    KagiriIcons.ArrowLeftRight,
                                    contentDescription = null,
                                    tint = colors.cyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            tr("Default language pair for global terms"),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text(
                            tr("Search book title or glossary term..."),
                            color = colors.onSurfaceVariant,
                            fontSize = 13.5.sp,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            KagiriIcons.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = glossaryFieldColors(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                )
            }
            item {
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(4.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        GlossarySegment(tr("All"), tab == "All", { tab = "All" }, Modifier.weight(1f))
                        GlossarySegment(
                            "Global (${globalItems.size})",
                            tab == "Global",
                            { tab = "Global" },
                            Modifier.weight(1f),
                        )
                        GlossarySegment(
                            tr("Per book (%s)").format(perBookEntries.size),
                            tab == "Per book",
                            { tab = "Per book" },
                            Modifier.weight(1f),
                        )
                    }
                }
            }
            if (showForm) {
                item {
                    GlossaryTermFormCard(
                        key = formKey,
                        item = editing,
                        bookId = formBookId,
                        defaultSourceLang = globalSourceLang,
                        defaultTargetLang = globalTargetLang,
                        onSave = {
                            onAddTerm(it)
                            showForm = false
                            editing = null
                        },
                        onClose = {
                            showForm = false
                            editing = null
                        },
                    )
                }
            }
            if (tab != "Per book") {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                KagiriIcons.Globe,
                                contentDescription = null,
                                tint = colors.cyan,
                                modifier = Modifier.size(20.dp).padding(top = 2.dp),
                            )
                            Column {
                                Text(
                                    tr("Global Glossary"),
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    tr("Applies to all novels & manga unless overridden"),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    colors.primaryActionBrush(),
                                )
                                .border(1.dp, colors.cyan.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
                                .clickable { openForm() }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    KagiriIcons.Plus,
                                    contentDescription = null,
                                    tint = Color(0xFFF5F7FF),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    tr("Add global"),
                                    color = Color(0xFFF5F7FF),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                if (visibleGlobal.isEmpty()) {
                    item {
                        Text(
                            tr("No global terms yet."),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                items(visibleGlobal, key = { it.id }) { entry ->
                    GlossaryTermCard(
                        item = entry,
                        onEdit = { openForm(entry) },
                        onDelete = { onDeleteTerm(entry.id) },
                    )
                }
            }
            if (tab != "Global") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    KagiriIcons.BookOpen,
                                    contentDescription = null,
                                    tint = colors.cyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    tr("Per-book Glossary (%s)").format(perBookEntries.size),
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                if (visiblePerBookTermCount == 1) {
                                    tr("1 term total")
                                } else {
                                    tr("%s terms total").format(visiblePerBookTermCount)
                                },
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            tr("Tap a book to add terms that override global rules."),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(start = 30.dp),
                        )
                    }
                }
                if (perBookEntries.isEmpty()) {
                    item {
                        Text(
                            if (search.isBlank()) {
                                tr("No per-book terms yet.")
                            } else {
                                tr("No per-book terms match your search.")
                            },
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                items(perBookEntries, key = { it.book.id }) { entry ->
                    val book = entry.book
                    val count = entry.terms.size
                    KagiriGlassSurface(
                        modifier = Modifier.fillMaxWidth().clickable {
                            openForm(bookId = book.dbId.takeIf { it != 0L })
                        },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (book.coverUrl.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.glassSurface)
                                        .border(1.dp, colors.glassBorder, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        KagiriIcons.BookOpen,
                                        contentDescription = null,
                                        tint = colors.cyan,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                BoundedAsyncImage(
                                    data = book.coverUrl,
                                    widthPx = 192,
                                    heightPx = 288,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, colors.glassBorder, RoundedCornerShape(8.dp)),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    book.title,
                                    color = colors.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    book.source,
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlossaryPlainChip(
                                        if (count == 1) "1 term" else tr("%s terms").format(count),
                                    )
                                    val pairs = entry.terms
                                        .map { glossaryPairBadge(it.sourceLang, it.targetLang) }
                                        .distinct()
                                    GlossaryPlainChip(
                                        if (pairs.size == 1) {
                                            pairs.single()
                                        } else {
                                            "${pairs.first()} +${pairs.size - 1}"
                                        },
                                        mono = true,
                                    )
                                }
                            }
                            Icon(
                                KagiriIcons.ChevronRight,
                                contentDescription = tr("Add term for this book"),
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
        if (!showForm) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KagiriDimens.PageMargin, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KagiriPrimaryButton(
                    text = tr("Add term"),
                    onClick = { openForm() },
                    modifier = Modifier.weight(1f),
                )
                KagiriSecondaryButton(
                    text = tr("Close"),
                    onClick = onBack,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    when (pairPicker) {
        "source" -> GlossaryLanguagePickerOverlay(
            title = tr("Source language"),
            selectedCode = globalSourceLang,
            includeAuto = true,
            onSelect = { code ->
                globalSourceLang = code
                onGlobalPairChange(code, globalTargetLang)
                pairPicker = "target"
            },
            onDismiss = { pairPicker = null },
        )
        "target" -> GlossaryLanguagePickerOverlay(
            title = tr("Target language"),
            selectedCode = globalTargetLang,
            includeAuto = false,
            onSelect = { code ->
                globalTargetLang = code
                onGlobalPairChange(globalSourceLang, code)
                pairPicker = null
            },
            onDismiss = { pairPicker = null },
        )
    }
}

@Composable
internal fun GlossaryTermFormCard(
    key: Int = 0,
    item: GlossaryItemUi?,
    bookId: Long?,
    defaultSourceLang: String = "auto",
    defaultTargetLang: String = "id",
    onSave: (GlossaryItemUi) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var sourceTerm by remember(key, item?.id) { mutableStateOf(item?.sourceTerm.orEmpty()) }
    var targetTerm by remember(key, item?.id) { mutableStateOf(item?.targetTerm.orEmpty()) }
    var note by remember(key, item?.id) { mutableStateOf(item?.note.orEmpty()) }
    var keepAsIs by remember(key, item?.id) {
        mutableStateOf(item != null && item.targetTerm.isBlank())
    }
    var caseSensitive by remember(key, item?.id) {
        mutableStateOf(item?.caseSensitive ?: false)
    }
    var sourceLang by remember(key, item?.id) {
        mutableStateOf(
            normalizeGlossaryLanguageCode(
                item?.sourceLang ?: defaultSourceLang,
                "auto",
            ),
        )
    }
    var targetLang by remember(key, item?.id) {
        mutableStateOf(
            normalizeGlossaryLanguageCode(
                item?.targetLang ?: defaultTargetLang,
                "id",
            ).takeUnless { it == "auto" } ?: "id",
        )
    }
    var languagePicker by remember(key, item?.id) { mutableStateOf<String?>(null) }

    KagiriGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (item == null) tr("Add term") else tr("Edit term"),
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (bookId == null) {
                        tr("Global terms apply unless a per-book term overrides them.")
                    } else {
                        tr("Terms for this book only. They win over the global glossary.")
                    },
                    color = colors.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    tr("LANGUAGE PAIR"),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlossaryLanguageSelectorCard(
                        label = tr("Source language"),
                        code = sourceLang,
                        modifier = Modifier.weight(1f),
                        onClick = { languagePicker = "source" },
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurface)
                            .border(1.dp, colors.glassBorder, CircleShape)
                            .clickable(enabled = sourceLang != "auto") {
                                val oldSource = sourceLang
                                sourceLang = targetLang
                                targetLang = oldSource
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.ArrowLeftRight,
                            contentDescription = tr("Swap languages"),
                            tint = if (sourceLang != "auto") {
                                colors.cyan
                            } else {
                                colors.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    GlossaryLanguageSelectorCard(
                        label = tr("Target language"),
                        code = targetLang,
                        modifier = Modifier.weight(1f),
                        onClick = { languagePicker = "target" },
                    )
                }
            }
            GlossaryLabeledField(
                label = tr("Term"),
                value = sourceTerm,
                onValueChange = { sourceTerm = it },
                placeholder = tr("Original term"),
            )
            GlossaryLabeledField(
                label = tr("Replacement (optional)"),
                value = targetTerm,
                onValueChange = { targetTerm = it },
                placeholder = tr("Leave blank to keep as is"),
                enabled = !keepAsIs,
            )
            GlossarySwitchRow(
                label = tr("Keep as is"),
                checked = keepAsIs,
                onCheckedChange = {
                    keepAsIs = it
                    if (it) targetTerm = ""
                },
            )
            GlossarySwitchRow(
                label = tr("Case-sensitive"),
                checked = caseSensitive,
                onCheckedChange = { caseSensitive = it },
            )
            GlossaryLabeledField(
                label = tr("Context note (optional)"),
                value = note,
                onValueChange = { note = it },
                placeholder = tr("Why this term matters"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KagiriSecondaryButton(
                    text = tr("Close"),
                    onClick = onClose,
                    modifier = Modifier.weight(1f),
                )
                KagiriPrimaryButton(
                    text = tr("Save term"),
                    enabled = sourceTerm.isNotBlank(),
                    onClick = {
                        onSave(
                            GlossaryItemUi(
                                id = item?.id ?: 0L,
                                bookId = bookId,
                                sourceTerm = sourceTerm.trim(),
                                targetTerm = if (keepAsIs) "" else targetTerm.trim(),
                                pairLabel = glossaryPairBadge(sourceLang, targetLang),
                                type = item?.type ?: "Custom equivalent",
                                note = note.trim(),
                                sourceLang = sourceLang,
                                targetLang = targetLang,
                                caseSensitive = caseSensitive,
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    when (languagePicker) {
        "source" -> GlossaryLanguagePickerOverlay(
            title = tr("Source language"),
            selectedCode = sourceLang,
            includeAuto = true,
            onSelect = { code ->
                sourceLang = code
                languagePicker = null
            },
            onDismiss = { languagePicker = null },
        )
        "target" -> GlossaryLanguagePickerOverlay(
            title = tr("Target language"),
            selectedCode = targetLang,
            includeAuto = false,
            onSelect = { code ->
                targetLang = code
                languagePicker = null
            },
            onDismiss = { languagePicker = null },
        )
    }
}

@Composable
private fun GlossaryLanguageSelectorCard(
    label: String,
    code: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glassSurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            label,
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                tr(translationLanguageName(code)),
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                KagiriIcons.ChevronRight,
                contentDescription = tr("Choose %s").format(label),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            glossaryPairBadge(code, code).substringBefore(" \u2192"),
            color = colors.cyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
internal fun GlossaryLanguagePickerOverlay(
    title: String,
    selectedCode: String,
    includeAuto: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var search by remember(title) { mutableStateOf("") }
    val selected = normalizeGlossaryLanguageCode(selectedCode, "auto")
    val catalog = TranslationLanguages.filter { includeAuto || it.code != "auto" }
    val languages = if (catalog.any { it.code == selected }) {
        catalog
    } else {
        listOf(ranarth.kagiri.core.TranslationLanguage(selected, selected.uppercase())) +
            catalog
    }
    val visible = languages.filter {
        search.isBlank() ||
            it.name.contains(search, ignoreCase = true) ||
            tr(it.name).contains(search, ignoreCase = true) ||
            it.code.contains(search, ignoreCase = true)
    }

    KagiriGlassDialogOverlay(onDismiss = onDismiss) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(18.dp),
            borderWidth = 1.dp,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    title,
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text(
                            tr("Search languages"),
                            color = colors.onSurfaceVariant,
                            fontSize = 13.5.sp,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            KagiriIcons.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = glossaryFieldColors(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(visible, key = { it.code }) { language ->
                        val isSelected = language.code == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) {
                                        colors.cyan.copy(alpha = 0.12f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .clickable { onSelect(language.code) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "${tr(language.name)} (${language.code})",
                                color = if (isSelected) colors.cyan else colors.onSurface,
                                fontSize = 14.5.sp,
                                fontWeight = if (isSelected) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Medium
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    KagiriIcons.Check,
                                    contentDescription = null,
                                    tint = colors.cyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    if (visible.isEmpty()) {
                        item {
                            Text(
                                tr("No languages match."),
                                color = colors.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
                KagiriSecondaryButton(
                    text = tr("Close"),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun GlossaryTermCard(
    item: GlossaryItemUi,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    KagiriGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${item.sourceTerm} \u2192 ${item.targetTerm.ifBlank { item.sourceTerm }}",
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                GlossaryBadge(
                    glossaryPairBadge(item.sourceLang, item.targetLang),
                    mono = true,
                )
            }
            if (item.note.isNotBlank()) {
                Text(
                    item.note,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlossaryPlainChip(tr(item.type.ifBlank { "Custom equivalent" }))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlossaryIconButton(
                        icon = KagiriIcons.Pencil,
                        description = tr("Edit term"),
                        tint = colors.onSurfaceVariant,
                        background = colors.onSurface.copy(alpha = 0.06f),
                        border = colors.onSurface.copy(alpha = 0.10f),
                        onClick = onEdit,
                    )
                    GlossaryIconButton(
                        icon = KagiriIcons.Trash,
                        description = tr("Delete term"),
                        tint = colors.danger,
                        background = colors.danger.copy(alpha = 0.10f),
                        border = colors.danger.copy(alpha = 0.25f),
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GlossarySegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) {
                    colors.primaryActionBrush()
                } else {
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                },
            )
            .border(
                1.dp,
                if (selected) colors.cyan.copy(alpha = 0.30f) else Color.Transparent,
                RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun GlossaryBadge(label: String, mono: Boolean = false) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.cyan.copy(alpha = 0.12f))
            .border(1.dp, colors.cyan.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        Text(
            label,
            color = colors.cyan,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        )
    }
}

@Composable
private fun GlossaryPlainChip(label: String, mono: Boolean = false) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.onSurface.copy(alpha = 0.06f))
            .border(1.dp, colors.onSurface.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        Text(
            label,
            color = colors.onSurfaceVariant,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        )
    }
}

@Composable
private fun GlossaryIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    background: Color,
    border: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun GlossaryLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean = true,
) {
    val colors = LocalKagiriColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label,
            color = colors.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(placeholder, color = colors.onSurfaceVariant, fontSize = 13.5.sp)
            },
            singleLine = true,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            colors = glossaryFieldColors(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        )
    }
}

@Composable
private fun GlossarySwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glassSurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            color = colors.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = kagiriSwitchColors(),
        )
    }
}

@Composable
private fun glossaryFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalKagiriColors.current.cyan.copy(alpha = 0.55f),
    unfocusedBorderColor = LocalKagiriColors.current.glassBorder,
    disabledBorderColor = LocalKagiriColors.current.glassBorder.copy(alpha = 0.55f),
    focusedTextColor = LocalKagiriColors.current.onSurface,
    unfocusedTextColor = LocalKagiriColors.current.onSurface,
    disabledTextColor = LocalKagiriColors.current.onSurfaceVariant,
    focusedContainerColor = LocalKagiriColors.current.glassSurface,
    unfocusedContainerColor = LocalKagiriColors.current.glassSurface,
    disabledContainerColor = LocalKagiriColors.current.glassSurface.copy(alpha = 0.30f),
    cursorColor = LocalKagiriColors.current.cyan,
)
