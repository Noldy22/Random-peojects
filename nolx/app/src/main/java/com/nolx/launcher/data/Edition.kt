package com.nolx.launcher.data

import com.nolx.launcher.BuildConfig

/**
 * Which edition this build is. The standard edition has no accessibility service or
 * notification listener, so Google Play Protect lets it install from a downloaded APK.
 * Features that need those services are hidden there.
 */
object Edition {
    val full: Boolean get() = BuildConfig.FULL_EDITION
    val name: String get() = if (full) "Full" else "Standard"
}
