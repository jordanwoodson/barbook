package com.barbook.app

import android.content.Context
import com.barbook.app.ai.AiStudioClient
import com.barbook.app.audio.StudioAudioEngine
import com.barbook.app.data.BarbookDatabase
import com.barbook.app.data.SecretVault
import com.barbook.app.data.SettingsRepository
import com.barbook.app.data.SongRepository
import com.barbook.app.phonetics.CmuDictionary
import com.barbook.app.phonetics.LyricAnalyzer
import com.barbook.app.phonetics.PhoneticEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BarbookContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database = BarbookDatabase(appContext)
    val secretVault = SecretVault(appContext)
    val settingsRepository = SettingsRepository(appContext, secretVault)
    val songRepository = SongRepository(database, settingsRepository)
    val phoneticEngine = PhoneticEngine()
    val lyricAnalyzer = LyricAnalyzer(phoneticEngine)
    val aiStudioClient = AiStudioClient(phoneticEngine)
    val audioEngine = StudioAudioEngine(appContext)

    init {
        appScope.launch {
            songRepository.initialize()
            songRepository.customPronunciations.collect { list ->
                phoneticEngine.setCustomPronunciations(list)
            }
        }
        appScope.launch {
            runCatching {
                appContext.assets.open("cmudict.tsv").use { stream ->
                    CmuDictionary.loadFromStream(stream)
                }
            }.onSuccess { dict ->
                phoneticEngine.installDictionary(dict)
            }
        }
    }
}
