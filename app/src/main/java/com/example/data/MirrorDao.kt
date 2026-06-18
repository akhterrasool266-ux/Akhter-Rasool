package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MirrorDao {

    // --- Wardrobe Items ---
    @Query("SELECT * FROM wardrobe_items ORDER BY timestamp DESC")
    fun getAllWardrobeItems(): Flow<List<WardrobeItem>>

    @Query("SELECT * FROM wardrobe_items WHERE id = :id LIMIT 1")
    suspend fun getWardrobeItemById(id: Int): WardrobeItem?

    @Query("SELECT * FROM wardrobe_items WHERE category = :category ORDER BY timestamp DESC")
    fun getWardrobeItemsByCategory(category: String): Flow<List<WardrobeItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWardrobeItem(item: WardrobeItem): Long

    @Delete
    suspend fun deleteWardrobeItem(item: WardrobeItem)

    // --- User Models (postures/portraits) ---
    @Query("SELECT * FROM user_models ORDER BY timestamp DESC")
    fun getAllUserModels(): Flow<List<UserModel>>

    @Query("SELECT * FROM user_models WHERE id = :id LIMIT 1")
    suspend fun getUserModelById(id: Int): UserModel?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserModel(model: UserModel): Long

    @Delete
    suspend fun deleteUserModel(model: UserModel)

    // --- Try-on Sessions ---
    @Query("SELECT * FROM try_on_records ORDER BY timestamp DESC")
    fun getAllTryOnRecords(): Flow<List<TryOnRecord>>

    @Query("SELECT * FROM try_on_records WHERE id = :id LIMIT 1")
    suspend fun getTryOnRecordById(id: Int): TryOnRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTryOnRecord(record: TryOnRecord): Long

    @Update
    suspend fun updateTryOnRecord(record: TryOnRecord)

    @Delete
    suspend fun deleteTryOnRecord(record: TryOnRecord)
}
