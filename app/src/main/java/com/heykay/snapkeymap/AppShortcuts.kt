package com.heykay.snapkeymap

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.heykay.snapkeymap.ui.ShortcutActivity

/**
 * What the launcher offers when the app's icon is long-pressed. The labels don't name a state: Android can refuse
 * an update from the background, so a label such as "Turn off" could be wrong after the tile changed the state.
 * An [id] is kept in icons that users dragged to their home screen, so it must not change.
 */
internal enum class AppShortcut(
    val id: String,
    @param:StringRes val shortLabel: Int,
    @param:StringRes val longLabel: Int,
    @param:DrawableRes val icon: Int,
) {
    ON_OFF("on_off", R.string.shortcut_on_off, R.string.shortcut_on_off_long, R.drawable.ic_shortcut_on_off),
    TEACH("teach", R.string.shortcut_teach, R.string.teach_again, R.drawable.ic_shortcut_teach),
}

/** Dynamic, because shortcuts in XML would need the application ID of each build variant written out. */
internal fun publishAppShortcuts(context: Context) {
    // The launcher's menu is an extra, so a phone where this fails still gets the rest of the app.
    runCatching {
        context.getSystemService(ShortcutManager::class.java).dynamicShortcuts = AppShortcut.entries.map {
            ShortcutInfo.Builder(context, it.id)
                .setShortLabel(context.getString(it.shortLabel))
                .setLongLabel(context.getString(it.longLabel))
                .setIcon(Icon.createWithResource(context, it.icon))
                .setIntent(Intent(context, ShortcutActivity::class.java).setAction(it.id))
                .setRank(it.ordinal)
                .build()
        }
    }
}

/** What the on / off shortcut says, given the state it left. */
@StringRes
internal fun shortcutMessage(state: TileState): Int = when (state) {
    TileState.ON -> R.string.shortcut_turned_on
    TileState.ON_SERVICE_OFF -> R.string.shortcut_turned_on_service_off
    TileState.OFF -> R.string.shortcut_turned_off
    TileState.SET_UP -> R.string.shortcut_set_up
    TileState.WAITING_FOR_SHIZUKU -> R.string.shortcut_waiting_for_shizuku
    TileState.SERVICE_OFF -> R.string.service_needed
}
