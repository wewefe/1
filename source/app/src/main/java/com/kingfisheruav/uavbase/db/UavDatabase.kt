package com.kingfisheruav.uavbase.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kingfisheruav.uavbase.db.dao.LiveConfigDao
import com.kingfisheruav.uavbase.db.dao.MessageRetryDao
import com.kingfisheruav.uavbase.db.dao.MethaneHistoryAttitudeDao
import com.kingfisheruav.uavbase.db.dao.PayloadDao
import com.kingfisheruav.uavbase.db.dao.PhotoGenerationDao
import com.kingfisheruav.uavbase.db.dao.ProjectUpdateDao
import com.kingfisheruav.uavbase.db.dao.UserLoginDao
import com.kingfisheruav.uavbase.db.dao.WaylineDao
import com.kingfisheruav.uavbase.db.dao.WaypointRecordDao
import com.kingfisheruav.uavbase.db.entity.LiveConfigDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.MethaneHistoryAttitudeDO
import com.kingfisheruav.uavbase.db.entity.ProjectUpdateDO
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import com.kingfisheruav.uavbase.db.entity.UserLoginDO
import com.kingfisheruav.uavbase.db.entity.WaylineDO
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO


val MIGRATION_14_16 = object : Migration(14, 16) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 添加新的列 age 到 User 表，默认值为 0
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN source_version TEXT")
        database.execSQL("ALTER TABLE methare_history ADD COLUMN source_version TEXT")
        database.execSQL("ALTER TABLE message_retry ADD COLUMN mqtt_topic TEXT")
    }
}
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 添加新的列 age 到 User 表，默认值为 0
        database.execSQL("ALTER TABLE message_retry ADD COLUMN payloadIndex TEXT")
    }
}
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 添加新的列 age 到 User 表，默认值为 0
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN payload_index TEXT")
    }
}
val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 添加新的列 age 到 User 表，默认值为 0
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN wind_speed REAL")
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN wind_direction INTEGER")
    }
}

val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 添加新的列 age 到 User 表，默认值为 0
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN swing INTEGER")
    }
}

val MIGRATION_21_20 = object : Migration(21, 20) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 降级不做任何操作
    }
}

val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 新增加航线-记录关联关系表
        database.execSQL("""CREATE TABLE IF NOT EXISTS `waypoint_record` (
            `waypointRecordId` INTEGER PRIMARY KEY AUTOINCREMENT,
            `historyId` INTEGER,
            `versionKey` TEXT NOT NULL,
            `waypointId` INTEGER,
            `waypointKey` TEXT NOT NULL,
            `waypointName` TEXT,
            `waypointStatus` INTEGER NOT NULL,
            `startOrderId` INTEGER,
            `endOrderId` INTEGER,
            `createAt` INTEGER,
            `updateAt` INTEGER
        )""")
    }
}

val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 新增加航线-记录关联关系表
        database.execSQL("ALTER TABLE methare_history ADD COLUMN sensitivity_level INTEGER")
        database.execSQL("ALTER TABLE methare_history ADD COLUMN sensitivity_detail TEXT")
    }
}

val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 新增加航线-记录关联关系表
        database.execSQL("ALTER TABLE user_logins ADD COLUMN live_addr_enc TEXT")
    }
}

val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 新增灵敏度 灵敏度详情字段
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN sensitivity_level INTEGER")
    }
}
// 增加创建时间
val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 新增灵敏度 灵敏度详情字段
        database.execSQL("ALTER TABLE message_retry ADD COLUMN createTime INTEGER")
    }
}

val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 新增灵敏度 灵敏度详情字段
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS methane_history_attitude (
                history_attitude_id INTEGER PRIMARY KEY AUTOINCREMENT,
                data_id TEXT NOT NULL,
                version_key TEXT NOT NULL,
                order_id INTEGER NOT NULL,
                create_time INTEGER NOT NULL,
                record_time INTEGER NOT NULL,
                attitudes TEXT,
                source_version TEXT
            )
        """.trimIndent())

        // 2. 创建联合唯一索引
        database.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_methane_history_attitude_version_key_order_id
            ON methane_history_attitude(version_key, order_id)
        """.trimIndent())
    }
}

val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // 新增灵敏度 灵敏度详情字段
        // 新增灵敏度 灵敏度详情字段
        database.execSQL("ALTER TABLE waylines ADD COLUMN wayline_source INTEGER")
    }
}

val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE message_retry ADD COLUMN media_pull_state TEXT")
        database.execSQL("ALTER TABLE message_retry ADD COLUMN media_upload_state TEXT")
        database.execSQL("ALTER TABLE message_retry ADD COLUMN local_file_path TEXT")
        database.execSQL("ALTER TABLE message_retry ADD COLUMN cloud_object_key TEXT")
    }
}

val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE methare_history ADD COLUMN capture_mode TEXT")
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN packet_version_key TEXT")
        database.execSQL("CREATE INDEX index_methare_history_info_data_id_order_id ON methare_history_info(data_id, order_id)")
        // Older schemas have no flight-state field. Only classify a fully documented flight interval.
        database.execSQL("""
            UPDATE methare_history SET capture_mode = 'FLIGHT'
            WHERE EXISTS (
                SELECT 1 FROM waypoint_record w
                WHERE w.versionKey = methare_history.version_key AND w.waypointStatus IN (1, 2)
                  AND w.createAt <= methare_history.create_time AND w.updateAt >= methare_history.update_time
            )
        """.trimIndent())
    }
}

val MIGRATION_29_30 = object : Migration(29, 30) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("""CREATE TABLE photo_generation_receipt (
            receipt_key TEXT NOT NULL PRIMARY KEY, origin_key TEXT NOT NULL,
            payload_index TEXT NOT NULL, file_name TEXT NOT NULL, file_index TEXT,
            original_order TEXT NOT NULL, gateway_at_receipt TEXT, packet_version TEXT,
            source_version TEXT, static_history_version TEXT, first_seen_ms INTEGER NOT NULL,
            deadline_ms INTEGER NOT NULL, flying_at_receipt INTEGER NOT NULL,
            retry_count INTEGER NOT NULL, status TEXT NOT NULL, retry_id INTEGER)""")
        database.execSQL("CREATE INDEX idx_photo_receipt_time ON photo_generation_receipt(first_seen_ms)")
        database.execSQL("CREATE INDEX idx_photo_receipt_task ON photo_generation_receipt(retry_id)")
        database.execSQL("CREATE INDEX idx_photo_receipt_source ON photo_generation_receipt(origin_key, file_name)")
    }
}

val MIGRATION_30_31 = object : Migration(30, 31) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN alarm_sample_index INTEGER")
        database.execSQL("ALTER TABLE methare_history_info ADD COLUMN alarm_position_source TEXT")
    }
}

@Database(entities = [
    UserLoginDO::class,
    LiveConfigDO::class,
    WaylineDO::class, MessageRetryDO::class,ProjectUpdateDO::class,
    LocalMetharenDO::class,LocalMetharenHistoryDO::class, WaypointRecordDO::class,
    MethaneHistoryAttitudeDO::class, PhotoGenerationReceipt::class], version = 31, exportSchema = false)
@TypeConverters(DateConverter::class)
abstract class UavDatabase: RoomDatabase() {

    abstract fun userLoginDao(): UserLoginDao

    abstract fun liveConfigDao() : LiveConfigDao

    abstract fun waylineDao() : WaylineDao

    abstract fun messageRetryDao(): MessageRetryDao

    abstract fun photoGenerationDao(): PhotoGenerationDao

    abstract fun projectUpdateDao(): ProjectUpdateDao

    abstract fun payloadDao(): PayloadDao

    abstract fun waypointRecordDao(): WaypointRecordDao

    abstract fun methaneHistoryAttitudeDao(): MethaneHistoryAttitudeDao



    companion object {
        @Volatile
        private var INSTANCE: UavDatabase? = null
        fun getDatabase(context: Context): UavDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    UavDatabase::class.java,
                    "item_database"
                ).addMigrations(MIGRATION_14_16).addMigrations(MIGRATION_16_17)
                    .addMigrations(MIGRATION_17_18)
                    .addMigrations(MIGRATION_18_19)
                    .addMigrations(MIGRATION_19_20)
                    .addMigrations(MIGRATION_21_20)
                    .addMigrations(MIGRATION_20_21)
                    .addMigrations(MIGRATION_21_22)
                    .addMigrations(MIGRATION_22_23)
                    .addMigrations(MIGRATION_23_24)
                    .addMigrations(MIGRATION_24_25)
                    .addMigrations(MIGRATION_25_26)
                    .addMigrations(MIGRATION_26_27)
                    .addMigrations(MIGRATION_27_28)
                    .addMigrations(MIGRATION_28_29)
                    .addMigrations(MIGRATION_29_30)
                    .addMigrations(MIGRATION_30_31)
//                    .fallbackToDestructiveMigration()  // 移除此配置：否则版本号不匹配会直接删除数据库
                    .build()
                INSTANCE = instance
                return instance
            }
        }
    }
}
