package com.cliento.crm

import android.content.Context
import com.cliento.crm.data.local.ClientoDatabase
import com.cliento.crm.data.preferences.PreferencesRepository
import com.cliento.crm.data.repository.ClientoRepository

class AppContainer(context: Context) {
    val database: ClientoDatabase = ClientoDatabase.getInstance(context)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(context)
    val repository: ClientoRepository = ClientoRepository(database, preferencesRepository)
}
