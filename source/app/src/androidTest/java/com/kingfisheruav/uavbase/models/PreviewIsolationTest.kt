package com.kingfisheruav.uavbase.models

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.BuildConfig
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.product.ProductType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class PreviewIsolationTest {
    @Test fun rolloutAndRollbackOnlyManageTheTwoSupportedCameraPositions() {
        val policy = PreviewPolicy(enhanced = true, automatic = true, pilotReplay = true)
        val supportedSdk = BuildConfig.PREVIEW_SDK_ARTIFACT == "com.dji:dji-sdk-v5-aircraft:5.21.0"
        val product = ProductType.DJI_MATRICE_400
        for (camera in ComponentIndexType.values()) {
            val supportedCamera = camera == ComponentIndexType.PORT_1 || camera == ComponentIndexType.FPV
            assertEquals(supportedSdk && supportedCamera, policy.manages(product, camera))
            assertFalse(policy.copy(enhanced = false).manages(product, camera))
            assertFalse(policy.manages(ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES, camera))
            assertFalse(policy.manages(ProductType.UNKNOWN, camera))
        }
    }

    @Test fun exportIncludesPendingAndPersistedPreviewEventsAndFiltersBusinessLogs() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val diagnostics = PreviewIncidentLog(context)
        val key = UUID.randomUUID().toString()
        val directory = File(context.getExternalFilesDir(null) ?: context.filesDir, ConstantUtil.DEVICE_LOG_DIR)
        directory.mkdirs()
        val sample = File.createTempFile("preview-test-", ".log", directory)
        val report = File.createTempFile("preview-report-", ".txt", context.cacheDir)
        try {
            sample.writeText("test elapsed_ms=1 video_preview run=test persisted=$key\n" +
                "test elapsed_ms=2 methane_sample=$key\n")
            diagnostics.record("pending=$key")
            diagnostics.export(Uri.fromFile(report))
            val lines = report.readLines()
            assertTrue(lines.first().contains(BuildConfig.PREVIEW_SDK_ARTIFACT))
            assertEquals(1, lines.count { "persisted=$key" in it })
            assertEquals(1, lines.count { "pending=$key" in it })
            assertFalse(lines.any { "methane_sample=$key" in it })
        } finally {
            sample.delete()
            report.delete()
        }
    }
}
