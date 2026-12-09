package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.Config

internal enum class HomeDialog { PLAY_FEE, WHATS_NEW }

internal fun homeDialogs(config: Config, installedVersionCode: Int, hasNotes: Boolean): List<HomeDialog> = buildList {
    if (!config.playFeeAskSeen) add(HomeDialog.PLAY_FEE)
    if (hasNotes && installedVersionCode > config.whatsNewSeenVersionCode) add(HomeDialog.WHATS_NEW)
}
