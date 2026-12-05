package com.dialectical.council.ui.screens.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dialectical.council.domain.model.AgentModelSettings
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.ui.theme.CouncilColors
import com.dialectical.council.ui.theme.accentColor

private val presetOpenRouterModels = listOf(
    "anthropic/claude-3.7-sonnet",
    "openai/gpt-4o",
    "google/gemini-2.5-pro-preview",
    "deepseek/deepseek-chat-v3-0324"
)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onShowSnackbar: (String) -> Unit
) {
    val hasApiKey by viewModel.hasApiKey.collectAsStateWithLifecycle()
    val savedSettings by viewModel.modelSettings.collectAsStateWithLifecycle()
    val isTesting by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val testMessage by viewModel.connectionTestMessage.collectAsStateWithLifecycle()
    val testSuccess by viewModel.connectionTestSuccess.collectAsStateWithLifecycle()

    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }

    var defaultModel by remember(savedSettings) { mutableStateOf(savedSettings.defaultModelId) }
    var structuralModel by remember(savedSettings) { mutableStateOf(savedSettings.structuralModelOverride) }
    var existentialModel by remember(savedSettings) { mutableStateOf(savedSettings.existentialModelOverride) }
    var phenomenologicalModel by remember(savedSettings) { mutableStateOf(savedSettings.phenomenologicalModelOverride) }
    var synthesizerModel by remember(savedSettings) { mutableStateOf(savedSettings.synthesizerModelOverride) }
    var deepModeDefault by remember(savedSettings) { mutableStateOf(savedSettings.deepAnalysisModeDefault) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg -> onShowSnackbar(msg) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CouncilColors.StageObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "محرك OpenRouter والنماذج",
                    color = CouncilColors.AntiqueGold,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "إعداد مفتاح الاتصال المشفّر وتخصيص نموذج مستقل لكل فيلسوف في المختبر",
                    color = CouncilColors.AshText,
                    fontSize = 12.sp
                )
            }
        }

        // بطاقة مفتاح OpenRouter API
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CouncilColors.SurfaceElevated,
                border = BorderStroke(1.dp, CouncilColors.AntiqueGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مفتاح OpenRouter API",
                            color = CouncilColors.IvoryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasApiKey) {
                                CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.16f)
                            } else {
                                CouncilColors.ExistentialCrimson.copy(alpha = 0.16f)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasApiKey) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = CouncilColors.PhenomenologicalEmerald,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = if (hasApiKey) "محفوظ ومشفّر" else "غير مُعدّ",
                                    color = if (hasApiKey) {
                                        CouncilColors.PhenomenologicalEmerald
                                    } else {
                                        CouncilColors.ExistentialCrimson
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        placeholder = {
                            Text(
                                text = if (hasApiKey) "أدخل مفتاحاً جديداً للاستبدال (sk-or-v1-...)" else "sk-or-v1-...",
                                color = CouncilColors.DimText,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "إظهار أو إخفاء المفتاح",
                                    tint = CouncilColors.AshText
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CouncilColors.AntiqueGold,
                            unfocusedBorderColor = CouncilColors.HairlineBorder,
                            focusedTextColor = CouncilColors.IvoryText,
                            unfocusedTextColor = CouncilColors.IvoryText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.saveApiKey(apiKeyInput)
                                apiKeyInput = ""
                            },
                            enabled = apiKeyInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CouncilColors.AntiqueGold,
                                contentColor = CouncilColors.StageObsidian
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("حفظ المفتاح مشفراً", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }

                        OutlinedButton(
                            onClick = { viewModel.testApiKey(apiKeyInput) },
                            enabled = !isTesting && (apiKeyInput.isNotBlank() || hasApiKey),
                            border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    color = CouncilColors.AntiqueGold,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("اختبار الاتصال", color = CouncilColors.IvoryText, fontSize = 12.5.sp)
                            }
                        }
                    }

                    testMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = msg,
                            color = if (testSuccess == true) {
                                CouncilColors.PhenomenologicalEmerald
                            } else {
                                CouncilColors.ExistentialCrimson
                            },
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // بطاقة النماذج الافتراضية وتخصيص كل وكيل
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CouncilColors.SurfaceElevated,
                border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "نماذج العقول الجدلية (OpenRouter Model IDs)",
                        color = CouncilColors.AntiqueGold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = defaultModel,
                        onValueChange = { defaultModel = it },
                        label = { Text("النموذج الافتراضي الموحّد") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CouncilColors.AntiqueGold,
                            unfocusedBorderColor = CouncilColors.HairlineBorder,
                            focusedTextColor = CouncilColors.IvoryText,
                            unfocusedTextColor = CouncilColors.IvoryText
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // اقتراحات نماذج سريعة
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetOpenRouterModels.forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CouncilColors.SurfaceCardAlt,
                                border = BorderStroke(
                                    1.dp,
                                    if (defaultModel == preset) CouncilColors.AntiqueGold else CouncilColors.HairlineBorder
                                ),
                                modifier = Modifier.clickable { defaultModel = preset }
                            ) {
                                Text(
                                    text = preset.substringAfter('/'),
                                    color = if (defaultModel == preset) CouncilColors.AntiqueGold else CouncilColors.AshText,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CouncilColors.HairlineBorder)
                    Text(
                        text = "تخصيص مستقل لكل وكيل (اتركه فارغاً لاستخدام الافتراضي):",
                        color = CouncilColors.AshText,
                        fontSize = 12.sp
                    )

                    AgentModelOverrideField(
                        role = AgentRole.STRUCTURAL_DISSECTOR,
                        value = structuralModel,
                        onValueChange = { structuralModel = it }
                    )
                    AgentModelOverrideField(
                        role = AgentRole.EXISTENTIAL_REBEL,
                        value = existentialModel,
                        onValueChange = { existentialModel = it }
                    )
                    AgentModelOverrideField(
                        role = AgentRole.PHENOMENOLOGICAL_GUARDIAN,
                        value = phenomenologicalModel,
                        onValueChange = { phenomenologicalModel = it }
                    )
                    AgentModelOverrideField(
                        role = AgentRole.DIALECTICAL_SYNTHESIZER,
                        value = synthesizerModel,
                        onValueChange = { synthesizerModel = it }
                    )

                    HorizontalDivider(color = CouncilColors.HairlineBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الوضع الافتراضي: التعمّق والتفصيل اللغوي",
                                color = CouncilColors.IvoryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "عند التعطيل يلتزم الوكلاء بحد الإيجاز الصارم (120 كلمة).",
                                color = CouncilColors.AshText,
                                fontSize = 11.5.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = deepModeDefault,
                            onCheckedChange = { deepModeDefault = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CouncilColors.StageObsidian,
                                checkedTrackColor = CouncilColors.AntiqueGold
                            )
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.saveModelSettings(
                                AgentModelSettings(
                                    defaultModelId = defaultModel,
                                    structuralModelOverride = structuralModel,
                                    existentialModelOverride = existentialModel,
                                    phenomenologicalModelOverride = phenomenologicalModel,
                                    synthesizerModelOverride = synthesizerModel,
                                    deepAnalysisModeDefault = deepModeDefault
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CouncilColors.AntiqueGold,
                            contentColor = CouncilColors.StageObsidian
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("حفظ إعدادات المحرك", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ميثاق الخصوصية والملكية الفكرية
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CouncilColors.SurfaceElevated,
                border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "ميثاق الخصوصية والملكية الفكرية",
                        color = CouncilColors.AntiqueGold,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "تُحفظ قصائدك ودواوينك وبروتوكولاتك محلياً فقط داخل قاعدة بيانات هاتفك (Room) ولا تُشارك مع أي مستخدم آخر. ويُشفّر مفتاح OpenRouter عبر Android Keystore (AES-256-GCM).",
                        color = CouncilColors.AshText,
                        fontSize = 12.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AgentModelOverrideField(
    role: AgentRole,
    value: String,
    onValueChange: (String) -> Unit
) {
    val accent = role.accentColor()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${role.arabicName} (${role.subtitle})",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text("استخدام النموذج الافتراضي", color = CouncilColors.DimText, fontSize = 12.5.sp) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = CouncilColors.HairlineBorder,
                focusedTextColor = CouncilColors.IvoryText,
                unfocusedTextColor = CouncilColors.IvoryText
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
