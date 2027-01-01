package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PredictionDao {
    @Query("SELECT * FROM predictions WHERE isDemo = :isDemo ORDER BY createdAtMillis DESC")
    fun observePredictions(isDemo: Boolean): Flow<List<PredictionEntity>>

    @Query("SELECT * FROM predictions WHERE isDemo = :isDemo")
    suspend fun getPredictionsOnce(isDemo: Boolean): List<PredictionEntity>

    @Query("SELECT * FROM predictions WHERE matchId = :matchId AND isDemo = :isDemo LIMIT 1")
    suspend fun getById(matchId: String, isDemo: Boolean): PredictionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PredictionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PredictionEntity>)

    @Query("DELETE FROM predictions WHERE isDemo = :isDemo")
    suspend fun clearByMode(isDemo: Boolean)
}
