package com.dialectical.council.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dialectical.council.data.local.db.entity.DraftVersionEntity
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.ui.theme.CouncilColors
import com.dialectical.council.ui.theme.PoetryVerseTextStyle
import com.dialectical.council.ui.theme.accentColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhilosopherMessageCard(
    agentRole: AgentRole,
    content: String,
    modelId: String,
    roundIndex: Int,
    isStreaming: Boolean = false,
    isPartial: Boolean = false,
    referencedSources: List<String> = emptyList(),
    appliedProtocols: List<String> = emptyList(),
    onCopy: () -> Unit = {},
    onSaveQuote: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = agentRole.accentColor()
    val pulseTransition = rememberInfiniteTransition(label = "ssePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CouncilColors.SurfaceElevated,
        border = BorderStroke(
            width = if (agentRole == AgentRole.DIALECTICAL_SYNTHESIZER || isStreaming) 1.2.dp else 1.dp,
            color = accent.copy(alpha = if (isStreaming) 0.75f else 0.38f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // رأس البطاقة: هوية الفيلسوف + الجولة + النموذج
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .alpha(if (isStreaming) pulseAlpha else 1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = agentRole.arabicName,
                            color = accent,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isStreaming) "يبثّ الآن…" else "${agentRole.subtitle} • جولة $roundIndex",
                            color = CouncilColors.AshText,
                            fontSize = 11.5.sp
                        )
                    }
                }
                if (modelId.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CouncilColors.SurfaceCardAlt,
                        border = BorderStroke(0.8.dp, CouncilColors.HairlineBorder)
                    ) {
                        Text(
                            text = modelId.substringAfterLast('/'),
                            color = CouncilColors.DimText,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = accent.copy(alpha = 0.18f))
            Spacer(modifier = Modifier.height(10.dp))

            // متن الرد النقدي والشعري
            Text(
                text = content.ifBlank { if (isStreaming) "جارٍ استحضار الحجة…" else "" },
                color = CouncilColors.IvoryText,
                fontSize = 14.5.sp,
                lineHeight = 25.sp
            )

            if (isPartial) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "— تم إيقاف البث وحفظ ما وُلِّد حتى لحظة المقاطعة",
                    color = CouncilColors.ExistentialCrimson.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }

            // شارات المراجع والبروتوكولات المستشهد بها
            if (!isStreaming && (referencedSources.isNotEmpty() || appliedProtocols.isNotEmpty())) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    referencedSources.take(3).forEach { source ->
                        CitationTag(
                            label = "مرجع: $source",
                            tint = CouncilColors.AntiqueGold
                        )
                    }
                    appliedProtocols.take(2).forEach { protocol ->
                        CitationTag(
                            label = "بروتوكول: $protocol",
                            tint = accent
                        )
                    }
                }
            }

            // أزرار الحفظ والنسخ
            if (!isStreaming && content.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallActionLabel(
                        icon = Icons.Rounded.BookmarkAdd,
                        label = "حفظ شذرة",
                        tint = CouncilColors.AntiqueGold,
                        onClick = onSaveQuote
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    SmallActionLabel(
                        icon = Icons.Rounded.ContentCopy,
                        label = "نسخ",
                        tint = CouncilColors.AshText,
                        onClick = onCopy
                    )
                }
            }
        }
    }
}

@Composable
fun PoetMessageCard(
    content: String,
    roundIndex: Int,
    onSaveQuote: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CouncilColors.SurfaceCardAlt,
        border = BorderStroke(1.dp, CouncilColors.AntiqueGold.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الشاعر • جولة $roundIndex",
                    color = CouncilColors.AntiqueGold,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                SmallActionLabel(
                    icon = Icons.Rounded.BookmarkAdd,
                    label = "شذرة",
                    tint = CouncilColors.AntiqueGold,
                    onClick = onSaveQuote
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                style = PoetryVerseTextStyle
            )
        }
    }
}

@Composable
fun PinnedCollapsibleDraftCard(
    currentDraft: String,
    currentVersionNumber: Int,
    draftVersions: List<DraftVersionEntity>,
    onEditDraftClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedVersionIndex by remember(draftVersions.size) {
        mutableIntStateOf((draftVersions.size - 1).coerceAtLeast(0))
    }

    val displayedDraft = draftVersions.getOrNull(selectedVersionIndex)?.draftText ?: currentDraft
    val displayedVersionNumber = draftVersions.getOrNull(selectedVersionIndex)?.versionNumber ?: currentVersionNumber

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CouncilColors.SurfaceElevated,
        border = BorderStroke(1.dp, CouncilColors.AntiqueGold.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CouncilColors.AntiqueGold.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "ن$displayedVersionNumber",
                            color = CouncilColors.AntiqueGold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = displayedDraft.replace('\n', ' '),
                        color = CouncilColors.IvoryText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "طي أو توسيع المسودة",
                    tint = CouncilColors.AntiqueGold,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider(color = CouncilColors.HairlineBorder)
                    Spacer(modifier = Modifier.height(10.dp))

                    if (draftVersions.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            draftVersions.forEachIndexed { idx, version ->
                                val selected = idx == selectedVersionIndex
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) {
                                        CouncilColors.AntiqueGold.copy(alpha = 0.22f)
                                    } else {
                                        CouncilColors.SurfaceCardAlt
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CouncilColors.AntiqueGold else CouncilColors.HairlineBorder
                                    ),
                                    modifier = Modifier.clickable { selectedVersionIndex = idx }
                                ) {
                                    Text(
                                        text = "النسخة ن${version.versionNumber}",
                                        color = if (selected) CouncilColors.AntiqueGold else CouncilColors.AshText,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Text(
                        text = displayedDraft,
                        style = PoetryVerseTextStyle
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onEditDraftClick) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = CouncilColors.AntiqueGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تطوير المسودة كنسخة جديدة",
                                color = CouncilColors.AntiqueGold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CitationTag(label: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(0.7.dp, tint.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            color = tint,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SmallActionLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, color = tint, fontSize = 11.5.sp)
    }
}

@Composable
fun EmptyStageStateCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CouncilColors.SurfaceElevated,
        border = BorderStroke(1.dp, CouncilColors.HairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = CouncilColors.AntiqueGold,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                color = CouncilColors.AshText,
                fontSize = 13.5.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
