package app.olauncher.helper

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import app.olauncher.data.Constants

class LauncherAppWidgetHost(context: Context) : AppWidgetHost(context.applicationContext, Constants.APPWIDGET_HOST_ID) {

    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?,
    ): AppWidgetHostView {
        return super.onCreateView(context, appWidgetId, appWidget)
    }

    companion object {
        @Volatile
        private var instance: LauncherAppWidgetHost? = null

        fun getInstance(context: Context): LauncherAppWidgetHost {
            return instance ?: synchronized(this) {
                instance ?: LauncherAppWidgetHost(context).also { instance = it }
            }
        }
    }
}
