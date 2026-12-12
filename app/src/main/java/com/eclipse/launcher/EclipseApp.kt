package com.eclipse.launcher

import android.app.Application
import com.eclipse.launcher.core.data.EclipseDatabase
import com.eclipse.launcher.core.launch.GameLauncher
import com.eclipse.launcher.core.library.LibraryRepository
import com.eclipse.launcher.core.settings.SettingsStore

/** Shared services. Every dashboard preset and screen uses these same instances. */
class EclipseApp : Application() {
    val db by lazy { EclipseDatabase.build(this) }
    val settings by lazy { SettingsStore(this) }
    val library by lazy { LibraryRepository(this, db) }
    val emulators by lazy { com.eclipse.launcher.core.launch.EmulatorCatalog(this) }
    val launcher by lazy { GameLauncher(this, emulators) }
    val apps by lazy { com.eclipse.launcher.core.apps.AppsRepository(this) }
}
