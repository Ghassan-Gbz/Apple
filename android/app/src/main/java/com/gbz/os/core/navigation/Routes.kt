package com.gbz.os.core.navigation

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val DRAWER = "drawer"
    const val SEARCH = "search"
    const val ASSISTANT = "assistant"
    const val CONTROL = "control"
    const val DASHBOARD = "dashboard"
    const val NOTES = "notes"
    const val REMINDERS = "reminders"
    const val FOCUS = "focus"
    const val PRIVACY = "privacy"
    const val BACKUP = "backup"
    const val STUDIO_PATTERN = "studio?section={section}"
    const val ABOUT = "about"
    const val DIAGNOSTICS = "diagnostics"

    fun studio(section: String = ""): String = "studio?section=$section"
}
