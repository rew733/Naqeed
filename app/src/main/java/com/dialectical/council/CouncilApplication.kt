package com.dialectical.council

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * نقطة تهيئة التطبيق على مستوى النظام.
 * تُهيّئ PDFBox-Android وحاوية البيانات وتزرع البروتوكولات الشعرية التأسيسية الـ 15 تلقائياً.
 */
class CouncilApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        container = AppContainer(applicationContext)
        appScope.launch {
            container.warmUp()
        }
    }
}
