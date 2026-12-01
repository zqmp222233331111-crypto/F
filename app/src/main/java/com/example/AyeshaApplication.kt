package com.example

import android.app.Application
import android.content.Context
import com.example.data.ApiKeyVerifier
import com.example.data.AyeshaRepository
import com.example.data.KeystoreManager
import com.example.data.SettingsRepository
import com.example.data.db.AyeshaDatabase
import com.example.live.CallAutoMemorySummarizer
import com.example.live.LiveSessionManager
import com.example.live.LiveWebSearchService
import com.example.live.TextChatService
import com.example.live.VoiceSamplePlayer

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val keystoreManager by lazy(LazyThreadSafetyMode.NONE) { KeystoreManager(appContext) }
    val apiKeyVerifier by lazy(LazyThreadSafetyMode.NONE) { ApiKeyVerifier() }
    val database by lazy(LazyThreadSafetyMode.NONE) { AyeshaDatabase.getInstance(appContext) }
    val settingsRepository by lazy(LazyThreadSafetyMode.NONE) { SettingsRepository(appContext) }
    val repository by lazy(LazyThreadSafetyMode.NONE) { AyeshaRepository(database, settingsRepository, keystoreManager) }
    val liveWebSearchService by lazy(LazyThreadSafetyMode.NONE) { LiveWebSearchService() }
    val callAutoMemorySummarizer by lazy(LazyThreadSafetyMode.NONE) { CallAutoMemorySummarizer() }
    val textChatService by lazy(LazyThreadSafetyMode.NONE) { TextChatService() }
    val liveSessionManager by lazy {
        LiveSessionManager(
            context = appContext,
            keystoreManager = keystoreManager,
            settingsRepository = settingsRepository,
            repository = repository,
            liveWebSearchService = liveWebSearchService,
            callAutoMemorySummarizer = callAutoMemorySummarizer
        )
    }
    val voiceSamplePlayer by lazy(LazyThreadSafetyMode.NONE) { VoiceSamplePlayer() }
}

class AyeshaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
