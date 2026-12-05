package com.dialectical.council.ui.screens.stage

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dialectical.council.data.local.db.entity.BookEntity
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import com.dialectical.council.data.local.db.entity.WebSourceEntity
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.InferenceProviderMode
import com.dialectical.council.domain.model.MessageRole
import com.dialectical.council.domain.model.ProtocolScope
import com.dialectical.council.ui.components.EmptyStageStateCard
import com.dialectical.council.ui.components.PhilosopherMessageCard
import com.dialectical.council.ui.components.PinnedCollapsibleDraftCard
import com.dialectical.council.ui.components.PoetMessageCard
import com.dialectical.council.ui.theme.CouncilColors
import com.dialectical.council.ui.theme.accentColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CouncilStageScreen(
    viewModel: CouncilStageViewModel,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val draftVersions by viewModel.draftVersions.collectAsStateWithLifecycle()
    val runtimeState by viewModel.runtimeState.collectAsStateWithLifecycle()
    val allProtocols by viewModel.allProtocols.collectAsStateWithLifecycle()
    val allBooks by viewModel.allBooks.collectAsStateWithLifecycle()
    val allWebSources by viewModel.allWebSources.collectAsStateWithLifecycle()
    val draftSelectedBookIds by viewModel.draftSelectedBookIds.collectAsStateWithLifecycle()
    val draftSelectedWebIds by viewModel.draftSelectedWebIds.collectAsStateWithLifecycle()
    val targetSingleAgent by viewModel.targetSingleAgent.collectAsStateWithLifecycle()
    val forceDeepMode by viewModel.forceDeepMode.collectAsStateWithLifecycle()
    val providerMode by viewModel.providerMode.collectAsStateWithLifecycle()
    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()
    val hasGeminiKey by viewModel.hasGeminiKey.collectAsStateWithLifecycle()
    val hasGroqKey by viewModel.hasGroqKey.collectAsStateWithLifecycle()
    val isQuickScraping by viewModel.isQuickScraping.collectAsStateWithLifecycle()

    var composerText by remember { mutableStateOf("") }
    var isDraftRevisionMode by remember { mutableStateOf(false) }
    var showProviderSheet by remember { mutableStateOf(false) }
    var showProtocolsSheet by remember { mutableStateOf(false) }
    var showSourcesSheet by remember { mutableStateOf(false) }
    var showQuickUrlDialog by remember { mutableStateOf(false) }

    val selectedBookIds = remember(activeSession, draftSelectedBookIds) {
        viewModel.decodeSelectedBookIds(activeSession)
    }
    val selectedWebIds = remember(activeSession, draftSelectedWebIds) {
        viewModel.decodeSelectedWebIds(activeSession)
    }
    val enabledProtocolsCount = remember(allProtocols) { allProtocols.count { it.isEnabled } }
    val selectedSourcesCount = selectedBookIds.size + selectedWebIds.size

    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is StageOneShotEvent.Snackbar -> onShowSnackbar(event.message)
                is StageOneShotEvent.ShareMarkdown -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/markdown"
                        putExtra(Intent.EXTRA_SUBJECT, event.exported.fileName)
                        putExtra(Intent.EXTRA_STREAM, event.exported.shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "مشاركة سجل الجلسة الشعرية"))
                }
            }
        }
    }

    LaunchedEffect(messages.size, runtimeState.streamingText.length) {
        val totalItems = messages.size + if (runtimeState.isStreaming) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CouncilColors.StageObsidian)
    ) {
        // 1. الشريط العلوي المسرحي
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeSession?.title ?: "غرفة الصدى الفلسفي",
                    color = CouncilColors.AntiqueGold,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (runtimeState.isRetrievingContext) {
                        "جارٍ استرجاع المراجع والبروتوكولات…"
                    } else {
                        runtimeState.phase.arabicLabel
                    },
                    color = CouncilColors.AshText,
                    fontSize = 12.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (activeSession != null) {
                    IconButton(onClick = { viewModel.exportActiveSessionMarkdown() }) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "تصدير Markdown",
                            tint = CouncilColors.AntiqueGold
                        )
                    }
                    IconButton(onClick = {
                        viewModel.startFreshSessionCanvas()
                        composerText = ""
                        isDraftRevisionMode = false
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "جلسة جديدة",
                            tint = CouncilColors.IvoryText
                        )
                    }
                }
            }
        }

        // 2. بطاقة مسودة القصيدة القابلة للطي (ن1 <- ن2 <- ن3)
        activeSession?.let { session ->
            PinnedCollapsibleDraftCard(
                currentDraft = session.currentDraft,
                currentVersionNumber = session.currentVersionNumber,
                draftVersions = draftVersions,
                onEditDraftClick = {
                    composerText = session.currentDraft
                    isDraftRevisionMode = true
                },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        // 3. شريط السياق السريع (المزوّد | البروتوكولات | المراجع | إرفاق رابط | التعمّق)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val providerChipColor = when (providerMode) {
                InferenceProviderMode.CLOUD_OPENROUTER -> CouncilColors.AntiqueGold
                InferenceProviderMode.CLOUD_GEMINI_FREE -> CouncilColors.StructuralBlue
                InferenceProviderMode.CLOUD_GROQ_FREE -> CouncilColors.ExistentialCrimson
                InferenceProviderMode.LOCAL_TERMUX -> CouncilColors.PhenomenologicalEmerald
            }
            StageQuickActionChip(
                icon = if (providerMode == InferenceProviderMode.LOCAL_TERMUX) Icons.Rounded.Memory else Icons.Rounded.Cloud,
                label = providerMode.shortStageLabel,
                isActive = true,
                activeColor = providerChipColor,
                onClick = { showProviderSheet = true }
            )
            StageQuickActionChip(
                icon = Icons.Rounded.Rule,
                label = "البروتوكولات ($enabledProtocolsCount)",
                isActive = enabledProtocolsCount > 0,
                activeColor = CouncilColors.AntiqueGold,
                onClick = { showProtocolsSheet = true }
            )
            StageQuickActionChip(
                icon = Icons.Rounded.MenuBook,
                label = if (selectedSourcesCount == 0) "المراجع: الكل تلقائياً" else "المراجع ($selectedSourcesCount محددة)",
                isActive = selectedSourcesCount > 0,
                activeColor = CouncilColors.PhenomenologicalEmerald,
                onClick = { showSourcesSheet = true }
            )
            StageQuickActionChip(
                icon = Icons.Rounded.Link,
                label = if (isQuickScraping) "جارٍ الكشط…" else "إرفاق رابط",
                isActive = isQuickScraping,
                activeColor = CouncilColors.StructuralBlue,
                onClick = { showQuickUrlDialog = true }
            )
            StageQuickActionChip(
                icon = Icons.Rounded.Psychology,
                label = if (forceDeepMode) "تعمّق مفصّل" else "إيجاز 120 كلمة",
                isActive = forceDeepMode,
                activeColor = CouncilColors.ExistentialCrimson,
                onClick = { viewModel.toggleDeepMode() }
            )
        }

        // شريط الأخطاء إن وُجد
        runtimeState.errorMessage?.let { error ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = CouncilColors.ExistentialCrimson.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, CouncilColors.ExistentialCrimson.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = error,
                        color = CouncilColors.IvoryText,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.dismissError() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق",
                            tint = CouncilColors.IvoryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 4. ساحة الحوار المسرحية الحية
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && !runtimeState.isStreaming) {
                item {
                    EmptyStageStateCard(
                        title = "المسرح مهيّأ لقصيدتك",
                        description = "أدخل بيتاً أو مسودة شعرية في الأسفل لتشريحها وتطويرها عبر صدام «المُشرِّح البنيوي» و«المتمرد الوجودي» و«الحارس الحسي»، مع حقن دواوينك وبروتوكولاتك المفعّلة تلقائياً."
                    )
                }
            } else {
                items(items = messages, key = { it.id }) { msg ->
                    val role = MessageRole.fromKey(msg.role)
                    val agent = role.toAgentRoleOrNull()
                    if (agent == null) {
                        PoetMessageCard(
                            content = msg.content,
                            roundIndex = msg.roundIndex,
                            onSaveQuote = { viewModel.saveMessageAsQuote(msg.content, null) }
                        )
                    } else {
                        PhilosopherMessageCard(
                            agentRole = agent,
                            content = msg.content,
                            modelId = msg.modelId,
                            roundIndex = msg.roundIndex,
                            isStreaming = false,
                            isPartial = msg.isPartial,
                            referencedSources = viewModel.decodeStringList(msg.referencedSourcesJson),
                            appliedProtocols = viewModel.decodeStringList(msg.appliedProtocolsJson),
                            onCopy = {
                                clipboard.setText(AnnotatedString(msg.content))
                                onShowSnackbar("تم نسخ الرد إلى الحافظة.")
                            },
                            onSaveQuote = { viewModel.saveMessageAsQuote(msg.content, agent) }
                        )
                    }
                }
            }

            if (runtimeState.isStreaming && runtimeState.activeStreamingAgent != null) {
                item(key = "active_sse_stream_card") {
                    PhilosopherMessageCard(
                        agentRole = runtimeState.activeStreamingAgent!!,
                        content = runtimeState.streamingText,
                        modelId = runtimeState.streamingModelId,
                        roundIndex = (activeSession?.roundCount ?: 1).coerceAtLeast(1),
                        isStreaming = true
                    )
                }
            }
        }

        // 5. لوحة التحكم والإدخال السفلية
        Surface(
            color = CouncilColors.NavBarObsidian,
            border = BorderStroke(1.dp, CouncilColors.HairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // صف أزرار الجدل المتقدمة (عند وجود جلسة قائمة) + اختيار وكيل منفرد أو المجلس كاملاً
                if (runtimeState.isStreaming || runtimeState.isRetrievingContext) {
                    Button(
                        onClick = { viewModel.abortStreaming() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CouncilColors.ExistentialCrimson,
                            contentColor = CouncilColors.IvoryText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "إيقاف ومقاطعة البث (وحفظ ما وُلِّد)", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    // شريط اختيار الجهة المخاطَبة: المجلس كاملاً أو وكيل منفرد
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TargetAgentChip(
                            label = "المجلس كاملاً",
                            selected = targetSingleAgent == null,
                            accent = CouncilColors.AntiqueGold,
                            onClick = { viewModel.setTargetAgent(null) }
                        )
                        AgentRole.debatingTriad.forEach { agent ->
                            TargetAgentChip(
                                label = agent.arabicName,
                                selected = targetSingleAgent == agent,
                                accent = agent.accentColor(),
                                onClick = { viewModel.setTargetAgent(agent) }
                            )
                        }
                    }

                    if (activeSession != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.triggerAdditionalClashRound() },
                                border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = CouncilColors.AshText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("جولة التحام", color = CouncilColors.IvoryText, fontSize = 12.sp)
                            }

                            Button(
                                onClick = { viewModel.invokeSynthesizerHammer() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CouncilColors.AntiqueGold,
                                    contentColor = CouncilColors.StageObsidian
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1.25f)
                            ) {
                                Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("مطرقة القاضي الجدلي", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        // تبديل نوع الإدخال: مداخلة أم تطوير للأبيات كنسخة جديدة
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isDraftRevisionMode) "الوضع: حفظ كنسخة أبيات جديدة (ن${(activeSession?.currentVersionNumber ?: 1) + 1})" else "الوضع: مداخلة أو سؤال للمجلس",
                                color = if (isDraftRevisionMode) CouncilColors.AntiqueGold else CouncilColors.AshText,
                                fontSize = 11.5.sp
                            )
                            TextButton(
                                onClick = { isDraftRevisionMode = !isDraftRevisionMode },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isDraftRevisionMode) "تبديل لمداخلة" else "تحديث الأبيات",
                                    color = CouncilColors.AntiqueGold,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        OutlinedTextField(
                            value = composerText,
                            onValueChange = { composerText = it },
                            placeholder = {
                                Text(
                                    text = when {
                                        activeSession == null -> "اكتب أبياتك أو مسودة القصيدة هنا…"
                                        isDraftRevisionMode -> "أدخل النسخة المطوَّرة من الأبيات…"
                                        else -> "وجّه سؤالاً أو اعتراضاً للفلاسفة…"
                                    },
                                    color = CouncilColors.DimText,
                                    fontSize = 13.5.sp
                                )
                            },
                            maxLines = 5,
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (composerText.isNotBlank()) CouncilColors.AntiqueGold else CouncilColors.SurfaceCardAlt,
                            modifier = Modifier
                                .size(50.dp)
                                .clickable(enabled = composerText.isNotBlank()) {
                                    viewModel.submitComposerText(composerText, isDraftRevisionMode)
                                    composerText = ""
                                    isDraftRevisionMode = false
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "إرسال",
                                    tint = if (composerText.isNotBlank()) CouncilColors.StageObsidian else CouncilColors.DimText
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // نافذة التبديل السريع بين المزوّدات المجانية الأربعة والمحلي
    if (showProviderSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProviderSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CouncilColors.SurfaceElevated
        ) {
            QuickProviderSheetContent(
                activeMode = providerMode,
                hasOpenRouterKey = hasOpenRouterKey,
                hasGeminiKey = hasGeminiKey,
                hasGroqKey = hasGroqKey,
                onSelect = { mode ->
                    viewModel.setProviderMode(mode)
                    showProviderSheet = false
                }
            )
        }
    }

    // نافذة البروتوكولات السريعة
    if (showProtocolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProtocolsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CouncilColors.SurfaceElevated
        ) {
            QuickProtocolsSheetContent(
                protocols = allProtocols,
                onToggle = { id, enabled -> viewModel.toggleProtocol(id, enabled) }
            )
        }
    }

    // نافذة اختيار المراجع (الكتب والروابط) مع قاعدة «الكل تلقائياً»
    if (showSourcesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSourcesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CouncilColors.SurfaceElevated
        ) {
            QuickSourcesSheetContent(
                books = allBooks,
                webSources = allWebSources,
                selectedBookIds = selectedBookIds,
                selectedWebIds = selectedWebIds,
                onToggleBook = { viewModel.toggleBookSelection(it) },
                onToggleWeb = { viewModel.toggleWebSelection(it) },
                onResetToAll = { viewModel.clearAllSelectedSourcesToGlobal() }
            )
        }
    }

    // حوار إرفاق رابط ويب سريع
    if (showQuickUrlDialog) {
        QuickUrlAttachDialog(
            isLoading = isQuickScraping,
            onDismiss = { showQuickUrlDialog = false },
            onConfirm = { url ->
                viewModel.quickIngestWebUrl(url)
                showQuickUrlDialog = false
            }
        )
    }
}

@Composable
private fun StageQuickActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) activeColor.copy(alpha = 0.16f) else CouncilColors.SurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (isActive) activeColor.copy(alpha = 0.65f) else CouncilColors.HairlineBorder
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) activeColor else CouncilColors.AshText,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (isActive) activeColor else CouncilColors.IvoryText,
                fontSize = 12.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun TargetAgentChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else CouncilColors.SurfaceElevated,
        border = BorderStroke(1.dp, if (selected) accent else CouncilColors.HairlineBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) accent else CouncilColors.AshText,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun QuickProtocolsSheetContent(
    protocols: List<ProtocolEntity>,
    onToggle: (Long, Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = "البروتوكولات النقدية والشعرية النشطة",
            color = CouncilColors.AntiqueGold,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "فعّل أو عطّل أي بروتوكول لحظياً لتوجيه الوكلاء في الجولة القادمة.",
            color = CouncilColors.AshText,
            fontSize = 12.5.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(protocols, key = { it.id }) { protocol ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CouncilColors.SurfaceCardAlt,
                    border = BorderStroke(
                        1.dp,
                        if (protocol.isEnabled) CouncilColors.AntiqueGold.copy(alpha = 0.45f) else CouncilColors.HairlineBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = protocol.title,
                                color = CouncilColors.IvoryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${ProtocolScope.fromKey(protocol.targetAgentScope).arabicLabel} • ${protocol.description}",
                                color = CouncilColors.AshText,
                                fontSize = 11.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = protocol.isEnabled,
                            onCheckedChange = { onToggle(protocol.id, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CouncilColors.StageObsidian,
                                checkedTrackColor = CouncilColors.AntiqueGold
                            )
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun QuickSourcesSheetContent(
    books: List<BookEntity>,
    webSources: List<WebSourceEntity>,
    selectedBookIds: Set<Long>,
    selectedWebIds: Set<Long>,
    onToggleBook: (Long) -> Unit,
    onToggleWeb: (Long) -> Unit,
    onResetToAll: () -> Unit
) {
    val hasSelection = selectedBookIds.isNotEmpty() || selectedWebIds.isNotEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "المراجع النشطة للجلسة",
                color = CouncilColors.AntiqueGold,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            if (hasSelection) {
                TextButton(onClick = onResetToAll) {
                    Text("البحث في الكل تلقائياً", color = CouncilColors.PhenomenologicalEmerald, fontSize = 12.sp)
                }
            }
        }
        Text(
            text = if (!hasSelection) {
                "الوضع الحالي: يبحث تلقائياً في كامل المكتبة المعرفية (الكتب والروابط)."
            } else {
                "الوضع الحالي: البحث محصور حصراً في المصادر المحددة أدناه فقط."
            },
            color = CouncilColors.AshText,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (books.isEmpty() && webSources.isEmpty()) {
            EmptyStageStateCard(
                title = "المكتبة فارغة حالياً",
                description = "ارفع دواوينك وكتب النقد أو أضف روابط مقالات من تبويب «الخزينة» ليبدأ المحرك بحقنها في الحوار."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (books.isNotEmpty()) {
                    item {
                        Text(
                            text = "الدواوين والكتب المحلية",
                            color = CouncilColors.AntiqueGold,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(books, key = { "b_${it.id}" }) { book ->
                        val checked = book.id in selectedBookIds
                        SourceToggleRow(
                            title = book.title,
                            subtitle = "${book.fileType} • ${book.chunkCount} فقرة مفهرسة",
                            checked = checked,
                            onToggle = { onToggleBook(book.id) }
                        )
                    }
                }
                if (webSources.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "المقالات والروابط المستخلصة",
                            color = CouncilColors.StructuralBlue,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(webSources, key = { "w_${it.id}" }) { web ->
                        val checked = web.id in selectedWebIds
                        SourceToggleRow(
                            title = web.title,
                            subtitle = "${web.domain} • ${web.chunkCount} فقرة",
                            checked = checked,
                            onToggle = { onToggleWeb(web.id) }
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SourceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CouncilColors.SurfaceCardAlt,
        border = BorderStroke(
            1.dp,
            if (checked) CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.6f) else CouncilColors.HairlineBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = CouncilColors.PhenomenologicalEmerald,
                    checkmarkColor = CouncilColors.StageObsidian
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = CouncilColors.IvoryText,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(text = subtitle, color = CouncilColors.AshText, fontSize = 11.5.sp)
            }
        }
    }
}

@Composable
private fun QuickUrlAttachDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CouncilColors.SurfaceElevated,
        title = {
            Text(
                text = "إرفاق وحقن رابط ويب سريع",
                color = CouncilColors.AntiqueGold,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column {
                Text(
                    text = "أدخل رابط مقال نقدي أو قصيدة؛ سيستخلص التطبيق المتن الصافي بـ Jsoup ويفهرسه ويحقنه فوراً في الجلسة.",
                    color = CouncilColors.AshText,
                    fontSize = 12.5.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://...", color = CouncilColors.DimText) },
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
                onClick = { onConfirm(urlInput) },
                enabled = urlInput.isNotBlank() && !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CouncilColors.AntiqueGold,
                    contentColor = CouncilColors.StageObsidian
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("استخلاص وحقن", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = CouncilColors.AshText)
            }
        }
    )
}

@Composable
private fun QuickProviderSheetContent(
    activeMode: InferenceProviderMode,
    hasOpenRouterKey: Boolean,
    hasGeminiKey: Boolean,
    hasGroqKey: Boolean,
    onSelect: (InferenceProviderMode) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "التبديل السريع بين المحركات المجانية والمحلية",
            color = CouncilColors.AntiqueGold,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "جميع الخيارات تعمل مجاناً؛ يمكنك ضبط المفاتيح وعنوان Termux من تبويب «المحرك».",
            color = CouncilColors.AshText,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(4.dp))

        InferenceProviderMode.entries.forEach { mode ->
            val selected = mode == activeMode
            val accent = when (mode) {
                InferenceProviderMode.CLOUD_OPENROUTER -> CouncilColors.AntiqueGold
                InferenceProviderMode.CLOUD_GEMINI_FREE -> CouncilColors.StructuralBlue
                InferenceProviderMode.CLOUD_GROQ_FREE -> CouncilColors.ExistentialCrimson
                InferenceProviderMode.LOCAL_TERMUX -> CouncilColors.PhenomenologicalEmerald
            }
            val isReady = when (mode) {
                InferenceProviderMode.CLOUD_OPENROUTER -> hasOpenRouterKey
                InferenceProviderMode.CLOUD_GEMINI_FREE -> hasGeminiKey
                InferenceProviderMode.CLOUD_GROQ_FREE -> hasGroqKey
                InferenceProviderMode.LOCAL_TERMUX -> true
            }
            val statusLabel = when {
                mode == InferenceProviderMode.LOCAL_TERMUX -> "بلا مفتاح • بدون إنترنت"
                isReady -> "المفتاح محفوظ وجاهز"
                else -> "أضف مفتاحاً مجانياً من «المحرك»"
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) accent.copy(alpha = 0.16f) else CouncilColors.SurfaceCardAlt,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) accent else CouncilColors.HairlineBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(mode) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${mode.arabicLabel}  •  ${mode.badgeText}",
                            color = if (selected) accent else CouncilColors.IvoryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = statusLabel,
                            color = if (isReady) CouncilColors.PhenomenologicalEmerald else CouncilColors.AshText,
                            fontSize = 11.5.sp
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "نشط",
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
