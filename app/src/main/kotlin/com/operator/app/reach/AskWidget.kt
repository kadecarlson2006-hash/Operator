package com.operator.app.reach

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.operator.app.R

/** One button on the home screen: ask. */
class AskWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_ask)
        views.setOnClickPendingIntent(R.id.ask, Ask.pending(context))
        manager.updateAppWidget(ids, views)
    }
}
