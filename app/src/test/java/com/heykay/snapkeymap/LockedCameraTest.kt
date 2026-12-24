package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LockedCameraTest {
    private val phone = "com.example.phonecamera"
    private val social = "com.example.social"
    private val other = "com.example.othercamera"
    private val chooser = "android"

    private fun app(secure: String?, normal: String?, apps: List<String> = listOf(social, phone, other)) =
        lockedCameraApp(apps, secure, normal, phone.takeIf { it in apps })

    @Test
    fun usesTheLockScreenDefaultFirst() = assertEquals(social, app(secure = social, normal = other))

    @Test
    fun usesTheNormalDefaultWhenAndroidWouldAsk() = assertEquals(other, app(secure = chooser, normal = other))

    @Test
    fun usesThePhonesCameraWithoutAnyDefault() = assertEquals(phone, app(secure = chooser, normal = chooser))

    @Test
    fun skipsADefaultThatCannotOpenOnTheLockScreen() =
        assertEquals(phone, app(secure = chooser, normal = other, apps = listOf(social, phone)))

    @Test
    fun leavesTheChoiceToAndroidWhenNothingFits() {
        assertNull(app(secure = null, normal = phone, apps = emptyList()))
        assertNull(app(secure = chooser, normal = chooser, apps = listOf(social, other)))
    }
}
