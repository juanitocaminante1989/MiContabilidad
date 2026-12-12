package com.micontabilidad.assistant.litert

import com.micontabilidad.assistant.model.UnavailableReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopDeviceCapabilitiesTest {

    private val gb = 1_000_000_000L

    @Test
    fun supportedPlatformsWithEnoughMemory() {
        assertNull(DesktopDeviceCapabilities("linux", "amd64", 16 * gb).unsupportedReason())
        assertNull(DesktopDeviceCapabilities("mac os x", "aarch64", 16 * gb).unsupportedReason())
        assertNull(DesktopDeviceCapabilities("windows 11", "amd64", 16 * gb).unsupportedReason())
    }

    @Test
    fun unsupportedPlatformsOrLowMemory() {
        assertEquals(UnavailableReason.UNSUPPORTED_DEVICE, DesktopDeviceCapabilities("mac os x", "x86_64", 16 * gb).unsupportedReason())
        assertEquals(UnavailableReason.UNSUPPORTED_DEVICE, DesktopDeviceCapabilities("windows 11", "aarch64", 16 * gb).unsupportedReason())
        assertEquals(UnavailableReason.UNSUPPORTED_DEVICE, DesktopDeviceCapabilities("linux", "amd64", 4 * gb).unsupportedReason())
    }
}
