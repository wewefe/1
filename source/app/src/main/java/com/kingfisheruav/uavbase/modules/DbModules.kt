package com.kingfisheruav.uavbase.modules

import android.content.Context
import com.google.gson.Gson
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.repository.DeviceInfoRepository
import com.kingfisheruav.uavbase.services.MqttManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): UavDatabase {
        return UavDatabase.getDatabase(context);
    }

    @Provides
    @Singleton
    fun provideMqttManager(
        @ApplicationContext context: Context,
        deviceInfoRepository: DeviceInfoRepository
    ): MqttManager {
        return MqttManager(context, deviceInfoRepository)
    }

}

object GsonSingleton {
    val gson: Gson by lazy {
        Gson()
    }
}
