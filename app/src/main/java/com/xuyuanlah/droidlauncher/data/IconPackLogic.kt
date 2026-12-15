package com.xuyuanlah.droidlauncher.data

/** Pure helpers for ADW/Nova style icon packs, kept free of Android types for JVM tests. */
object IconPackLogic {

    /** Intents that icon packs declare so launchers can find them. */
    val PACK_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")

    /**
     * "ComponentInfo{com.app/com.app.Main}" from appfilter.xml to "com.app/com.app.Main".
     * A class written relative to the package (".Main") is expanded. Null when it is not a component.
     */
    fun component(raw: String): String? {
        val inner = raw.trim().removePrefix("ComponentInfo{").removeSuffix("}").trim()
        val slash = inner.indexOf('/')
        if (slash <= 0 || slash == inner.lastIndex) return null
        val pkg = inner.substring(0, slash)
        val cls = inner.substring(slash + 1)
        return "$pkg/${if (cls.startsWith(".")) pkg + cls else cls}"
    }

    /** Full "package/class" form of a component from its package and class names. */
    fun key(packageName: String, className: String): String = "$packageName/$className"
}
