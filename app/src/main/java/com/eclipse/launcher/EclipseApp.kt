package com.eclipse.launcher

import android.app.Application
import kotlinx.coroutines.flow.first
import com.eclipse.launcher.core.data.EclipseDatabase
import com.eclipse.launcher.core.launch.GameLauncher
import com.eclipse.launcher.core.library.LibraryRepository
import com.eclipse.launcher.core.settings.SettingsStore

/** Shared services. Every dashboard preset and screen uses these same instances. */
class EclipseApp : Application(), coil.ImageLoaderFactory {
    /** Images fade in instead of popping, are cached on disk, and use a lighter pixel format on covers to save memory. */
    override fun newImageLoader(): coil.ImageLoader = coil.ImageLoader.Builder(this)
        .crossfade(160)
        .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(0.22).build() }
        .diskCache { coil.disk.DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(256L * 1024 * 1024).build() }
        .allowRgb565(true)
        .respectCacheHeaders(false)
        .build()

    val db by lazy { EclipseDatabase.build(this) }
    val settings by lazy { SettingsStore(this) }
    val library by lazy { LibraryRepository(this, db) }
    val emulators by lazy { com.eclipse.launcher.core.launch.EmulatorCatalog(this) }
    val launcher by lazy { GameLauncher(this, emulators) }
    val systemArt by lazy { com.eclipse.launcher.core.art.SystemArt(this) }
    val secrets by lazy { com.eclipse.launcher.core.settings.Secrets(this) }
    val esde by lazy { com.eclipse.launcher.core.art.EsdeImport(this, db, art) }
    val art by lazy { com.eclipse.launcher.core.art.CoverArt(this, db, secrets, { dataFolder() }, { settings.settings.first().let { s -> s.artSources.filter { it !in s.artSourcesOff } } }) }

    /** The user's data folder, if they chose one and Android still lets ECLIPSE use it. */
    suspend fun dataFolder(): com.eclipse.launcher.core.data.DataFolder? {
        val uri = settings.settings.first().dataFolder ?: return null
        return com.eclipse.launcher.core.data.DataFolder(this, android.net.Uri.parse(uri)).takeIf { it.isUsable() }
    }
    val backup by lazy { com.eclipse.launcher.core.data.Backup(db, settings) }
    val apps by lazy { com.eclipse.launcher.core.apps.AppsRepository(this) }
    val achievements by lazy { com.eclipse.launcher.core.achievements.RetroAchievements(this, secrets) }
    val dual by lazy { com.eclipse.launcher.core.display.DualScreen(this) }
}
