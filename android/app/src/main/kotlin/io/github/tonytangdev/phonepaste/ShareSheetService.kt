package io.github.tonytangdev.phonepaste

import android.content.Context
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon

/** Matches the share target in `res/xml/shortcuts.xml`. */
private const val COMPUTER = "io.github.tonytangdev.phonepaste.category.COMPUTER"

/**
 * Puts each computer in the share sheet by its name, so that sending to it takes
 * one tap there. With a single one, the app's own place in the sheet does that.
 */
fun offerInShareSheet(context: Context, computers: PairedComputers) {
    val shortcuts = context.getSystemService(ShortcutManager::class.java)
    val shown = computers.toPickFrom.filter { it.name.isNotEmpty() }
        .takeIf { it.size > 1 }.orEmpty()
        .take(shortcuts.maxShortcutCountPerActivity)
        .mapIndexed { rank, computer -> shortcutTo(context, computer, rank) }
    // Android may refuse when asked too often; the app itself still asks which computer.
    shortcuts.dynamicShortcuts = shown
}

private fun shortcutTo(context: Context, computer: PairedComputer, rank: Int): ShortcutInfo =
    ShortcutInfo.Builder(context, computer.fingerprint.hex)
        .setShortLabel(computer.name)
        .setIcon(Icon.createWithResource(context, R.mipmap.ic_computer))
        .setCategories(setOf(COMPUTER))
        .setRank(rank)
        // For a long press on the app's icon. Android leaves out of the share sheet what is hidden there.
        .setIntent(SettingsActivity.chooseIntent(context, computer))
        .build()
