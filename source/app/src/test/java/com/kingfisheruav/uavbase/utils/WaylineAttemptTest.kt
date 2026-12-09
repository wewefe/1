package com.kingfisheruav.uavbase.utils

import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WaylineAttemptTest {
    @get:Rule val folder = TemporaryFolder()
    private val events = mutableListOf<String>()
    private fun begin() = WaylineAttempt.begin("same-mission") { events.add(it) }

    @After fun clear() { WaylineAttempt.active?.finished("test_end") }

    @Test fun lateFailureCannotEndNewUploadOfSameFile() {
        val first = begin()
        val retry = begin()
        first.record("startMission failure", "errorCode=WAYLINE_INFO_ERROR innerCode=2")
        first.finished("start_failure")
        assertNotEquals(first.id, retry.id)
        assertSame(retry, WaylineAttempt.active)
        assertTrue(events.last().contains("startMission failure attemptId=${first.id}"))
    }

    @Test fun groundPreviewPreservesMultipleIdsAndDistinguishesMissingResults() {
        val attempt = begin()
        assertTrue(attempt.preview(listOf(0, 3)).contains("A_ids=not_sent B=nameAndIds B_ids=[0, 3] B_available=true"))
        assertTrue(attempt.preview(null).contains("B_ids=null B_available=false"))
        assertTrue(attempt.preview(emptyList()).contains("B_ids=[] B_available=false"))
        assertFalse(attempt.startRequested)
        assertTrue(events.none { it.startsWith("wayline_start_request") })
    }

    @Test fun rawAndRegeneratedUploadsRetainBothFingerprints() {
        fun kmz(name: String, wpml: String): File = folder.newFile(name).also { file ->
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("wpmz/waylines.wpml"))
                zip.write(wpml.toByteArray())
                zip.closeEntry()
            }
        }
        val src = kmz("source.kmz", "abc")
        val regenerated = kmz("upload.kmz", "changed")
        val attempt = begin()
        attempt.recordFiles(src, src)
        val original = events.first().substringAfter("file=")
        assertEquals(original, events.last().substringAfter("file="))
        assertTrue(original.endsWith("wpmlSha256=ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"))
        attempt.recordFiles(src, regenerated)
        assertEquals(original, events[2].substringAfter("file="))
        assertNotEquals(original.substringAfter(" sha256="), events.last().substringAfter(" sha256="))
        assertNotEquals(original.substringAfter("wpmlSha256="), events.last().substringAfter("wpmlSha256="))
    }

    @Test fun unavailableSdkDiagnosticDoesNotInterruptTheRemainingEvidence() {
        val attempt = begin()
        assertNull(attempt.readDiagnostic("lookup") { throw NoSuchMethodError("getWaylineIds") })
        assertTrue(events.single().contains("field=lookup error=java.lang.NoSuchMethodError"))
        assertEquals(listOf(0), attempt.readDiagnostic("next") { listOf(0) })
    }
}
