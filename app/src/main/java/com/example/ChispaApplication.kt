package com.example

import android.app.Application
import com.example.data.local.ChispaDatabase
import com.example.data.local.PreferencesStore
import com.example.data.remote.ChispaApiClient
import com.example.data.remote.KokoroTtsClient
import com.example.data.remote.SupabaseRestClient
import com.example.data.repository.ChispaRepository
import com.example.data.speech.VoiceSpeechEngine

class ChispaApplication : Application() {
    lateinit var database: ChispaDatabase
        private set
    lateinit var preferencesStore: PreferencesStore
        private set
    lateinit var repository: ChispaRepository
        private set
    lateinit var apiClient: ChispaApiClient
        private set
    lateinit var ttsClient: KokoroTtsClient
        private set
    lateinit var supabaseClient: SupabaseRestClient
        private set
    lateinit var speechEngine: VoiceSpeechEngine
        private set
    lateinit var tasksRepository: com.example.data.repository.TasksRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = ChispaDatabase.getInstance(this)
        preferencesStore = PreferencesStore(this)
        repository = ChispaRepository(database, preferencesStore)
        apiClient = ChispaApiClient()
        ttsClient = KokoroTtsClient(this)
        supabaseClient = SupabaseRestClient()
        speechEngine = VoiceSpeechEngine(this)
        tasksRepository = com.example.data.repository.TasksRepository(
            context = this,
            db = database,
            preferencesStore = preferencesStore,
            apiClient = apiClient,
            supabaseClient = supabaseClient,
        )
        com.example.data.reader.ReaderDocumentProcessor.cleanupOrphanedTempFiles(this)
    }

    override fun onTerminate() {
        speechEngine.destroy()
        ttsClient.shutdown()
        super.onTerminate()
    }
}
