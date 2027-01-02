package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.PdfDocumentEntity
import com.example.data.PdfStorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PdfReaderWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                updateWidgetsSync(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                updateWidgetsSync(context.applicationContext, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            PdfWidgetStateStore.clearWidget(context, id)
            WidgetStyleStore.clearStyle(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action != ACTION_PREV_PAGE && action != ACTION_NEXT_PAGE && action != ACTION_BOOKMARK_PAGE) {
            return
        }
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                val dao = AdatyDatabase.getInstance(appContext).pdfDocumentDao()
                val doc = resolveDocumentForWidget(appContext, appWidgetId) ?: return@launch
                val maxPage = (doc.pageCount - 1).coerceAtLeast(0)
                when (action) {
                    ACTION_PREV_PAGE -> {
                        val nextPage = (doc.currentPage - 1).coerceIn(0, maxPage)
                        dao.updateCurrentPage(doc.id, nextPage)
                    }
                    ACTION_NEXT_PAGE -> {
                        val nextPage = (doc.currentPage + 1).coerceIn(0, maxPage)
                        dao.updateCurrentPage(doc.id, nextPage)
                    }
                    ACTION_BOOKMARK_PAGE -> {
                        dao.updateBookmarkPage(doc.id, doc.currentPage.coerceIn(0, maxPage))
                    }
                }
                val mgr = AppWidgetManager.getInstance(appContext)
                val allIds = mgr.getAppWidgetIds(ComponentName(appContext, PdfReaderWidgetProvider::class.java))
                if (allIds.isNotEmpty()) {
                    updateWidgetsSync(appContext, mgr, allIds)
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Error handling PDF widget action $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "PdfReaderWidgetProvider"
        const val ACTION_PREV_PAGE = "com.example.widget.ACTION_PDF_PREV_PAGE"
        const val ACTION_NEXT_PAGE = "com.example.widget.ACTION_PDF_NEXT_PAGE"
        const val ACTION_BOOKMARK_PAGE = "com.example.widget.ACTION_PDF_BOOKMARK_PAGE"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            val appContext = context.applicationContext
            scope.launch {
                updateWidgetsSync(appContext, appWidgetManager, appWidgetIds)
            }
        }

        private suspend fun resolveDocumentForWidget(
            context: Context,
            appWidgetId: Int
        ): PdfDocumentEntity? {
            val dao = AdatyDatabase.getInstance(context).pdfDocumentDao()
            val desiredId = PdfWidgetStateStore.getPdfIdForWidget(context, appWidgetId)
            if (desiredId > 0L) {
                val found = dao.getById(desiredId)
                if (found != null) return found
            }
            val first = dao.getAll().firstOrNull()
            if (first != null) {
                PdfWidgetStateStore.setDefaultPdfId(context, first.id)
            }
            return first
        }

        suspend fun updateWidgetsSync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            for (widgetId in appWidgetIds) {
                runCatching {
                    val doc = resolveDocumentForWidget(context, widgetId)
                    val style = WidgetStyleStore.getStyle(context, widgetId, WidgetKind.PDF_READER)
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val wDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280).coerceIn(180, 460)
                    val hDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 320).coerceIn(180, 620)

                    val rv = RemoteViews(context.packageName, R.layout.widget_pdf_reader)
                    val bgBmp = WidgetCardRenderer.renderCardBitmap(context, style, wDp, hDp)
                    rv.setImageViewBitmap(R.id.widget_bg_image, bgBmp)

                    val textScale = (style.textScalePercent / 100f).coerceIn(0.8f, 1.25f)
                    rv.setTextColor(R.id.txt_pdf_title, style.textColor)
                    rv.setTextColor(R.id.txt_pdf_page, style.secondaryTextColor)
                    rv.setTextColor(R.id.btn_pdf_prev, style.textColor)
                    rv.setTextColor(R.id.btn_pdf_next, style.textColor)
                    rv.setTextColor(R.id.btn_pdf_open, style.accentColor)
                    rv.setTextViewTextSize(R.id.txt_pdf_title, TypedValue.COMPLEX_UNIT_SP, 12f * textScale)
                    rv.setTextViewTextSize(R.id.txt_pdf_page, TypedValue.COMPLEX_UNIT_SP, 10f * textScale)
                    rv.setViewVisibility(R.id.pdf_header_bar, if (style.showHeader) View.VISIBLE else View.GONE)

                    if (doc == null) {
                        rv.setViewVisibility(R.id.pdf_page_container, View.GONE)
                        rv.setViewVisibility(R.id.pdf_empty_container, View.VISIBLE)
                        rv.setTextViewText(R.id.txt_pdf_title, "مكتبة الـ PDF")
                        rv.setTextViewText(R.id.txt_pdf_page, "لم يتم اختيار ملف")
                        rv.setTextColor(R.id.txt_pdf_empty_title, style.textColor)
                        rv.setTextColor(R.id.txt_pdf_empty_subtitle, style.secondaryTextColor)

                        val openLibPi = PendingIntent.getActivity(
                            context,
                            widgetId * 10 + 1,
                            WidgetDeepLink.buildOpenMainIntent(
                                context = context,
                                target = WidgetDeepLink.TARGET_PDF
                            ),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        rv.setOnClickPendingIntent(R.id.pdf_empty_container, openLibPi)
                        rv.setOnClickPendingIntent(R.id.btn_pdf_open, openLibPi)
                        rv.setOnClickPendingIntent(R.id.pdf_title_area, openLibPi)
                    } else {
                        val safePage = doc.currentPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
                        val isAtBookmark = safePage == doc.bookmarkPage
                        val pageLabel = if (isAtBookmark) {
                            "صفحة ${safePage + 1} / ${doc.pageCount} • علامة"
                        } else {
                            "صفحة ${safePage + 1} / ${doc.pageCount} • ★${doc.bookmarkPage + 1}"
                        }
                        rv.setTextViewText(R.id.txt_pdf_title, doc.title)
                        rv.setTextViewText(R.id.txt_pdf_page, pageLabel)
                        rv.setTextViewText(R.id.btn_pdf_bookmark, if (isAtBookmark) "★" else "☆")
                        rv.setTextColor(
                            R.id.btn_pdf_bookmark,
                            if (isAtBookmark) style.accentColor else style.secondaryTextColor
                        )

                        val bitmap = PdfStorageManager.renderWidgetPageBitmap(
                            localPath = doc.localPath,
                            pageIndex = safePage
                        )
                        if (bitmap != null) {
                            rv.setViewVisibility(R.id.pdf_page_container, View.VISIBLE)
                            rv.setViewVisibility(R.id.pdf_empty_container, View.GONE)
                            rv.setImageViewBitmap(R.id.img_pdf_page, bitmap)
                        } else {
                            rv.setViewVisibility(R.id.pdf_page_container, View.GONE)
                            rv.setViewVisibility(R.id.pdf_empty_container, View.VISIBLE)
                            rv.setTextViewText(R.id.txt_pdf_empty_title, "تعذّر عرض الصفحة")
                            rv.setTextViewText(R.id.txt_pdf_empty_subtitle, "اضغط لفتح مكتبة الـ PDF")
                            rv.setTextColor(R.id.txt_pdf_empty_title, Color.parseColor("#FCA5A5"))
                            rv.setTextColor(R.id.txt_pdf_empty_subtitle, style.secondaryTextColor)
                        }

                        val openReaderPi = PendingIntent.getActivity(
                            context,
                            widgetId * 10 + 1,
                            WidgetDeepLink.buildOpenMainIntent(
                                context = context,
                                target = WidgetDeepLink.TARGET_PDF,
                                pdfId = doc.id
                            ),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val prevPi = PendingIntent.getBroadcast(
                            context,
                            widgetId * 10 + 2,
                            Intent(context, PdfReaderWidgetProvider::class.java).apply {
                                action = ACTION_PREV_PAGE
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val nextPi = PendingIntent.getBroadcast(
                            context,
                            widgetId * 10 + 3,
                            Intent(context, PdfReaderWidgetProvider::class.java).apply {
                                action = ACTION_NEXT_PAGE
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val bookmarkPi = PendingIntent.getBroadcast(
                            context,
                            widgetId * 10 + 4,
                            Intent(context, PdfReaderWidgetProvider::class.java).apply {
                                action = ACTION_BOOKMARK_PAGE
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        rv.setOnClickPendingIntent(R.id.btn_pdf_open, openReaderPi)
                        rv.setOnClickPendingIntent(R.id.pdf_title_area, openReaderPi)
                        rv.setOnClickPendingIntent(R.id.img_pdf_page, openReaderPi)
                        rv.setOnClickPendingIntent(R.id.pdf_empty_container, openReaderPi)
                        rv.setOnClickPendingIntent(R.id.btn_pdf_prev, prevPi)
                        rv.setOnClickPendingIntent(R.id.btn_pdf_next, nextPi)
                        rv.setOnClickPendingIntent(R.id.btn_pdf_bookmark, bookmarkPi)
                    }

                    appWidgetManager.updateAppWidget(widgetId, rv)
                }.onFailure { err ->
                    Log.e(TAG, "Failed updating PDF widget $widgetId", err)
                }
            }
        }
    }
}
