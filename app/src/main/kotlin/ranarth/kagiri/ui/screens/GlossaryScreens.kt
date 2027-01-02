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
import androidx.compose.material3.SwitchDefaults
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
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors

private val glossaryPairs = listOf(
    Triple("en", "id", "English \u2192 Indonesian"),
    Triple("ja", "id", "Japanese \u2192 Indonesian"),
    Triple("zh", "id", "Chinese \u2192 Indonesian"),
    Triple("ko", "id", "Korean \u2192 Indonesian"),
    Triple("id", "en", "Indonesian \u2192 English"),
    Triple("en", "en", "English \u2192 English"),
)

private fun glossaryPairLabel(source: String, target: String): String =
    glossaryPairs.firstOrNull { it.first == source && it.second == target }?.third
        ?: "${source.uppercase()} \u2192 ${target.uppercase()}"

@Composable
fun GlossarySettingsScreen(
    items: List<GlossaryItemUi>,
    books: List<SampleBookUi> = emptyList(),
    pairLabel: String = "English \u2192 Indonesian",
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

    val globalItems = items.filter { it.bookId == null }
    val bookItems = items.filter { it.bookId != null }
    fun matches(item: GlossaryItemUi): Boolean =
        search.isBlank() ||
            item.sourceTerm.contains(search, ignoreCase = true) ||
            item.targetTerm.contains(search, ignoreCase = true) ||
            item.note.contains(search, ignoreCase = true)
    val visibleGlobal = globalItems.filter(::matches)
    val visibleBooks = books.filter {
        search.isBlank() || it.title.contains(search, ignoreCase = true) ||
            bookItems.any { item -> item.bookId == it.dbId && matches(item) }
    }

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
                    contentDescription = "Back",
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
                    "Global & per-book translation terms",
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
                                "ACTIVE GLOBAL PAIR",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            GlossaryBadge("Active")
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
                                    pairLabel,
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(
                                modifier = Modifier.clickable { openForm() },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "Change pair",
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
                            "Default language pair for global terms",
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
                            "Search book title or glossary term...",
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
                        GlossarySegment("All", tab == "All", { tab = "All" }, Modifier.weight(1f))
                        GlossarySegment(
                            "Global (${globalItems.size})",
                            tab == "Global",
                            { tab = "Global" },
                            Modifier.weight(1f),
                        )
                        GlossarySegment(
                            "Per book (${books.size})",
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
                                    "Global Glossary",
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Applies to all novels & manga unless overridden",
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
                                    Brush.horizontalGradient(
                                        listOf(colors.secondaryContainer, colors.primary),
                                    ),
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
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    "Add global",
                                    color = colors.onPrimary,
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
                            "No global terms yet.",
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
                                    "Per-book Glossary (${books.size})",
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                "${bookItems.size} terms total",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            "Tap a book to add terms that override global rules.",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(start = 30.dp),
                        )
                    }
                }
                if (visibleBooks.isEmpty()) {
                    item {
                        Text(
                            "No books in your library yet.",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                items(visibleBooks, key = { it.id }) { book ->
                    val count = bookItems.count { it.bookId == book.dbId }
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
                                AsyncImage(
                                    model = book.coverUrl,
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
                                    GlossaryPlainChip("$count terms")
                                    GlossaryPlainChip("EN \u2192 ID", mono = true)
                                }
                            }
                            Icon(
                                KagiriIcons.ChevronRight,
                                contentDescription = "Add term for this book",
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
                    text = "Add term",
                    onClick = { openForm() },
                    modifier = Modifier.weight(1f),
                )
                KagiriSecondaryButton(
                    text = "Close",
                    onClick = onBack,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun GlossaryTermFormCard(
    key: Int = 0,
    item: GlossaryItemUi?,
    bookId: Long?,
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
        mutableStateOf(item?.sourceLang?.takeIf { it != "auto" } ?: "en")
    }
    var targetLang by remember(key, item?.id) { mutableStateOf(item?.targetLang ?: "id") }
    var pairExpanded by remember(key, item?.id) { mutableStateOf(false) }

    KagiriGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (item == null) "Add term" else "Edit term",
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (bookId == null) {
                        "Global terms apply unless a per-book term overrides them."
                    } else {
                        "Terms for this book only. They win over the global glossary."
                    },
                    color = colors.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "LANGUAGE PAIR",
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.glassSurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(14.dp))
                        .clickable { pairExpanded = !pairExpanded }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        glossaryPairLabel(sourceLang, targetLang),
                        color = colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        KagiriIcons.ChevronRight,
                        contentDescription = "Change language pair",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (pairExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.glassSurface)
                            .border(1.dp, colors.glassBorder, RoundedCornerShape(14.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        glossaryPairs.forEach { pair ->
                            val selected = pair.first == sourceLang && pair.second == targetLang
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) {
                                            colors.cyan.copy(alpha = 0.12f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable {
                                        sourceLang = pair.first
                                        targetLang = pair.second
                                        pairExpanded = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    pair.third,
                                    color = if (selected) colors.cyan else colors.onSurface,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Medium
                                    },
                                )
                                if (selected) {
                                    Icon(
                                        KagiriIcons.Check,
                                        contentDescription = null,
                                        tint = colors.cyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            GlossaryLabeledField(
                label = "Term",
                value = sourceTerm,
                onValueChange = { sourceTerm = it },
                placeholder = "Original term",
            )
            GlossaryLabeledField(
                label = "Replacement (optional)",
                value = targetTerm,
                onValueChange = { targetTerm = it },
                placeholder = "Leave blank to keep as is",
                enabled = !keepAsIs,
            )
            GlossarySwitchRow(
                label = "Keep as is",
                checked = keepAsIs,
                onCheckedChange = {
                    keepAsIs = it
                    if (it) targetTerm = ""
                },
            )
            GlossarySwitchRow(
                label = "Case-sensitive",
                checked = caseSensitive,
                onCheckedChange = { caseSensitive = it },
            )
            GlossaryLabeledField(
                label = "Context note (optional)",
                value = note,
                onValueChange = { note = it },
                placeholder = "Why this term matters",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KagiriSecondaryButton(
                    text = "Close",
                    onClick = onClose,
                    modifier = Modifier.weight(1f),
                )
                KagiriPrimaryButton(
                    text = "Save term",
                    enabled = sourceTerm.isNotBlank(),
                    onClick = {
                        onSave(
                            GlossaryItemUi(
                                id = item?.id ?: 0L,
                                bookId = bookId,
                                sourceTerm = sourceTerm.trim(),
                                targetTerm = if (keepAsIs) "" else targetTerm.trim(),
                                pairLabel = "",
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
                    item.pairLabel.ifBlank {
                        "${item.sourceLang.uppercase()} \u2192 ${item.targetLang.uppercase()}"
                    },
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
                GlossaryPlainChip(item.type.ifBlank { "Custom equivalent" })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlossaryIconButton(
                        icon = KagiriIcons.Pencil,
                        description = "Edit term",
                        tint = colors.onSurfaceVariant,
                        background = colors.onSurface.copy(alpha = 0.06f),
                        border = colors.onSurface.copy(alpha = 0.10f),
                        onClick = onEdit,
                    )
                    GlossaryIconButton(
                        icon = KagiriIcons.Trash,
                        description = "Delete term",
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
                    Brush.horizontalGradient(
                        listOf(colors.secondaryContainer, colors.primary),
                    )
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
            color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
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
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                checkedBorderColor = colors.cyan.copy(alpha = 0.45f),
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.glassSurface,
                uncheckedBorderColor = colors.glassBorder,
            ),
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
    disabledContainerColor = LocalKagiriColors.current.glassSurface.copy(alpha = 0.55f),
    cursorColor = LocalKagiriColors.current.cyan,
)
