package com.pubg.imobile.data

/**
 * The game's identifier and nothing else. Our own identity is com.arin.bgmicompanion and is
 * never stored here, so the installed-check and the Open button can never point at ourselves.
 */
object AppPackages {
    const val BGMI_PACKAGE = "com.pubg.imobile"
    const val BGMI_LABEL = "BGMI"

    fun isGame(packageName: String?): Boolean = packageName == BGMI_PACKAGE
}
