package com.capji.mikroprint.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** كلمة المرور لا تحفظ هنا، بل في PasswordStore المشفر. */
@Entity(tableName = "routers")
data class RouterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val networkName: String,
    val host: String,
    val port: Int,
    val username: String,
    val mode: String,
)

@Dao
interface RouterDao {
    @Query("SELECT * FROM routers ORDER BY id")
    fun observeAll(): Flow<List<RouterEntity>>

    /** يرجع -1 عند التعديل، ورقم الصف عند الإضافة. */
    @Upsert
    suspend fun upsert(router: RouterEntity): Long

    @Delete
    suspend fun delete(router: RouterEntity)
}

@Database(entities = [RouterEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun routerDao(): RouterDao
}
