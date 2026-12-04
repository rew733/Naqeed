package com.dialectical.council

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

/**
 * نقطة تهيئة التطبيق على مستوى النظام.
 * تُهيّئ موارد PDFBox-Android مبكراً لضمان استخراج النصوص من ملفات PDF بكفاءة ودون تأخير.
 */
class CouncilApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
