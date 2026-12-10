package com.kingfisheruav.uavbase.repository

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import com.kingfisheruav.uavbase.services.PhotoReceiptStore
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class PhotoRollbackRoundTripTest {
    @Test fun preserveV30AcrossPackageReplacement() = runBlocking {
        val phase = InstrumentationRegistry.getArguments().getString("photoPhase")
        assumeTrue(phase in listOf("seed", "rollback", "restored"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "photo-test-rollback.db"
        if (phase == "seed") context.deleteDatabase(name)
        val db = Room.databaseBuilder(context, UavDatabase::class.java, name).build()
        try {
            val store = PhotoReceiptStore(db)
            if (phase == "seed") {
                db.messageRetryDao().saveData(MessageRetryDO(
                    dataId = "test", messageType = "photo", fileNameList = "roundtrip.jpg", handleState = 0
                ))
                val receipt = PhotoGenerationReceipt("test-file", "test", "PORT_1", "local.jpg", "16", "3094",
                    "test", "wire", "source", null, 1, 3001, false)
                store.register(receipt, "test")
                store.receipts.finishLocal(receipt.key)
            }
            assertEquals(31, db.openHelper.readableDatabase.version)
            assertEquals("roundtrip.jpg", db.messageRetryDao().waitHandleMediaData(listOf(0, 2)).single().fileNameList)
            assertEquals(if (phase == "rollback") 0 else 1, store.rangeOverview(0).second.generated)
            assertEquals("local_only", store.receipts.get("test-file")?.status)
        } finally {
            db.close()
            if (phase == "restored") context.deleteDatabase(name)
        }
    }
}
