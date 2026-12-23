package com.heykay.snapkeymap

import android.content.Context
import androidx.annotation.StringRes

/** Looks up string resources. Unit tests have no Context, so they read strings.xml instead. */
fun interface Texts {
    fun get(@StringRes id: Int, vararg args: Any): String
}

val Context.texts: Texts
    get() = Texts { id, args -> if (args.isEmpty()) getString(id) else getString(id, *args) }
