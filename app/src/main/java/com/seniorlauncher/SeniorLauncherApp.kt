package com.seniorlauncher

import android.app.Application
import com.seniorlauncher.data.local.ContactRepository
import com.seniorlauncher.data.local.LauncherDataStore
import com.seniorlauncher.domain.AppPackageManager

/**
 * Clase Application principal de Inicio Fácil.
 * Expone los repositorios locales sin servicios de analítica ni seguimiento.
 */
class SeniorLauncherApp : Application() {

    lateinit var dataStore: LauncherDataStore
        private set

    lateinit var contactRepository: ContactRepository
        private set

    lateinit var appPackageManager: AppPackageManager
        private set

    override fun onCreate() {
        super.onCreate()
        dataStore = LauncherDataStore(this)
        contactRepository = ContactRepository(this, dataStore)
        appPackageManager = AppPackageManager(this)
    }
}
