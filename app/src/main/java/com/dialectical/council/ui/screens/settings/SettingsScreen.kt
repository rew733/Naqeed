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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dialectical.council.domain.model.AgentModelSettings
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.InferenceProviderMode
import com.dialectical.council.ui.theme.CouncilColors
import com.dialectical.council.ui.theme.accentColor

private val presetGeminiFreeModels = listOf(
    "gemini-2.5-flash",
    "gemini-2.5-flash-lite",
    "gemini-2.0-flash"
)

private val presetGroqFreeModels = listOf(
    "llama-3.3-70b-versatile",
    "qwen/qwen3-32b",
    "llama-3.1-8b-instant",
    "meta-llama/llama-4-scout-17b-16e-instruct"
)

private val presetLocalEndpoints = listOf(
    "Termux llama-server" to "http://127.0.0.1:8080/v1/chat/completions",
    "Ollama محلي" to "http://127.0.0.1:11434/v1/chat/completions"
)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onShowSnackbar: (String) -> Unit
) {
    val hasOpenRouterKey by viewModel.hasApiKey.collectAsStateWithLifecycle()
    val hasGeminiKey by viewModel.hasGeminiApiKey.collectAsStateWithLifecycle()
    val hasGroqKey by viewModel.hasGroqApiKey.collectAsStateWithLifecycle()
    val savedSettings by viewModel.modelSettings.collectAsStateWithLifecycle()

    val isTestingOpenRouter by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val openRouterTestMsg by viewModel.connectionTestMessage.collectAsStateWithLifecycle()
    val openRouterTestOk by viewModel.connectionTestSuccess.collectAsStateWithLifecycle()
    val isFetchingFreeModels by viewModel.isFetchingFreeModels.collectAsStateWithLifecycle()
    val liveFreeModels by viewModel.liveFreeOpenRouterModels.collectAsStateWithLifecycle()

    val isTestingGemini by viewModel.isTestingGemini.collectAsStateWithLifecycle()
    val geminiTestMsg by viewModel.geminiTestMessage.collectAsStateWithLifecycle()
    val geminiTestOk by viewModel.geminiTestSuccess.collectAsStateWithLifecycle()

    val isTestingGroq by viewModel.isTestingGroq.collectAsStateWithLifecycle()
    val groqTestMsg by viewModel.groqTestMessage.collectAsStateWithLifecycle()
    val groqTestOk by viewModel.groqTestSuccess.collectAsStateWithLifecycle()

    val isTestingLocal by viewModel.isTestingLocal.collectAsStateWithLifecycle()
    val localTestMsg by viewModel.localTestMessage.collectAsStateWithLifecycle()
    val localTestOk by viewModel.localTestSuccess.collectAsStateWithLifecycle()

    var openRouterKeyInput by remember { mutableStateOf("") }
    var geminiKeyInput by remember { mutableStateOf("") }
    var groqKeyInput by remember { mutableStateOf("") }

    var defaultModel by remember(savedSettings) { mutableStateOf(savedSettings.defaultModelId) }
    var structuralModel by remember(savedSettings) { mutableStateOf(savedSettings.structuralModelOverride) }
    var existentialModel by remember(savedSettings) { mutableStateOf(savedSettings.existentialModelOverride) }
    var phenomenologicalModel by remember(savedSettings) { mutableStateOf(savedSettings.phenomenologicalModelOverride) }
    var synthesizerModel by remember(savedSettings) { mutableStateOf(savedSettings.synthesizerModelOverride) }

    var geminiModel by remember(savedSettings) { mutableStateOf(savedSettings.geminiModelId) }
    var groqModel by remember(savedSettings) { mutableStateOf(savedSettings.groqModelId) }
    var localServerUrl by remember(savedSettings) { mutableStateOf(savedSettings.localServerUrl) }
    var localModelName by remember(savedSettings) { mutableStateOf(savedSettings.localModelName) }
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
                    text = "محرك الذكاء الاصطناعي (مجاني ومحلي)",
                    color = CouncilColors.AntiqueGold,
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "جميع الأوضاع الأربعة تعمل مجاناً دون أي حساب مدفوع؛ بدّل بينها بحرية تامة",
                    color = CouncilColors.AshText,
                    fontSize = 12.sp
                )
            }
        }

        // 1. شبكة المزوّدات المجانية والمحلية (2x2)
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CouncilColors.SurfaceElevated,
                border = BorderStroke(1.dp, CouncilColors.AntiqueGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "اختر مزوّد التشغيل النشط",
                        color = CouncilColors.IvoryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProviderModeCard(
                            title = "OpenRouter مجاني",
                            subtitle = "تلقائي openrouter/free + :free",
                            statusText = if (hasOpenRouterKey) "مفتاح جاهز" else "يحتاج مفتاح مجاني",
                            statusReady = hasOpenRouterKey,
                            selected = savedSettings.providerMode == InferenceProviderMode.CLOUD_OPENROUTER,
                            accent = CouncilColors.AntiqueGold,
                            onClick = { viewModel.setProviderMode(InferenceProviderMode.CLOUD_OPENROUTER) },
                            modifier = Modifier.weight(1f)
                        )
                        ProviderModeCard(
                            title = "Gemini مجاني",
                            subtitle = "Google AI Studio • عربي قوي",
                            statusText = if (hasGeminiKey) "مفتاح جاهز" else "مفتاح مجاني بلا بطاقة",
                            statusReady = hasGeminiKey,
                            selected = savedSettings.providerMode == InferenceProviderMode.CLOUD_GEMINI_FREE,
                            accent = CouncilColors.StructuralBlue,
                            onClick = { viewModel.setProviderMode(InferenceProviderMode.CLOUD_GEMINI_FREE) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProviderModeCard(
                            title = "Groq مجاني",
                            subtitle = "سرعة فائقة • 70B و Qwen",
                            statusText = if (hasGroqKey) "مفتاح جاهز" else "مفتاح مجاني بلا بطاقة",
                            statusReady = hasGroqKey,
                            selected = savedSettings.providerMode == InferenceProviderMode.CLOUD_GROQ_FREE,
                            accent = CouncilColors.ExistentialCrimson,
                            onClick = { viewModel.setProviderMode(InferenceProviderMode.CLOUD_GROQ_FREE) },
                            modifier = Modifier.weight(1f)
                        )
                        ProviderModeCard(
                            title = "محلي (Termux)",
                            subtitle = "بدون إنترنت • بلا مفاتيح",
                            statusText = "مجاني للأبد",
                            statusReady = true,
                            selected = savedSettings.providerMode == InferenceProviderMode.LOCAL_TERMUX,
                            accent = CouncilColors.PhenomenologicalEmerald,
                            onClick = { viewModel.setProviderMode(InferenceProviderMode.LOCAL_TERMUX) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. بطاقة إعدادات المزوّد المختار حالياً
        when (savedSettings.providerMode) {
            InferenceProviderMode.CLOUD_OPENROUTER -> {
                // تنبيه فوري إذا كان النموذج المحفوظ سابقاً مدفوعاً
                if (savedSettings.isLikelyPaidOpenRouterModel(defaultModel)) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CouncilColors.ExistentialCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CouncilColors.ExistentialCrimson.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "تنبيه: النموذج الحالي ($defaultModel) قد يتطلب رصيداً مدفوعاً!",
                                    color = CouncilColors.IvoryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Button(
                                    onClick = {
                                        defaultModel = AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL
                                        structuralModel = ""
                                        existentialModel = ""
                                        phenomenologicalModel = ""
                                        synthesizerModel = ""
                                        viewModel.switchOpenRouterToAutoFree()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CouncilColors.PhenomenologicalEmerald,
                                        contentColor = CouncilColors.StageObsidian
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("التحويل الفوري للتلقائي المجاني (openrouter/free)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                item {
                    EncryptedApiKeyCard(
                        title = "مفتاح OpenRouter المجاني",
                        helperText = "يعمل المفتاح المجاني بلا رصيد مع openrouter/free وجميع النماذج التي تنتهي بـ :free.",
                        placeholderExisting = "أدخل مفتاحاً جديداً للاستبدال (sk-or-v1-...)",
                        placeholderEmpty = "sk-or-v1-...",
                        hasKey = hasOpenRouterKey,
                        keyInput = openRouterKeyInput,
                        onKeyInputChange = { openRouterKeyInput = it },
                        accent = CouncilColors.AntiqueGold,
                        isTesting = isTestingOpenRouter,
                        testMessage = openRouterTestMsg,
                        testSuccess = openRouterTestOk,
                        onSaveKey = {
                            viewModel.saveApiKey(openRouterKeyInput)
                            openRouterKeyInput = ""
                        },
                        onTestKey = { viewModel.testApiKey(openRouterKeyInput) }
                    )
                }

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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "نماذج OpenRouter المجانية 100%",
                                    color = CouncilColors.AntiqueGold,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    onClick = { viewModel.fetchLiveOpenRouterFreeModels() },
                                    enabled = !isFetchingFreeModels,
                                    border = BorderStroke(1.dp, CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    if (isFetchingFreeModels) {
                                        CircularProgressIndicator(
                                            color = CouncilColors.PhenomenologicalEmerald,
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = CouncilColors.PhenomenologicalEmerald,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("جلب المجاني الآن", color = CouncilColors.PhenomenologicalEmerald, fontSize = 11.5.sp)
                                    }
                                }
                            }

                            Text(
                                text = "النموذج الافتراضي «openrouter/free» يختار تلقائياً أقوى نموذج مجاني يعمل حالياً. اضغط «جلب المجاني الآن» لعرض كافة النماذج المجانية المتاحة اليوم.",
                                color = CouncilColors.AshText,
                                fontSize = 11.5.sp,
                                lineHeight = 18.sp
                            )

                            OutlinedTextField(
                                value = defaultModel,
                                onValueChange = { defaultModel = it },
                                label = { Text("النموذج الافتراضي الموحّد (مجاني)") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CouncilColors.AntiqueGold,
                                    unfocusedBorderColor = CouncilColors.HairlineBorder,
                                    focusedTextColor = CouncilColors.IvoryText,
                                    unfocusedTextColor = CouncilColors.IvoryText
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                liveFreeModels.forEach { model ->
                                    val isSelected = defaultModel == model.id
                                    val shortLabel = if (model.id == AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL) {
                                        "تلقائي مجاني (openrouter/free)"
                                    } else {
                                        model.id.substringAfter('/')
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.18f) else CouncilColors.SurfaceCardAlt,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) CouncilColors.PhenomenologicalEmerald else CouncilColors.HairlineBorder
                                        ),
                                        modifier = Modifier.clickable { defaultModel = model.id }
                                    ) {
                                        Text(
                                            text = shortLabel,
                                            color = if (isSelected) CouncilColors.PhenomenologicalEmerald else CouncilColors.IvoryText,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = CouncilColors.HairlineBorder)
                            Text(
                                text = "تخصيص مستقل لكل وكيل (اختياري — اتركه فارغاً لاستخدام الافتراضي المجاني):",
                                color = CouncilColors.AshText,
                                fontSize = 11.5.sp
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

                            Button(
                                onClick = {
                                    viewModel.saveModelSettings(
                                        savedSettings.copy(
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
                                Text("حفظ نماذج OpenRouter", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            InferenceProviderMode.CLOUD_GEMINI_FREE -> {
                item {
                    EncryptedApiKeyCard(
                        title = "مفتاح Google Gemini المجاني (AI Studio)",
                        helperText = "مجاني بالكامل بدون بطاقة بنكية من aistudio.google.com/apikey — قوي جداً في اللغة العربية وتطبيق البروتوكولات الشعرية.",
                        placeholderExisting = "أدخل مفتاح Gemini جديداً للاستبدال (AIza...)",
                        placeholderEmpty = "AIza...",
                        hasKey = hasGeminiKey,
                        keyInput = geminiKeyInput,
                        onKeyInputChange = { geminiKeyInput = it },
                        accent = CouncilColors.StructuralBlue,
                        isTesting = isTestingGemini,
                        testMessage = geminiTestMsg,
                        testSuccess = geminiTestOk,
                        onSaveKey = {
                            viewModel.saveGeminiApiKey(geminiKeyInput)
                            geminiKeyInput = ""
                        },
                        onTestKey = { viewModel.testGeminiApiKey(geminiKeyInput) }
                    )
                }

                item {
                    SimpleFreeModelCard(
                        title = "نموذج Google Gemini المجاني",
                        accent = CouncilColors.StructuralBlue,
                        modelValue = geminiModel,
                        onModelChange = { geminiModel = it },
                        presets = presetGeminiFreeModels,
                        onSave = { viewModel.saveGeminiModel(geminiModel) }
                    )
                }
            }

            InferenceProviderMode.CLOUD_GROQ_FREE -> {
                item {
                    EncryptedApiKeyCard(
                        title = "مفتاح Groq المجاني (سرعة فائقة)",
                        helperText = "مجاني بالكامل بدون بطاقة بنكية من console.groq.com/keys — يشغّل نماذج 70B و Qwen بسرعة شبه لحظية.",
                        placeholderExisting = "أدخل مفتاح Groq جديداً للاستبدال (gsk_...)",
                        placeholderEmpty = "gsk_...",
                        hasKey = hasGroqKey,
                        keyInput = groqKeyInput,
                        onKeyInputChange = { groqKeyInput = it },
                        accent = CouncilColors.ExistentialCrimson,
                        isTesting = isTestingGroq,
                        testMessage = groqTestMsg,
                        testSuccess = groqTestOk,
                        onSaveKey = {
                            viewModel.saveGroqApiKey(groqKeyInput)
                            groqKeyInput = ""
                        },
                        onTestKey = { viewModel.testGroqApiKey(groqKeyInput) }
                    )
                }

                item {
                    SimpleFreeModelCard(
                        title = "نموذج Groq المجاني",
                        accent = CouncilColors.ExistentialCrimson,
                        modelValue = groqModel,
                        onModelChange = { groqModel = it },
                        presets = presetGroqFreeModels,
                        onSave = { viewModel.saveGroqModel(groqModel) }
                    )
                }
            }

            InferenceProviderMode.LOCAL_TERMUX -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CouncilColors.SurfaceElevated,
                        border = BorderStroke(1.dp, CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "إعدادات الخادم المحلي (Termux — بدون إنترنت)",
                                color = CouncilColors.PhenomenologicalEmerald,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يتصل مباشرة بخادم OpenAI-compatible مثل llama-server في Termux دون مفتاح API ودون حدود يومية، مع سياق خفيف يناسب نماذج 3B.",
                                color = CouncilColors.AshText,
                                fontSize = 12.sp,
                                lineHeight = 19.sp
                            )

                            OutlinedTextField(
                                value = localServerUrl,
                                onValueChange = { localServerUrl = it },
                                label = { Text("عنوان الخادم المحلي (قابل للتعديل)") },
                                placeholder = { Text(AgentModelSettings.DEFAULT_LOCAL_SERVER_URL, color = CouncilColors.DimText) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CouncilColors.PhenomenologicalEmerald,
                                    unfocusedBorderColor = CouncilColors.HairlineBorder,
                                    focusedTextColor = CouncilColors.IvoryText,
                                    unfocusedTextColor = CouncilColors.IvoryText
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                presetLocalEndpoints.forEach { (label, endpoint) ->
                                    val selected = localServerUrl == endpoint
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CouncilColors.SurfaceCardAlt,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) CouncilColors.PhenomenologicalEmerald else CouncilColors.HairlineBorder
                                        ),
                                        modifier = Modifier.clickable { localServerUrl = endpoint }
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) CouncilColors.PhenomenologicalEmerald else CouncilColors.AshText,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = localModelName,
                                onValueChange = { localModelName = it },
                                label = { Text("اسم النموذج المحلي") },
                                placeholder = { Text("local", color = CouncilColors.DimText) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CouncilColors.PhenomenologicalEmerald,
                                    unfocusedBorderColor = CouncilColors.HairlineBorder,
                                    focusedTextColor = CouncilColors.IvoryText,
                                    unfocusedTextColor = CouncilColors.IvoryText
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.saveLocalServerConfig(localServerUrl, localModelName) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CouncilColors.PhenomenologicalEmerald,
                                        contentColor = CouncilColors.StageObsidian
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("حفظ الإعداد المحلي", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                }

                                OutlinedButton(
                                    onClick = { viewModel.testLocalServer(localServerUrl) },
                                    enabled = !isTestingLocal && localServerUrl.isNotBlank(),
                                    border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isTestingLocal) {
                                        CircularProgressIndicator(
                                            color = CouncilColors.PhenomenologicalEmerald,
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text("اختبار Termux", color = CouncilColors.IvoryText, fontSize = 12.5.sp)
                                    }
                                }
                            }

                            localTestMsg?.let { msg ->
                                Text(
                                    text = msg,
                                    color = if (localTestOk == true) {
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
            }
        }

        // 3. إعداد عام: وضع التعمّق والتفصيل اللغوي
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CouncilColors.SurfaceElevated,
                border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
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
                        onCheckedChange = { checked ->
                            deepModeDefault = checked
                            viewModel.saveModelSettings(savedSettings.copy(deepAnalysisModeDefault = checked))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CouncilColors.StageObsidian,
                            checkedTrackColor = CouncilColors.AntiqueGold
                        )
                    )
                }
            }
        }

        // 4. ميثاق الخصوصية والملكية الفكرية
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
                        text = "تُحفظ قصائدك ودواوينك وبروتوكولاتك ومفاتيحك مشفّرةً محلياً فقط داخل جهازك. وعند اختيار «محلي (Termux)» يعمل المختبر بنسبة 100% دون إنترنت.",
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
private fun ProviderModeCard(
    title: String,
    subtitle: String,
    statusText: String,
    statusReady: Boolean,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else CouncilColors.SurfaceCardAlt,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else CouncilColors.HairlineBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                color = if (selected) accent else CouncilColors.IvoryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = CouncilColors.AshText,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = if (statusReady) {
                    CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.16f)
                } else {
                    CouncilColors.SurfaceElevated
                }
            ) {
                Text(
                    text = statusText,
                    color = if (statusReady) CouncilColors.PhenomenologicalEmerald else CouncilColors.DimText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun EncryptedApiKeyCard(
    title: String,
    helperText: String,
    placeholderExisting: String,
    placeholderEmpty: String,
    hasKey: Boolean,
    keyInput: String,
    onKeyInputChange: (String) -> Unit,
    accent: Color,
    isTesting: Boolean,
    testMessage: String?,
    testSuccess: Boolean?,
    onSaveKey: () -> Unit,
    onTestKey: () -> Unit
) {
    var showKey by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CouncilColors.SurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = CouncilColors.IvoryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasKey) {
                        CouncilColors.PhenomenologicalEmerald.copy(alpha = 0.16f)
                    } else {
                        CouncilColors.ExistentialCrimson.copy(alpha = 0.16f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasKey) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = CouncilColors.PhenomenologicalEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (hasKey) "محفوظ ومشفّر" else "غير مُعدّ",
                            color = if (hasKey) CouncilColors.PhenomenologicalEmerald else CouncilColors.ExistentialCrimson,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = helperText,
                color = CouncilColors.AshText,
                fontSize = 11.5.sp,
                lineHeight = 18.sp
            )

            OutlinedTextField(
                value = keyInput,
                onValueChange = onKeyInputChange,
                placeholder = {
                    Text(
                        text = if (hasKey) placeholderExisting else placeholderEmpty,
                        color = CouncilColors.DimText,
                        fontSize = 12.5.sp
                    )
                },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "إظهار أو إخفاء المفتاح",
                            tint = CouncilColors.AshText
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = CouncilColors.HairlineBorder,
                    focusedTextColor = CouncilColors.IvoryText,
                    unfocusedTextColor = CouncilColors.IvoryText
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveKey,
                    enabled = keyInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = CouncilColors.StageObsidian
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("حفظ المفتاح مشفراً", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onTestKey,
                    enabled = !isTesting && (keyInput.isNotBlank() || hasKey),
                    border = BorderStroke(1.dp, CouncilColors.HairlineBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            color = accent,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("اختبار الاتصال", color = CouncilColors.IvoryText, fontSize = 12.sp)
                    }
                }
            }

            testMessage?.let { msg ->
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

@Composable
private fun SimpleFreeModelCard(
    title: String,
    accent: Color,
    modelValue: String,
    onModelChange: (String) -> Unit,
    presets: List<String>,
    onSave: () -> Unit
) {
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
                text = title,
                color = accent,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = modelValue,
                onValueChange = onModelChange,
                label = { Text("معرّف النموذج المجاني") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = CouncilColors.HairlineBorder,
                    focusedTextColor = CouncilColors.IvoryText,
                    unfocusedTextColor = CouncilColors.IvoryText
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { preset ->
                    val isSelected = modelValue == preset
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) accent.copy(alpha = 0.18f) else CouncilColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, if (isSelected) accent else CouncilColors.HairlineBorder),
                        modifier = Modifier.clickable { onModelChange(preset) }
                    ) {
                        Text(
                            text = preset.substringAfter('/'),
                            color = if (isSelected) accent else CouncilColors.IvoryText,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = CouncilColors.StageObsidian
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("حفظ النموذج المجاني", fontWeight = FontWeight.Bold)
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
            placeholder = { Text("استخدام النموذج الافتراضي المجاني", color = CouncilColors.DimText, fontSize = 12.sp) },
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
