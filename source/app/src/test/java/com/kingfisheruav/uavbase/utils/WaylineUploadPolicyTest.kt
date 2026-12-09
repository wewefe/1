package com.kingfisheruav.uavbase.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import com.kingfisheruav.uavbase.R
import org.junit.Assert.assertTrue
import org.junit.Test

class WaylineUploadPolicyTest {
    @Test
    fun `file review never grants flight capability`() {
        val planned = "EA230"
        assertEquals(R.string.waylineErrNoUav, nativeWaylineBlockReason(false, "DJI_MATRICE_4D_SERIES", planned))
        assertEquals(R.string.wpAircraftUnknown, nativeWaylineBlockReason(true, "UNKNOWN", planned))
        assertEquals(R.string.wpMiniPreviewOnly, nativeWaylineBlockReason(true, "DJI_MINI_3_PRO", planned))
        assertEquals(R.string.wpM4dMismatch, nativeWaylineBlockReason(true, "M350_RTK", planned))
        assertNull(nativeWaylineBlockReason(true, "DJI_MATRICE_4D_SERIES", planned))
        assertEquals(R.string.wpM4dVariantMismatch, nativeWaylineBlockReason(true, "DJI_MATRICE_4D_SERIES", planned, 0, "M4TD"))
        assertNull(nativeWaylineBlockReason(true, "DJI_MATRICE_4D_SERIES", planned, 0, "M4D"))
        assertNull(nativeWaylineBlockReason(true, "M350_RTK", "PM431"))
    }
    @Test
    fun `多区域航线应直接上传原始文件`() {
        assertTrue(shouldUploadOriginalWayline("waypoint", 2))
    }

    @Test
    fun `带状航线应直接上传原始文件`() {
        assertTrue(shouldUploadOriginalWayline("mappingStrip", 1))
    }

    @Test
    fun `single Pilot patrol keeps its original KMZ`() {
        assertTrue(shouldUploadOriginalWayline("targetdetection", 1))
    }

    @Test
    fun `单区域航点航线保持原有重生成流程`() {
        assertFalse(shouldUploadOriginalWayline("waypoint", 1))
        assertFalse(shouldUploadOriginalWayline("point", 1))
    }
}
