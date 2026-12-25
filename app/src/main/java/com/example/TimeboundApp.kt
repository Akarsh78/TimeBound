package com.example

import android.app.Application
import com.example.data.local.TimeboundDatabase
import com.example.data.repository.SessionManager
import com.example.data.repository.TimeboundRepository
import com.example.firebase.AiAssistantRepository
import com.example.firebase.CloudRepository
import com.example.firebase.FtlRateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TimeboundApp : Application() {

    lateinit var database: TimeboundDatabase
        private set
    lateinit var repository: TimeboundRepository
        private set
    val cloudRepository: CloudRepository by lazy { CloudRepository(this) }
    val ftlRateRepository: FtlRateRepository by lazy { FtlRateRepository(this) }
    val aiRepository: AiAssistantRepository by lazy { AiAssistantRepository() }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = TimeboundDatabase.getInstance(this)
        repository = TimeboundRepository(
            dao = database.dao(),
            sessionManager = SessionManager(this)
        )
        appScope.launch {
            TimeboundDatabase.seedIfEmpty(database)
        }
    }
}
