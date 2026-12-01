package com.seniorlauncher.midia

import android.app.Application
import com.seniorlauncher.midia.data.local.MiDiaConfigStore
import com.seniorlauncher.midia.domain.DailySpeechNarrator
import com.seniorlauncher.midia.domain.RadioPlayerManager

class MiDiaApp : Application() {

    lateinit var configStore: MiDiaConfigStore
        private set

    lateinit var speechNarrator: DailySpeechNarrator
        private set

    lateinit var radioPlayer: RadioPlayerManager
        private set

    override fun onCreate() {
        super.onCreate()
        configStore = MiDiaConfigStore(this)
        speechNarrator = DailySpeechNarrator(this)
        radioPlayer = RadioPlayerManager(this)
    }

    override fun onTerminate() {
        speechNarrator.release()
        radioPlayer.release()
        super.onTerminate()
    }
}
