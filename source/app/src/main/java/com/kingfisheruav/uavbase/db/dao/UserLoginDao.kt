package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.kingfisheruav.uavbase.db.entity.UserLoginDO

@Dao
interface UserLoginDao {

    @Insert
    suspend fun saveLoginUser(userLogin: UserLoginDO);

    @Query("DELETE FROM user_logins")
    suspend fun cleanLogin();

    @Query("SELECT * FROM user_logins limit 1")
    suspend fun currentLoginUser(): UserLoginDO?;

    @Update
    suspend fun updateLoginUser(userLogin: UserLoginDO);
}