package com.nolx.launcher.system

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.SizeF
import android.view.View
import android.widget.TextView

object Widgets {
    private const val HOST_ID = 7317
    private var host: AppWidgetHost? = null

    fun host(context: Context): AppWidgetHost =
        host ?: AppWidgetHost(context.applicationContext, HOST_ID).also { host = it }

    fun manager(context: Context): AppWidgetManager = AppWidgetManager.getInstance(context.applicationContext)

    fun startListening(context: Context) {
        try { host(context).startListening() } catch (_: Exception) { }
    }

    fun stopListening(context: Context) {
        try { host(context).stopListening() } catch (_: Exception) { }
    }

    data class Provider(val info: AppWidgetProviderInfo, val label: String, val appLabel: String, val user: UserHandle)

    fun providers(context: Context): List<Provider> {
        val um = context.getSystemService(UserManager::class.java)
        val pm = context.packageManager
        val out = ArrayList<Provider>()
        val users = try { um.userProfiles } catch (_: Exception) { listOf(android.os.Process.myUserHandle()) }
        for (u in users) {
            val list = try { manager(context).getInstalledProvidersForProfile(u) } catch (_: Exception) { emptyList() }
            for (p in list) {
                try {
                    val appLabel = try {
                        pm.getApplicationLabel(pm.getApplicationInfo(p.provider.packageName, 0)).toString()
                    } catch (_: Exception) { p.provider.packageName }
                    out += Provider(p, p.loadLabel(pm) ?: appLabel, appLabel, u)
                } catch (_: Exception) {
                }
            }
        }
        return out.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
    }

    fun allocate(context: Context): Int = host(context).allocateAppWidgetId()

    fun delete(context: Context, id: Int) {
        if (id < 0) return
        try { host(context).deleteAppWidgetId(id) } catch (_: Exception) { }
    }

    fun bindIfAllowed(context: Context, id: Int, p: Provider): Boolean = try {
        manager(context).bindAppWidgetIdIfAllowed(id, p.user, p.info.provider, null)
    } catch (_: Exception) {
        false
    }

    fun info(context: Context, id: Int): AppWidgetProviderInfo? = try {
        manager(context).getAppWidgetInfo(id)
    } catch (_: Exception) {
        null
    }

    fun needsConfigure(context: Context, id: Int): Boolean = info(context, id)?.configure != null

    fun startConfigure(activity: Activity, id: Int, requestCode: Int): Boolean = try {
        host(activity).startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, null)
        true
    } catch (_: Exception) {
        false
    }

    fun createView(context: Context, id: Int): View {
        val info = info(context, id)
        return if (info == null) {
            TextView(context).apply { text = "Widget not available. Long-press to remove." ; setTextColor(0xFFAAAAAA.toInt()); setPadding(24, 24, 24, 24) }
        } else try {
            host(context).createView(context.applicationContext, id, info)
        } catch (_: Exception) {
            TextView(context).apply { text = "Widget failed to load"; setTextColor(0xFFAAAAAA.toInt()) }
        }
    }

    fun updateSize(view: View, widthDp: Float, heightDp: Float) {
        val hv = view as? AppWidgetHostView ?: return
        try {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                hv.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
            } else {
                @Suppress("DEPRECATION")
                hv.updateAppWidgetSize(null, widthDp.toInt(), heightDp.toInt(), widthDp.toInt(), heightDp.toInt())
            }
        } catch (_: Exception) {
        }
    }

    fun defaultHeightDp(context: Context, id: Int): Int {
        val info = info(context, id) ?: return 160
        val d = context.resources.displayMetrics.density
        return (info.minHeight / d).toInt().coerceIn(60, 420).let { if (it < 100) it + 40 else it }
    }

    fun providerKey(c: ComponentName) = c.flattenToShortString()
}
