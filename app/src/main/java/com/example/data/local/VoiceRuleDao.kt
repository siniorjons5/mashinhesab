package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VoiceRuleDao {
    @Query("SELECT * FROM voice_rules ORDER BY isDefault DESC, createdAt ASC, id ASC")
    fun observeAllRules(): Flow<List<VoiceRuleEntity>>

    @Query("SELECT * FROM voice_rules ORDER BY isDefault DESC, createdAt ASC, id ASC")
    suspend fun getAllRulesOnce(): List<VoiceRuleEntity>

    @Query("SELECT COUNT(*) FROM voice_rules")
    suspend fun getRuleCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: VoiceRuleEntity): Long

    @Update
    suspend fun updateRule(rule: VoiceRuleEntity)

    @Query("DELETE FROM voice_rules WHERE id = :ruleId")
    suspend fun deleteRuleById(ruleId: Long)
}
