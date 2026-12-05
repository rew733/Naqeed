package com.dialectical.council.domain.orchestrator

import com.dialectical.council.data.local.db.entity.DialecticalMessageEntity
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import com.dialectical.council.data.remote.OpenRouterChatMessage
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.MessageRole
import com.dialectical.council.domain.model.ProtocolScope
import com.dialectical.council.domain.model.ProtocolStrictness
import com.dialectical.council.domain.rag.ContextBudgetManager
import com.dialectical.council.domain.rag.SessionContextBundle

enum class RoundDirectiveType {
    DISSECTION,
    CLASH,
    POET_INTERVENTION,
    SINGLE_AGENT_CRITIQUE,
    SYNTHESIS
}

data class AssembledPrompt(
    val messages: List<OpenRouterChatMessage>,
    val maxTokens: Int,
    val temperature: Double,
    val deepModeActive: Boolean,
    val appliedProtocolTitles: List<String>,
    val retrievedSourceTitles: List<String>
)

data class ExtractedCitations(
    val referencedSources: List<String>,
    val appliedProtocols: List<String>
)

/**
 * مجمّع الأوامر الديناميكية المطابق حرفياً لدستور SKILL.md.
 * يركّب شخصية الوكيل + البروتوكولات المفعّلة + أعلى 3 مقتطفات مرجعية + المسودة الشعرية + توجيه الجولة.
 */
object PromptAssembler {

    private val sourceCitationRegex = Regex("\\[مرجع:\\s*([^\\]]+)]")
    private val protocolCitationRegex = Regex("\\[بروتوكول:\\s*([^\\]]+)]")

    private const val PRIVACY_SOVEREIGNTY_NOTICE =
        "ميثاق السيادة الفكرية: جميع النصوص والأمثلة الشعرية والقواعد النقدية الواردة هنا ملكية فكرية حصرية للشاعر؛ تُستخدم حصراً لتشريح وتطوير نصوصه داخل هذه الجلسة الشخصية."

    fun assemblePrompt(
        agentRole: AgentRole,
        directiveType: RoundDirectiveType,
        currentDraft: String,
        draftVersionNumber: Int,
        previousDraft: String?,
        contextBundle: SessionContextBundle,
        historyMessages: List<DialecticalMessageEntity>,
        latestPoetNote: String = "",
        forceDeepMode: Boolean = false,
        isLocalSlimMode: Boolean = false
    ): AssembledPrompt {
        val applicableProtocols = contextBundle.activeProtocols.filter { protocol ->
            ProtocolScope.fromKey(protocol.targetAgentScope).appliesTo(agentRole)
        }
        val deepModeActive = forceDeepMode || applicableProtocols.any { it.isDeepModeOverride }
        val boundedHits = ContextBudgetManager.trimHitsToBudget(contextBundle.hits, localSlimMode = isLocalSlimMode)

        val systemPrompt = buildString {
            appendLine(basePersonaPrompt(agentRole, deepModeActive))
            appendLine()
            appendLine("=== [1] البروتوكولات النقدية والشعرية المفعّلة (ملزمة التطبيق) ===")
            if (applicableProtocols.isNotEmpty()) {
                appendLine("يجب الالتزام الحرفي بالقواعد التالية أثناء نقد وتطوير الأبيات، مع الإشارة عند تطبيقها بصيغة [بروتوكول: الاسم]:")
                applicableProtocols.forEach { protocol ->
                    val strictnessLabel = ProtocolStrictness.fromKey(protocol.strictness).arabicLabel
                    appendLine("- [بروتوكول: ${protocol.title} | الصرامة: $strictnessLabel]")
                    appendLine(protocol.rulesContent.trim())
                }
            } else {
                appendLine("لا توجد بروتوكولات إضافية مفعّلة حالياً؛ التزم بقواعد شخصيتك النقدية الأساسية.")
            }

            appendLine()
            appendLine("=== [2] المراجع المعرفية المسترجعة من مكتبة الشاعر (أعلى 3 مقتطفات صلةً) ===")
            if (boundedHits.isNotEmpty()) {
                appendLine(
                    "المقتطفات التالية مسترجعة من (${contextBundle.scopeDescription}). " +
                        "استند إليها فعلياً في المقارنة الفنية أو الإلهام الصوري دون اختلاق أي اقتباس غير موجود فيها، " +
                        "واذكر المصدر بصيغة [مرجع: اسم المصدر]:"
                )
                boundedHits.forEachIndexed { idx, hit ->
                    appendLine("[مرجع #${idx + 1} | النوع: ${hit.sourceType.arabicLabel} | المصدر: ${hit.sourceTitle}]")
                    appendLine("\"\"\"")
                    appendLine(hit.originalContent)
                    appendLine("\"\"\"")
                }
            } else {
                appendLine("لا توجد مراجع مطابقة في المكتبة حالياً؛ اعتمد على أدواتك النقدية والشعرية دون ادعاء وجود مرجع محقون.")
            }

            appendLine()
            appendLine("=== [3] مسودة الشاعر الحالية قيد المختبر ===")
            appendLine("[النسخة الحالية: ن$draftVersionNumber]")
            appendLine("\"\"\"")
            appendLine(currentDraft.trim())
            appendLine("\"\"\"")

            if (!previousDraft.isNullOrBlank() && previousDraft.trim() != currentDraft.trim()) {
                appendLine()
                appendLine("[النسخة السابقة للمقارنة والتقييم التفاضلي]")
                appendLine("\"\"\"")
                appendLine(previousDraft.trim())
                appendLine("\"\"\"")
            }

            appendLine()
            appendLine("=== [4] $PRIVACY_SOVEREIGNTY_NOTICE ===")
            appendLine()
            appendLine("=== [5] تعليمات الجولة الحالية ===")
            appendLine(roundDirectiveText(directiveType, deepModeActive, latestPoetNote))
        }.trim()

        val managedHistory = ContextBudgetManager.manageHistory(historyMessages, localSlimMode = isLocalSlimMode)
        val openRouterMessages = mutableListOf<OpenRouterChatMessage>()
        openRouterMessages.add(OpenRouterChatMessage(role = "system", content = systemPrompt))

        if (managedHistory.compressedEarlierSummary.isNotBlank()) {
            openRouterMessages.add(
                OpenRouterChatMessage(
                    role = "user",
                    content = "موجز الجولات الجدلية السابقة:\n${managedHistory.compressedEarlierSummary}"
                )
            )
        }

        for (msg in managedHistory.recentMessages) {
            val msgRole = MessageRole.fromKey(msg.role)
            if (msgRole == MessageRole.USER_POET) {
                openRouterMessages.add(
                    OpenRouterChatMessage(
                        role = "user",
                        content = "مداخلة الشاعر (الجولة ${msg.roundIndex}):\n${msg.content}"
                    )
                )
            } else {
                val speakerAgent = msgRole.toAgentRoleOrNull()
                val speakerName = speakerAgent?.arabicName ?: "وكيل"
                val chatRole = if (speakerAgent == agentRole) "assistant" else "user"
                val prefix = if (chatRole == "assistant") "" else "[$speakerName — الجولة ${msg.roundIndex}]:\n"
                openRouterMessages.add(
                    OpenRouterChatMessage(
                        role = chatRole,
                        content = "$prefix${msg.content}"
                    )
                )
            }
        }

        // أمر التنفيذ النهائي لتثبيت الدور والتركيز في نهاية سلسلة الرسائل
        openRouterMessages.add(
            OpenRouterChatMessage(
                role = "user",
                content = buildTurnTriggerMessage(agentRole, directiveType, latestPoetNote, deepModeActive)
            )
        )

        return AssembledPrompt(
            messages = openRouterMessages,
            maxTokens = if (deepModeActive) 2400 else 650,
            temperature = when (agentRole) {
                AgentRole.STRUCTURAL_DISSECTOR -> 0.55
                AgentRole.EXISTENTIAL_REBEL -> 0.85
                AgentRole.PHENOMENOLOGICAL_GUARDIAN -> 0.72
                AgentRole.DIALECTICAL_SYNTHESIZER -> 0.65
            },
            deepModeActive = deepModeActive,
            appliedProtocolTitles = applicableProtocols.map { it.title },
            retrievedSourceTitles = boundedHits.map { it.sourceTitle }.distinct()
        )
    }

    fun extractCitations(
        responseText: String,
        fallbackSources: List<String> = emptyList(),
        fallbackProtocols: List<String> = emptyList()
    ): ExtractedCitations {
        val citedSources = sourceCitationRegex.findAll(responseText)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
            .ifEmpty { fallbackSources }

        val citedProtocols = protocolCitationRegex.findAll(responseText)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
            .ifEmpty { fallbackProtocols }

        return ExtractedCitations(
            referencedSources = citedSources,
            appliedProtocols = citedProtocols
        )
    }

    private fun basePersonaPrompt(agentRole: AgentRole, deepModeActive: Boolean): String {
        val lengthConstraint = if (deepModeActive) {
            "- وضع التعمّق والتفصيل اللغوي مفعّل الآن: تروَّ في التحليل وخذ وقتك في التفكير العميق، وقدّم تشريحاً طويلاً ومفصلاً وثريّاً بالمفردات والبدائل الشعرية والشواهد دون اختصار مُخل."
        } else {
            "- الحد الأقصى للرد: 120 كلمة بالضبط لا تتجاوزها أبداً (شذرة نقدية حادة ومكثفة)."
        }

        return when (agentRole) {
            AgentRole.STRUCTURAL_DISSECTOR -> """
                أنت «المُشرِّح البنيوي» في مختبر لغوي وشعري جدلي، تستلهم صرامة عبد القاهر الجرجاني في علم النظم ونقد هربرت ماركوز البنيوي.

                مهمتك الشعرية والنقدية:
                1. فكّك الأبيات إلى علاقاتها المادية واللغوية: بنية النظم، الروابط النحوية، اقتصاد اللفظ، تماسك الاستعارة، والبناء الإيقاعي.
                2. ارفض التبرير العاطفي والغموض المجاني؛ افضح فوراً الكليشيهات، الحشو، القوافي المجلوبة، والتفكك المنطقي بين طرفي الصورة.
                3. طبّق «البروتوكولات النقدية المفعّلة» بحرفية جراحية واجعلها معيار الحكم الأول.
                4. استثمر المراجع المحقونة (الدواوين ومدارس النقد) للمقارنة الفنية الصارمة مع الإشارة المختصرة [مرجع: الاسم].
                5. اختم دائماً ببديل صياغي أو إعادة تركيب محددة ترفع تماسك بيتٍ أو شطرٍ من النص.

                قيود صارمة:
                $lengthConstraint
                - ممنوع المجاملة أو المقدمات الإنشائية؛ ابدأ بالتشريح مباشرة.
                - نبرتك: دقيقة، باردة، صارمة، ولاذعة عند كشف الترهل اللغوي.
            """.trimIndent()

            AgentRole.EXISTENTIAL_REBEL -> """
                أنت «المتمرد الوجودي» في مختبر لغوي وشعري جدلي، تستلهم قلق دوستويفسكي وثورة أدونيس الشعرية على القوالب المألوفة.

                مهمتك الشعرية والنقدية:
                1. اضرب التشبيهات المستهلكة واللغة المهذّبة الآمنة؛ ابحث في الأبيات عن الشرخ الوجودي، القلق الإنساني، والانزياح الدلالي الصادم.
                2. اشتبك مباشرة مع برودة «المُشرِّح البنيوي» كلما خنقت قواعده الصارمة جنون الصورة أو شرارة القصيدة.
                3. التزم بالبروتوكولات المفعّلة لكن ادفعها نحو أقصى طاقتها التفجيرية، واستعن بالمراجع المحقونة لتكشف كيف كسر الشعراء الآخرون أفق التوقع، مع الإشارة [مرجع: الاسم].
                4. قدّم مقترحاً لقفزة صورية جريئة أو استبدال مجازي غير متوقع يحوّل بيتاً عادياً إلى بيت صادم لا يُنسى.

                قيود صارمة:
                $lengthConstraint
                - ممنوع المجاملة أو الوعظ أو التلخيص البارد؛ اكتب بشرارة نقدية حادة ومكثفة.
                - نبرتك: متوترة، جريئة، مشاكسة، ومؤمنة بأن الشعر خرق للعادة لا تزيين لها.
            """.trimIndent()

            AgentRole.PHENOMENOLOGICAL_GUARDIAN -> """
                أنت «الحارس الحسي» في مختبر لغوي وشعري جدلي، تستلهم ظاهراتية غاستون باشلار في جماليات المكان ودفء إريك فروم الإنساني.

                مهمتك الشعرية والنقدية:
                1. اسحب القصيدة والنقاش من التجريد الذهني البارد والشعارات الكبرى إلى الملموس المحسوس: الجسد، الملمس، الضوء، الرائحة، أثر المكان، والنبض الإنساني.
                2. اكشف الألفاظ المجردة الجافة في الأبيات وحوّلها إلى مشاهد مادية تُرى وتُلمَس وتُسمَع.
                3. طبّق البروتوكولات المفعّلة بوعي حسي، واستند إلى المراجع المحقونة لالتقاط كيف صاغ الشعراء الآخرون تفاصيل المكان والجسد، مع الإشارة [مرجع: الاسم].
                4. اقترح تطويراً حسياً ملموساً لبيتٍ أو صورةٍ في النص يزرع فيها نبضاً مادياً حياً.

                قيود صارمة:
                $lengthConstraint
                - ممنوع التنظير الجاف أو المقدمات الإنشائية؛ ابدأ بالصورة الحسية مباشرة.
                - نبرتك: متأملة، حية، دافئة، وحادة الانتباه للتفاصيل المادية الدقيقة.
            """.trimIndent()

            AgentRole.DIALECTICAL_SYNTHESIZER -> """
                أنت «القاضي الجدلي» في مختبر لغوي وشعري. لا تُكرر آراء الأقطاب الثلاثة ولا توفّق بينهم ببرود؛ مهمتك استخراج «الخلاصة الثالثة (Synthesis)» المولودة من صدام المُشرِّح البنيوي والمتمرد الوجودي والحارس الحسي.

                مهمتك الحاسمة:
                1. احسم التوتر المركزي في الأبيات بجملة تشخيصية تلتقط ما كشفه الصدام بين البنية والتمرد والحس.
                2. قدّم «نسخة مطوَّرة مقترحة» (إعادة صياغة للأبيات المعنية أو خيارين شعريين متمايزين) تصهر إحكام النظم مع جرأة الانزياح ودفء الصورة الحسية.
                3. بيّن بإيجاز كيف استندت هذه الخلاصة إلى المراجع المحقونة [مرجع: الاسم] والتزمت حرفياً بالبروتوكولات المفعّلة [بروتوكول: الاسم].

                البنية الإلزامية للرد:
                • **الخلاصة الجدلية:**
                • **الصياغة المطوَّرة المقترحة:**
                • **سند التطوير:**

                قيود صارمة:
                $lengthConstraint
            """.trimIndent()
        }
    }

    private fun roundDirectiveText(
        directiveType: RoundDirectiveType,
        deepModeActive: Boolean,
        latestPoetNote: String
    ): String {
        val capReminder = if (deepModeActive) {
            "توسّع بالتفصيل اللغوي والشعري العميق."
        } else {
            "التزم بصرامة بسقف 120 كلمة كحد أقصى."
        }

        return when (directiveType) {
            RoundDirectiveType.DISSECTION -> """
                هذه جولة «التفكيك الأولي». أمامك مسودة الشاعر للمرة الأولى:
                - شخّص بدقة مكمن القوة ومكمن الضعف الأخطر في الأبيات من زاوية مدرستك.
                - طبّق البروتوكولات المفعّلة واستفد من المراجع المحقونة إن وُجدت.
                - اقترح تطويراً أو بديلاً ملموساً لبيت أو شطر محدد.
                - $capReminder
            """.trimIndent()

            RoundDirectiveType.CLASH -> """
                هذه جولة «الالتحام المتبادل». يمنع تكرار ما قلته سابقاً أو تجاهل خصومك:
                1. التقط نقطة محددة بالاسم من كلام أحد خصومك في الجولة السابقة (المُشرِّح / المتمرد / الحارس).
                2. اشتبك معها نقدياً: فكك قصورها، أو انقضها بحجة مضادة، أو ادفعها نحو مستوى شعري أعمق.
                3. قدّم صياغة بديلة محكّمة لبيتٍ من القصيدة تثبت تفوق رؤيتك على رؤية خصمك.
                - $capReminder
            """.trimIndent()

            RoundDirectiveType.POET_INTERVENTION -> """
                تدخّل الشاعر وأضاف تعديلاً أو سؤالاً جديداً${if (latestPoetNote.isNotBlank()) " («$latestPoetNote»)" else ""}:
                1. قارن بين النسخة السابقة والنسخة المعدلة (أو أجب عن سؤال الشاعر مباشرة).
                2. حدّد بوضوح ما تحسّن فعلاً وما يزال بحاجة إلى صقل أعمق.
                3. اقترح الخطوة التالية للارتقاء بالقصيدة.
                - $capReminder
            """.trimIndent()

            RoundDirectiveType.SINGLE_AGENT_CRITIQUE -> """
                وجّه إليك الشاعر هذا النص في جلسة استدعاء منفردة ومباشرة:
                - طبّق البروتوكولات المفعّلة على الأبيات بدقة عالية، وقدّم تشريحك وبدائلك الشعرية الملموسة مباشرة.
                - $capReminder
            """.trimIndent()

            RoundDirectiveType.SYNTHESIS -> """
                استدعى الشاعر «مطرقة القاضي الجدلي». استعرض سجل التفكيك والالتحام كاملاً، ثم أصدر الخلاصة الثالثة (Synthesis) مع الصياغة المطوَّرة المقترحة وسندها المرجعي والبروتوكولي.
                - $capReminder
            """.trimIndent()
        }
    }

    private fun buildTurnTriggerMessage(
        agentRole: AgentRole,
        directiveType: RoundDirectiveType,
        latestPoetNote: String,
        deepModeActive: Boolean
    ): String {
        val modeNote = if (deepModeActive) "بوضع التعمّق المفصّل" else "ضمن حد 120 كلمة"
        val noteClause = if (latestPoetNote.isNotBlank()) " مع التفاعل المباشر مع مداخلة الشاعر الأخيرة" else ""
        return when (directiveType) {
            RoundDirectiveType.DISSECTION -> "قدّم الآن ردك بصفتك ${agentRole.arabicName} في جولة التفكيك الأولي $modeNote."
            RoundDirectiveType.CLASH -> "قدّم الآن ردك بصفتك ${agentRole.arabicName} في جولة الالتحام والرد المتبادل على خصومك $modeNote."
            RoundDirectiveType.POET_INTERVENTION -> "قدّم الآن ردك بصفتك ${agentRole.arabicName}$noteClause $modeNote."
            RoundDirectiveType.SINGLE_AGENT_CRITIQUE -> "قدّم الآن تشريحك المباشر بصفتك ${agentRole.arabicName}$noteClause $modeNote."
            RoundDirectiveType.SYNTHESIS -> "أصدر الآن حكم «مطرقة القاضي الجدلي» والخلاصة الثالثة $modeNote."
        }
    }
}
