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

    lateinit var whatsAppRepository: com.seniorlauncher.data.local.WhatsAppRepository
        private set

    lateinit var backupRepository: com.seniorlauncher.data.local.BackupRepository
        private set

    lateinit var appPackageManager: AppPackageManager
        private set

    override fun onCreate() {
        super.onCreate()
        dataStore = LauncherDataStore(this)
        contactRepository = ContactRepository(this, dataStore)
        whatsAppRepository = com.seniorlauncher.data.local.WhatsAppRepository(this)
        backupRepository = com.seniorlauncher.data.local.BackupRepository(
            this,
            dataStore,
            contactRepository,
            whatsAppRepository
        )
        appPackageManager = AppPackageManager(this)
        com.seniorlauncher.domain.CaregiverReportHelper.scheduleNextWeeklyCheck(this)
        com.seniorlauncher.domain.SeniorAnalyticsManager.schedulePeriodicTasks(this)
    }
}
