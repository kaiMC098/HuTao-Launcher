/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import junit.framework.TestCase.assertEquals
import org.junit.Test

class SystemDiagnosticsHelperTest {

    @Test
    fun formatVendorLabelMapsAllKnownVendors() {
        assertEquals("MediaTek Dimensity", SystemDiagnosticsHelper.formatVendorLabel("media_tek_dimensity"))
        assertEquals("MediaTek Helio", SystemDiagnosticsHelper.formatVendorLabel("media_tek_helio"))
        assertEquals("Qualcomm Snapdragon", SystemDiagnosticsHelper.formatVendorLabel("qualcomm_snapdragon"))
        assertEquals("Samsung Exynos", SystemDiagnosticsHelper.formatVendorLabel("samsung_exynos"))
        assertEquals("Google Tensor", SystemDiagnosticsHelper.formatVendorLabel("google_tensor"))
        assertEquals("UNISOC", SystemDiagnosticsHelper.formatVendorLabel("unisoc"))
        assertEquals("x86 / x86_64", SystemDiagnosticsHelper.formatVendorLabel("x86"))
        assertEquals("ARM Generic", SystemDiagnosticsHelper.formatVendorLabel("generic_arm"))
    }

    @Test
    fun formatGpuLabelMapsAllKnownFamilies() {
        assertEquals("ARM Mali / Immortalis", SystemDiagnosticsHelper.formatGpuLabel("arm_mali_immortalis"))
        assertEquals("Qualcomm Adreno", SystemDiagnosticsHelper.formatGpuLabel("qualcomm_adreno"))
        assertEquals("Samsung Xclipse", SystemDiagnosticsHelper.formatGpuLabel("samsung_xclipse"))
        assertEquals("PowerVR", SystemDiagnosticsHelper.formatGpuLabel("power_vr"))
        assertEquals("OpenGL ES GPU", SystemDiagnosticsHelper.formatGpuLabel("unknown"))
    }
}
