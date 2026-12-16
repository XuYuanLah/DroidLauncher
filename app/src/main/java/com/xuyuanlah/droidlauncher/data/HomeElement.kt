package com.xuyuanlah.droidlauncher.data

/** Every part of the home screen can be switched off; this is the list of them, in default order. */
enum class HomeElement(val label: String, val onByDefault: Boolean = true) {
    Clock("Clock"),
    Date("Date"),
    Weather("Weather"),
    NextEvent("Next event"),
    Notification("Notification preview"),
    Music("Music controls", onByDefault = false),
    /** The widgets designed in Settings > Custom widgets; draws nothing until there are some. */
    Widgets("Custom widgets"),
    Favorites("Favorite apps"),
}
