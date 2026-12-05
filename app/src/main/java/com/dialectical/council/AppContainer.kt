package com.dialectical.council

import android.content.Context
import com.dialectical.council.data.local.db.CouncilDatabase
import com.dialectical.council.data.local.parser.DocumentParser
import com.dialectical.council.data.local.prefs.SecureSettingsStore
import com.dialectical.council.data.remote.OpenRouterSseClient
import com.dialectical.council.data.remote.WebKnowledgeScraper
import com.dialectical.council.data.repository.KnowledgeRepository
import com.dialectical.council.domain.orchestrator.CouncilOrchestrator
import com.dialectical.council.domain.orchestrator.SessionMarkdownExporter
import com.dialectical.council.domain.rag.LocalContextRetriever

/**
 * حاوية الحقن اليدوي الخفيفة للتطبيق (AppContainer).
 * تربط طبقة البيانات (Room FTS4 + PDFBox + Jsoup + Keystore) بطبقة المحركات (RAG + OpenRouter SSE + Orchestrator + Exporter).
 */
class AppContainer(appContext: Context) {

    val database: CouncilDatabase = CouncilDatabase.getInstance(appContext)
    val secureSettingsStore: SecureSettingsStore = SecureSettingsStore(appContext)
    val documentParser: DocumentParser = DocumentParser(appContext)
    val webKnowledgeScraper: WebKnowledgeScraper = WebKnowledgeScraper()
    val openRouterSseClient: OpenRouterSseClient = OpenRouterSseClient()

    val knowledgeRepository: KnowledgeRepository = KnowledgeRepository(
        sessionDao = database.councilSessionDao(),
        bookDao = database.bookDao(),
        webSourceDao = database.webSourceDao(),
        protocolDao = database.protocolDao(),
        quoteDao = database.quoteDao(),
        documentParser = documentParser,
        webScraper = webKnowledgeScraper
    )

    val localContextRetriever: LocalContextRetriever = LocalContextRetriever(
        bookDao = database.bookDao(),
        webSourceDao = database.webSourceDao(),
        protocolDao = database.protocolDao()
    )

    val councilOrchestrator: CouncilOrchestrator = CouncilOrchestrator(
        sessionDao = database.councilSessionDao(),
        contextRetriever = localContextRetriever,
        sseClient = openRouterSseClient,
        settingsStore = secureSettingsStore
    )

    val sessionMarkdownExporter: SessionMarkdownExporter = SessionMarkdownExporter(
        appContext = appContext,
        sessionDao = database.councilSessionDao(),
        bookDao = database.bookDao(),
        webSourceDao = database.webSourceDao(),
        protocolDao = database.protocolDao(),
        quoteDao = database.quoteDao()
    )

    suspend fun warmUp() {
        database.ensureDefaultProtocolsSeeded()
    }
}
