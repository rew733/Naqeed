package com.dialectical.council.ui.screens.vault

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dialectical.council.data.local.db.entity.BookEntity
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import com.dialectical.council.data.local.db.entity.WebSourceEntity
import com.dialectical.council.domain.model.ProtocolScope
import com.dialectical.council.domain.model.ProtocolStrictness
import com.dialectical.council.domain.rag.KnowledgeHit
import com.dialectical.council.ui.components.EmptyStageStateCard
import com.dialectical.council.ui.theme.CouncilColors
import com.dialectical.council.ui.theme.PoetryVerseTextStyle

@Composable
fun KnowledgeVaultScreen(
    viewModel: KnowledgeVaultViewModel,
    onShowSnackbar: (String) -> Unit
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val webSources by viewModel.webSources.collectAsStateWithLifecycle()
    val protocols by viewModel.protocols.collectAsStateWithLifecycle()
    val isImportingBook by viewModel.isImportingBook.collectAsStateWithLifecycle()
    val isScrapingWeb by viewModel.isScrapingWeb.collectAsStateWithLifecycle()
    val ftsResults by viewModel.ftsSearchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProtocol by remember { mutableStateOf<ProtocolEntity?>(null) }
    var showCreateProtocolDialog by remember { mutableStateOf(false) }
    var previewWebSource by remember { mutableStateOf<WebSourceEntity?>(null) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBook(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg -> onShowSnackbar(msg) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CouncilColors.StageObsidian)
    ) {
        // الترويسة
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "المكتبة المعرفية والخزينة",
                color = CouncilColors.AntiqueGold,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "دواوينك المحلية، مراجع الويب المستخلصة، وموسوعة البروتوكولات النقدية (${protocols.size})",
                color = CouncilColors.AshText,
                fontSize = 12.sp
            )
        }

        // التبويبات الداخلية الثلاثة
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = CouncilColors.NavBarObsidian,
            contentColor = CouncilColors.AntiqueGold,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = CouncilColors.AntiqueGold
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("الدواوين (${books.size})", fontSize = 12.5.sp) },
                icon = { Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("الروابط (${webSources.size})", fontSize = 12.5.sp) },
                icon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("البروتوكولات (${protocols.size})", fontSize = 12.5.sp) },
                icon = { Icon(Icons.Rounded.Rule, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        when (selectedTab) {
            0 -> BooksVaultTab(
                books = books,
                isImporting = isImportingBook,
                ftsResults = ftsResults,
                isSearching = isSearching,
                onPickDocument = {
                    documentPickerLauncher.launch(
                        arrayOf("application/pdf", "text/plain", "text/markdown", "*/*")
                    )
                },
                onSearchFts = { viewModel.runFtsSearch(it) },
                onClearSearch = { viewModel.clearFtsSearch() },
                onDeleteBook = { viewModel.deleteBook(it) }
            )

            1 -> WebSourcesVaultTab(
                webSources = webSources,
                isScraping = isScrapingWeb,
                onIngestUrl = { viewModel.ingestWebUrl(it) },
                onPreview = { previewWebSource = it },
                onDelete = { viewModel.deleteWebSource(it) }
            )

            2 -> ProtocolsVaultTab(
                protocols = protocols,
                onToggle = { id, enabled -> viewModel.toggleProtocol(id, enabled) },
                onAddNew = { showCreateProtocolDialog = true },
                onEdit = { editingProtocol = it },
                onDelete = { viewModel.deleteProtocol(it) }
            )
        }
    }

    if (showCreateProtocolDialog || editingProtocol != null) {
        ProtocolEditorDialog(
            existing = editingProtocol,
            onDismiss = {
                showCreateProtocolDialog = false
                editingProtocol = null
            },
            onSave = { title, desc, rules, scope, strictness, deepOverride ->
                val current = editingProtocol
                viewModel.saveProtocol(
                    id = current?.id ?: 0L,
                    title = title,
                    description = desc,
                    rulesContent = rules,
                    scope = scope,
                    strictness = strictness,
                    isEnabled = current?.isEnabled ?: true,
                    isBuiltIn = current?.isBuiltIn ?: false,
                    isDeepModeOverride = deepOverride
                )
                showCreateProtocolDialog = false
                editingProtocol = null
            }
        )
    }

    previewWebSource?.let { source ->
        AlertDialog(
            onDismissRequest = { previewWebSource = null },
            containerColor = CouncilColors.SurfaceElevated,
            title = {
                Text(
                    text = source.title,
                    color = CouncilColors.AntiqueGold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = source.url,
                        color = CouncilColors.StructuralBlue,
                        fontSize = 11.5.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = source.rawCleanText,
                        style = PoetryVerseTextStyle.copy(fontSize = 14.sp, lineHeight = 24.sp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { previewWebSource = null }) {
                    Text("إغلاق", color = CouncilColors.AntiqueGold)
                }
            }
        )
    }
}

@Composable
private fun BooksVaultTab(
    books: List<BookEntity>,
    isImporting: Boolean,
    ftsResults: List<KnowledgeHit>,
    isSearching: Boolean,
    onPickDocument: () -> Unit,
    onSearchFts: (String) -> Unit,
    onClearSearch: () -> Unit,
    onDeleteBook: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onPickDocument,
                enabled = !isImporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CouncilColors.AntiqueGold,
                    contentColor = CouncilColors.StageObsidian
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        color = CouncilColors.StageObsidian,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جارٍ استخراج النص وتقطيعه وفهرسته بـ FTS4…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("رفع كتاب أو ديوان محلي (PDF / TXT / MD)", fontWeight = FontWeight.Bold)
                }
            }
        }

        // شريط البحث النصي السريع FTS4 في المكتبة
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (it.isBlank()) onClearSearch()
                },
                placeholder = { Text("بحث سريع FTS4 في الدواوين والمراجع…", color = CouncilColors.DimText, fontSize = 13.sp) },
                singleLine = true,
                trailingIcon = {
                    Row {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                onClearSearch()
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "مسح", tint = CouncilColors.AshText)
                            }
                        }
                        IconButton(onClick = { onSearchFts(searchQuery) }) {
                            Icon(Icons.Rounded.Search, contentDescription = "بحث", tint = CouncilColors.AntiqueGold)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CouncilColors.AntiqueGold,
                    unfocusedBorderColor = CouncilColors.HairlineBorder,
                    focusedTextColor = CouncilColors.IvoryText,
                    unfocusedTextColor = CouncilColors.IvoryText,
                    focusedContainerColor = CouncilColors.SurfaceElevated,
                    unfocusedContainerColor = CouncilColors.SurfaceElevated
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isSearching) {
            item {
                Text("جارٍ البحث في الفهرس النصي…", color = CouncilColors.AntiqueGold, fontSize = 12.5.sp)
            }
        } else if (ftsResults.isNotEmpty()) {
            item {
                Text(
                    text = "نتائج البحث السريع FTS4 (${ftsResults.size})",
                    color = CouncilColors.PhenomenologicalEmerald,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            items(ftsResults) { hit ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CouncilColors.SurfaceCardAlt,
                    border = BorderStroke(1.dp, CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${hit.sourceTitle} • ${hit.sourceType.arabicLabel} (مقطع #${hit.chunkIndex + 1})",
                            color = CouncilColors.AntiqueGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hit.originalContent,
                            color = CouncilColors.IvoryText,
                            fontSize = 13.sp,
                            lineHeight = 22.sp,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (books.isEmpty()) {
            item {
                EmptyStageStateCard(
                    title = "خزانة الدواوين فارغة",
                    description = "أضف دواوين الشعراء أو كتب النقد الأدبي بصيغة PDF أو TXT أو MD ليقطّعها المحرك (500 كلمة بتداخل 50) ويفهرسها محلياً عبر Room FTS4."
                )
            }
        } else {
            items(books, key = { it.id }) { book ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CouncilColors.SurfaceElevated,
                    border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CouncilColors.AntiqueGold.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = book.fileType,
                                color = CouncilColors.AntiqueGold,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = book.title,
                                color = CouncilColors.IvoryText,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${book.chunkCount} فقرة مفهرسة • ${book.totalWordCount} كلمة",
                                color = CouncilColors.AshText,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { onDeleteBook(book.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "حذف الكتاب",
                                tint = CouncilColors.ExistentialCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebSourcesVaultTab(
    webSources: List<WebSourceEntity>,
    isScraping: Boolean,
    onIngestUrl: (String) -> Unit,
    onPreview: (WebSourceEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("ألصق رابط مقال نقدي أو قصيدة (https://...)", color = CouncilColors.DimText, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CouncilColors.AntiqueGold,
                        unfocusedBorderColor = CouncilColors.HairlineBorder,
                        focusedTextColor = CouncilColors.IvoryText,
                        unfocusedTextColor = CouncilColors.IvoryText,
                        focusedContainerColor = CouncilColors.SurfaceElevated,
                        unfocusedContainerColor = CouncilColors.SurfaceElevated
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onIngestUrl(urlInput)
                        urlInput = ""
                    },
                    enabled = urlInput.isNotBlank() && !isScraping,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CouncilColors.StructuralBlue,
                        contentColor = CouncilColors.StageObsidian
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isScraping) {
                        CircularProgressIndicator(
                            color = CouncilColors.StageObsidian,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جارٍ استخلاص المتن الصافي عبر Jsoup…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استخلاص وحفظ الرابط كمرجع معرفي", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (webSources.isEmpty()) {
            item {
                EmptyStageStateCard(
                    title = "لا توجد روابط مستخلصة بعد",
                    description = "أضف روابط دراسات نقدية أو مختارات شعرية من الويب لينظّفها Jsoup من الإعلانات ويحفظ متنها مفهرساً لوكلاء المختبر."
                )
            }
        } else {
            items(webSources, key = { it.id }) { source ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CouncilColors.SurfaceElevated,
                    border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPreview(source) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source.title,
                                color = CouncilColors.IvoryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${source.domain} • ${source.wordCount} كلمة • ${source.chunkCount} فقرة",
                                color = CouncilColors.StructuralBlue,
                                fontSize = 11.5.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "اضغط لمعاينة المتن المستخلص",
                                color = CouncilColors.DimText,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { onDelete(source.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "حذف الرابط",
                                tint = CouncilColors.ExistentialCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtocolsVaultTab(
    protocols: List<ProtocolEntity>,
    onToggle: (Long, Boolean) -> Unit,
    onAddNew: () -> Unit,
    onEdit: (ProtocolEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    var filterMode by remember { mutableIntStateOf(0) } // 0=الكل, 1=المفعّلة, 2=المعطّلة
    val filtered = remember(protocols, filterMode) {
        when (filterMode) {
            1 -> protocols.filter { it.isEnabled }
            2 -> protocols.filter { !it.isEnabled }
            else -> protocols
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterSmallChip("الكل (${protocols.size})", filterMode == 0) { filterMode = 0 }
                    FilterSmallChip("مفعّلة (${protocols.count { it.isEnabled }})", filterMode == 1) { filterMode = 1 }
                    FilterSmallChip("معطّلة", filterMode == 2) { filterMode = 2 }
                }
                Button(
                    onClick = onAddNew,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CouncilColors.AntiqueGold,
                        contentColor = CouncilColors.StageObsidian
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("جديد", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        items(filtered, key = { it.id }) { protocol ->
            ProtocolVaultCard(
                protocol = protocol,
                onToggle = { onToggle(protocol.id, it) },
                onEdit = { onEdit(protocol) },
                onDelete = { onDelete(protocol.id) }
            )
        }
    }
}

@Composable
private fun ProtocolVaultCard(
    protocol: ProtocolEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val scopeLabel = ProtocolScope.fromKey(protocol.targetAgentScope).arabicLabel
    val strictnessLabel = ProtocolStrictness.fromKey(protocol.strictness).arabicLabel

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CouncilColors.SurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (protocol.isEnabled) CouncilColors.AntiqueGold.copy(alpha = 0.5f) else CouncilColors.HairlineBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { expanded = !expanded }
                ) {
                    Text(
                        text = protocol.title,
                        color = if (protocol.isEnabled) CouncilColors.AntiqueGold else CouncilColors.IvoryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "$scopeLabel • $strictnessLabel",
                        color = CouncilColors.PhenomenologicalEmerald,
                        fontSize = 11.5.sp
                    )
                    if (protocol.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = protocol.description,
                            color = CouncilColors.AshText,
                            fontSize = 12.sp,
                            maxLines = if (expanded) 5 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = protocol.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CouncilColors.StageObsidian,
                        checkedTrackColor = CouncilColors.AntiqueGold
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (expanded) "إخفاء القواعد" else "عرض نص البروتوكول",
                        color = CouncilColors.AshText,
                        fontSize = 11.5.sp
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = CouncilColors.AshText,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "تعديل",
                            tint = CouncilColors.AntiqueGold,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "حذف",
                            tint = CouncilColors.ExistentialCrimson,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    HorizontalDivider(color = CouncilColors.HairlineBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = protocol.rulesContent,
                        color = CouncilColors.IvoryText,
                        fontSize = 12.5.sp,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSmallChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) CouncilColors.AntiqueGold.copy(alpha = 0.2f) else CouncilColors.SurfaceElevated,
        border = BorderStroke(1.dp, if (selected) CouncilColors.AntiqueGold else CouncilColors.HairlineBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) CouncilColors.AntiqueGold else CouncilColors.AshText,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ProtocolEditorDialog(
    existing: ProtocolEntity?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        rulesContent: String,
        scope: ProtocolScope,
        strictness: ProtocolStrictness,
        isDeepModeOverride: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var rulesContent by remember { mutableStateOf(existing?.rulesContent.orEmpty()) }
    var selectedScope by remember {
        mutableStateOf(existing?.let { ProtocolScope.fromKey(it.targetAgentScope) } ?: ProtocolScope.ALL)
    }
    var selectedStrictness by remember {
        mutableStateOf(existing?.let { ProtocolStrictness.fromKey(it.strictness) } ?: ProtocolStrictness.MANDATORY)
    }
    var deepOverride by remember { mutableStateOf(existing?.isDeepModeOverride ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CouncilColors.SurfaceElevated,
        title = {
            Text(
                text = if (existing == null) "إضافة بروتوكول نقدي جديد" else "تعديل البروتوكول",
                color = CouncilColors.AntiqueGold,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان البروتوكول") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CouncilColors.AntiqueGold,
                        unfocusedBorderColor = CouncilColors.HairlineBorder,
                        focusedTextColor = CouncilColors.IvoryText,
                        unfocusedTextColor = CouncilColors.IvoryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CouncilColors.AntiqueGold,
                        unfocusedBorderColor = CouncilColors.HairlineBorder,
                        focusedTextColor = CouncilColors.IvoryText,
                        unfocusedTextColor = CouncilColors.IvoryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rulesContent,
                    onValueChange = { rulesContent = it },
                    label = { Text("القواعد الإلزامية للوكلاء") },
                    minLines = 4,
                    maxLines = 8,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CouncilColors.AntiqueGold,
                        unfocusedBorderColor = CouncilColors.HairlineBorder,
                        focusedTextColor = CouncilColors.IvoryText,
                        unfocusedTextColor = CouncilColors.IvoryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("نطاق التطبيق:", color = CouncilColors.AshText, fontSize = 12.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProtocolScope.entries.forEach { scope ->
                        FilterSmallChip(
                            label = scope.arabicLabel,
                            selected = selectedScope == scope,
                            onClick = { selectedScope = scope }
                        )
                    }
                }

                Text("مستوى الصرامة:", color = CouncilColors.AshText, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProtocolStrictness.entries.forEach { strict ->
                        FilterSmallChip(
                            label = strict.arabicLabel,
                            selected = selectedStrictness == strict,
                            onClick = { selectedStrictness = strict }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تعليق سقف 120 كلمة عند تفعيله",
                        color = CouncilColors.IvoryText,
                        fontSize = 12.5.sp
                    )
                    Switch(
                        checked = deepOverride,
                        onCheckedChange = { deepOverride = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CouncilColors.StageObsidian,
                            checkedTrackColor = CouncilColors.AntiqueGold
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, description, rulesContent, selectedScope, selectedStrictness, deepOverride)
                },
                enabled = title.isNotBlank() && rulesContent.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CouncilColors.AntiqueGold,
                    contentColor = CouncilColors.StageObsidian
                )
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = CouncilColors.AshText)
            }
        }
    )
}
