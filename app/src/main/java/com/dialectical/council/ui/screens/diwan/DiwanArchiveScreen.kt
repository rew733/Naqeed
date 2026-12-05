package com.dialectical.council.ui.screens.diwan

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dialectical.council.data.local.db.entity.CouncilSessionEntity
import com.dialectical.council.data.local.db.entity.QuoteEntity
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.QuoteSourceType
import com.dialectical.council.ui.components.EmptyStageStateCard
import com.dialectical.council.ui.theme.CouncilColors
import com.dialectical.council.ui.theme.PoetryVerseTextStyle
import com.dialectical.council.ui.theme.accentColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiwanArchiveScreen(
    viewModel: DiwanArchiveViewModel,
    onOpenSessionInStage: (Long) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val quoteQuery by viewModel.quoteSearchQuery.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddQuoteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DiwanOneShotEvent.Snackbar -> onShowSnackbar(event.message)
                is DiwanOneShotEvent.ShareMarkdown -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/markdown"
                        putExtra(Intent.EXTRA_SUBJECT, event.exported.fileName)
                        putExtra(Intent.EXTRA_STREAM, event.exported.shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "تصدير الجلسة بصيغة Markdown"))
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CouncilColors.StageObsidian)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "الديوان وبنك الشذرات",
                color = CouncilColors.AntiqueGold,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "أرشيف جلساتك الشعرية وتصدير Markdown ومقتطفاتك الذهبية",
                color = CouncilColors.AshText,
                fontSize = 12.sp
            )
        }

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
                text = { Text("جلساتك (${sessions.size})", fontSize = 13.sp) },
                icon = { Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("بنك الشذرات (${quotes.size})", fontSize = 13.sp) },
                icon = { Icon(Icons.Rounded.FormatQuote, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        when (selectedTab) {
            0 -> SessionsArchiveTab(
                sessions = sessions,
                onOpen = onOpenSessionInStage,
                onExport = { viewModel.exportSessionMarkdown(it) },
                onDelete = { viewModel.deleteSession(it) }
            )

            1 -> QuotesBankTab(
                quotes = quotes,
                searchQuery = quoteQuery,
                onSearchChange = { viewModel.updateQuoteSearch(it) },
                onAddManual = { showAddQuoteDialog = true },
                onCopy = { text ->
                    clipboard.setText(AnnotatedString(text))
                    onShowSnackbar("تم نسخ الشذرة إلى الحافظة.")
                },
                onDelete = { viewModel.deleteQuote(it) }
            )
        }
    }

    if (showAddQuoteDialog) {
        AddManualQuoteDialog(
            onDismiss = { showAddQuoteDialog = false },
            onSave = { content, title, tags ->
                viewModel.addManualQuote(content, title, tags)
                showAddQuoteDialog = false
            }
        )
    }
}

@Composable
private fun SessionsArchiveTab(
    sessions: List<CouncilSessionEntity>,
    onOpen: (Long) -> Unit,
    onExport: (Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("yyyy/MM/dd • HH:mm", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (sessions.isEmpty()) {
            item {
                EmptyStageStateCard(
                    title = "لا توجد جلسات مؤرشفة بعد",
                    description = "كل قصيدة أو بيت تطرحه في تبويب «المسرح» يُحفظ هنا تلقائياً مع كامل جولات الجدل وسجل تطور نسخه."
                )
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CouncilColors.SurfaceElevated,
                    border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(session.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = session.title,
                                color = CouncilColors.AntiqueGold,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CouncilColors.AntiqueGold.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "ن${session.currentVersionNumber} • ${session.roundCount} جولات",
                                    color = CouncilColors.AntiqueGold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = session.currentDraft,
                            style = PoetryVerseTextStyle.copy(fontSize = 14.sp, lineHeight = 23.sp),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = CouncilColors.HairlineBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateFormatter.format(Date(session.updatedAt)),
                                color = CouncilColors.DimText,
                                fontSize = 11.sp
                            )
                            Row {
                                TextButton(onClick = { onExport(session.id) }) {
                                    Icon(
                                        Icons.Rounded.Share,
                                        contentDescription = null,
                                        tint = CouncilColors.AntiqueGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تصدير MD", color = CouncilColors.AntiqueGold, fontSize = 12.sp)
                                }
                                IconButton(onClick = { onDelete(session.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "حذف الجلسة",
                                        tint = CouncilColors.ExistentialCrimson,
                                        modifier = Modifier.size(18.dp)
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
private fun QuotesBankTab(
    quotes: List<QuoteEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onAddManual: () -> Unit,
    onCopy: (String) -> Unit,
    onDelete: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("بحث في بنك الشذرات…", color = CouncilColors.DimText, fontSize = 13.sp) },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = CouncilColors.AntiqueGold)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "مسح", tint = CouncilColors.AshText)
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
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onAddManual,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CouncilColors.AntiqueGold,
                        contentColor = CouncilColors.StageObsidian
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة شذرة")
                }
            }
        }

        if (quotes.isEmpty()) {
            item {
                EmptyStageStateCard(
                    title = "بنك الشذرات فارغ",
                    description = "التقط أي بيت مطوَّر أو ومضة نقدية بالضغط على «حفظ شذرة» داخل غرفة الحوار، أو أضف شذراتك يدوياً من هنا."
                )
            }
        } else {
            items(quotes, key = { it.id }) { quote ->
                val agent = AgentRole.fromKey(quote.agentRole)
                val accent = agent?.accentColor() ?: CouncilColors.AntiqueGold
                val sourceTypeLabel = QuoteSourceType.fromKey(quote.sourceType).arabicLabel

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CouncilColors.SurfaceElevated,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = quote.content,
                            style = PoetryVerseTextStyle
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = CouncilColors.HairlineBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = listOfNotNull(agent?.arabicName, sourceTypeLabel, quote.sourceTitle.takeIf { it.isNotBlank() })
                                        .joinToString(" • "),
                                    color = accent,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (quote.tags.isNotBlank()) {
                                    Text(
                                        text = "#${quote.tags}",
                                        color = CouncilColors.DimText,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { onCopy(quote.content) }, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "نسخ",
                                        tint = CouncilColors.AshText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(onClick = { onDelete(quote.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "حذف",
                                        tint = CouncilColors.ExistentialCrimson,
                                        modifier = Modifier.size(17.dp)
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
private fun AddManualQuoteDialog(
    onDismiss: () -> Unit,
    onSave: (content: String, sourceTitle: String, tags: String) -> Unit
) {
    var content by remember { mutableStateOf("") }
    var sourceTitle by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CouncilColors.SurfaceElevated,
        title = {
            Text(
                text = "حفظ بيت أو شذرة جديدة",
                color = CouncilColors.AntiqueGold,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("نص الشذرة أو البيت الشعري") },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CouncilColors.AntiqueGold,
                        unfocusedBorderColor = CouncilColors.HairlineBorder,
                        focusedTextColor = CouncilColors.IvoryText,
                        unfocusedTextColor = CouncilColors.IvoryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sourceTitle,
                    onValueChange = { sourceTitle = it },
                    label = { Text("المصدر أو القصيدة (اختياري)") },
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
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("وسوم (مثل: استعارة، غياب)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CouncilColors.AntiqueGold,
                        unfocusedBorderColor = CouncilColors.HairlineBorder,
                        focusedTextColor = CouncilColors.IvoryText,
                        unfocusedTextColor = CouncilColors.IvoryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(content, sourceTitle, tags) },
                enabled = content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CouncilColors.AntiqueGold,
                    contentColor = CouncilColors.StageObsidian
                )
            ) {
                Text("حفظ الشذرة", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = CouncilColors.AshText)
            }
        }
    )
}
