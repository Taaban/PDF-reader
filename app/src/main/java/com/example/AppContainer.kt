package com.example

import android.content.Context
import com.example.data.FolioRepository
import com.example.data.local.FolioDatabase
import com.example.data.local.PreferencesRepository

class AppContainer(context: Context) {
    private val database: FolioDatabase by lazy { FolioDatabase.getInstance(context) }
    val repository: FolioRepository by lazy { FolioRepository(database.folioDao()) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(context) }
}
