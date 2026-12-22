package com.personal.ioslauncher

import android.app.Application
import com.personal.ioslauncher.data.repo.AppRepository
import com.personal.ioslauncher.data.repo.LayoutStorage
import com.personal.ioslauncher.data.repo.SettingsStore
import com.personal.ioslauncher.icons.IconCacheManager
import com.personal.ioslauncher.icons.IconPackManager

class IOSLauncherApp : Application() {

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var layoutStorage: LayoutStorage
        private set

    lateinit var appRepository: AppRepository
        private set

    lateinit var iconPackManager: IconPackManager
        private set

    lateinit var iconCacheManager: IconCacheManager
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        layoutStorage = LayoutStorage(this)
        appRepository = AppRepository(this, settingsStore)
        iconPackManager = IconPackManager(this)
        iconCacheManager = IconCacheManager(this, settingsStore, iconPackManager)

        val currentPack = settingsStore.loadSettings().iconPackPackage
        if (currentPack.isNotEmpty()) {
            iconPackManager.loadPack(currentPack)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            iconCacheManager.trimMemory(level)
        }
    }
}
