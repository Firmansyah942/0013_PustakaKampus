package com.example.di

import android.content.Context
import com.example.data.local.LocalArchiveManager
import com.example.data.local.SessionManager
import com.example.data.remote.ApiClientProvider
import com.example.data.remote.LibraryRepository
import com.example.data.remote.LocalSandboxHttpServer

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val sessionManager: SessionManager by lazy {
        SessionManager(appContext)
    }

    val sandboxHttpServer: LocalSandboxHttpServer by lazy {
        LocalSandboxHttpServer(appContext)
    }

    val apiClientProvider: ApiClientProvider by lazy {
        ApiClientProvider(sessionManager, sandboxHttpServer)
    }

    val repository: LibraryRepository by lazy {
        LibraryRepository(apiClientProvider, sessionManager)
    }

    val archiveManager: LocalArchiveManager by lazy {
        LocalArchiveManager(appContext)
    }
}
