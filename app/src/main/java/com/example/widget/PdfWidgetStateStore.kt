package com.example.widget

import android.content.Context

/**
 * Persists which PDF document each PDF Reader home-screen widget displays,
 * plus a default active PDF chosen from the in-app PDF Library.
 */
object PdfWidgetStateStore {
    private const val PREFS_NAME = "adaty_pdf_widget_state"
    private const val KEY_DEFAULT_PDF_ID = "default_pdf_id"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDefaultPdfId(context: Context): Long =
        prefs(context).getLong(KEY_DEFAULT_PDF_ID, 0L)

    fun setDefaultPdfId(context: Context, pdfId: Long) {
        prefs(context).edit().putLong(KEY_DEFAULT_PDF_ID, pdfId).apply()
    }

    fun getPdfIdForWidget(context: Context, appWidgetId: Int): Long {
        val sp = prefs(context)
        val specific = sp.getLong("pdf_id_$appWidgetId", 0L)
        return if (specific > 0L) specific else sp.getLong(KEY_DEFAULT_PDF_ID, 0L)
    }

    fun setPdfIdForWidget(context: Context, appWidgetId: Int, pdfId: Long) {
        prefs(context).edit()
            .putLong("pdf_id_$appWidgetId", pdfId)
            .putLong(KEY_DEFAULT_PDF_ID, pdfId)
            .apply()
    }

    fun clearWidget(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove("pdf_id_$appWidgetId").apply()
    }
}
