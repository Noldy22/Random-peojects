package com.nolx.launcher.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** Reads standard (ADW / Nova style) icon packs installed from the Play Store. */
class IconPackManager(private val context: Context) {
    data class Pack(val packageName: String, val label: String)

    private var loadedPkg: String? = null
    private var res: Resources? = null
    private var map: Map<String, String> = emptyMap()
    private var byPackage: Map<String, String> = emptyMap()

    fun installedPacks(): List<Pack> {
        val pm = context.packageManager
        val actions = listOf(
            "org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme",
            "com.teslacoilsw.launcher.THEME", "com.anddoes.launcher.THEME", "app.lawnchair.icons.THEMED_ICON",
        )
        val found = LinkedHashMap<String, Pack>()
        for (a in actions) {
            try {
                for (ri in pm.queryIntentActivities(Intent(a), PackageManager.GET_META_DATA)) {
                    val pkg = ri.activityInfo.packageName
                    if (pkg !in found) found[pkg] = Pack(pkg, ri.loadLabel(pm).toString())
                }
            } catch (_: Exception) {
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    @Synchronized
    private fun ensureLoaded(pkg: String): Boolean {
        if (loadedPkg == pkg) return res != null
        loadedPkg = pkg
        res = null
        map = emptyMap()
        byPackage = emptyMap()
        return try {
            val r = context.packageManager.getResourcesForApplication(pkg)
            val parser = openAppFilter(r, pkg) ?: return false
            val m = HashMap<String, String>()
            val bp = HashMap<String, String>()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (comp != null && drawable != null && comp.startsWith("ComponentInfo{") && comp.endsWith("}")) {
                        val inner = comp.substring(14, comp.length - 1)
                        val slash = inner.indexOf('/')
                        if (slash > 0) {
                            val p = inner.substring(0, slash)
                            var c = inner.substring(slash + 1)
                            if (c.startsWith(".")) c = p + c
                            m["$p/$c"] = drawable
                            if (p !in bp) bp[p] = drawable
                        }
                    }
                }
                event = parser.next()
            }
            map = m
            byPackage = bp
            res = r
            true
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun openAppFilter(r: Resources, pkg: String): XmlPullParser? {
        try {
            val id = r.getIdentifier("appfilter", "xml", pkg)
            if (id != 0) return r.getXml(id)
        } catch (_: Exception) {
        }
        return try {
            val stream = r.assets.open("appfilter.xml")
            XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream, "UTF-8") }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("DiscouragedApi")
    fun iconFor(pack: String, packageName: String, className: String): Drawable? {
        if (!ensureLoaded(pack)) return null
        val r = res ?: return null
        val name = map["$packageName/$className"] ?: byPackage[packageName] ?: return null
        return try {
            val id = r.getIdentifier(name, "drawable", pack)
            if (id == 0) null else r.getDrawable(id, null)
        } catch (_: Exception) {
            null
        }
    }
}
