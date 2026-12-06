package com.nolx.launcher.system

import android.app.ActivityOptions
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.nolx

object AppLauncher {
    fun launch(context: Context, app: AppEntry, bounds: Rect? = null) {
        val la = context.getSystemService(LauncherApps::class.java)
        val opts: Bundle? = try {
            bounds?.let {
                ActivityOptions.makeClipRevealAnimation(null, it.left, it.top, it.width(), it.height()).toBundle()
            }
        } catch (_: Exception) {
            null
        }
        try {
            la.startMainActivity(app.component, app.user, bounds, opts)
            context.nolx.settings.recordLaunch(app.key)
        } catch (_: Exception) {
            try {
                val i = context.packageManager.getLaunchIntentForPackage(app.packageName)
                if (i != null) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(i)
                    context.nolx.settings.recordLaunch(app.key)
                } else {
                    Toast.makeText(context, "Can't open ${app.label}", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Can't open ${app.label}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun appInfo(context: Context, app: AppEntry) {
        try {
            context.getSystemService(LauncherApps::class.java).startAppDetailsActivity(app.component, app.user, null, null)
        } catch (_: Exception) {
            Actions.start(context, Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.packageName)))
        }
    }

    fun uninstall(context: Context, app: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName))
            .putExtra(Intent.EXTRA_USER, app.user)
        if (!Actions.start(context, intent)) {
            Toast.makeText(context, "This app can't be uninstalled", Toast.LENGTH_SHORT).show()
        }
    }

    fun shortcuts(context: Context, app: AppEntry): List<ShortcutInfo> {
        val la = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
        return try {
            if (!la.hasShortcutHostPermission()) return emptyList()
            val q = LauncherApps.ShortcutQuery()
                .setPackage(app.packageName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            (la.getShortcuts(q, app.user) ?: emptyList())
                .filter { it.isEnabled && (it.activity == null || it.activity?.className == app.className || it.activity?.packageName == app.packageName) }
                .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
                .distinctBy { it.id }
                .take(5)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun shortcutIcon(context: Context, s: ShortcutInfo): Drawable? = try {
        context.getSystemService(LauncherApps::class.java).getShortcutIconDrawable(s, context.resources.displayMetrics.densityDpi)
    } catch (_: Exception) {
        null
    }

    fun startShortcut(context: Context, s: ShortcutInfo) {
        try {
            context.getSystemService(LauncherApps::class.java).startShortcut(s, null, null)
        } catch (_: Exception) {
            Toast.makeText(context, "Shortcut unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    fun isDefaultLauncher(context: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
        } else {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            context.packageManager.resolveActivity(i, 0)?.activityInfo?.packageName == context.packageName
        }
    } catch (_: Exception) {
        false
    }

    fun defaultLauncherIntent(context: Context): Intent = try {
        context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)
    } catch (_: Exception) {
        Intent(android.provider.Settings.ACTION_HOME_SETTINGS)
    }
}
