package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SketchDao {
    @Query("SELECT * FROM sketches ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SketchEntity>>

    @Query("SELECT * FROM sketches WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SketchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SketchEntity)

    @Query("DELETE FROM sketches WHERE id = :id")
    suspend fun deleteById(id: String)
}
