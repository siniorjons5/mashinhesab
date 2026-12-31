package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.repository.VoiceRuleRepository

class AppContainer(context: Context) {
    private val database: AppDatabase = AppDatabase.getInstance(context)
    val ruleRepository: VoiceRuleRepository = VoiceRuleRepository(
        dao = database.voiceRuleDao(),
        context = context
    )
}
