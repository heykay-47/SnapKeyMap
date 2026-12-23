package com.heykay.snapkeymap

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/** Looks up string resources. Unit tests have no Context, so they read strings.xml instead. */
interface Texts {
    fun get(@StringRes id: Int, vararg args: Any): String

    /** The plural form for [count], with [count] filled in. */
    fun count(@PluralsRes id: Int, count: Int): String
}

val Context.texts: Texts
    get() = object : Texts {
        override fun get(id: Int, vararg args: Any): String = if (args.isEmpty()) getString(id) else getString(id, *args)
        override fun count(id: Int, count: Int): String = resources.getQuantityString(id, count, count)
    }
