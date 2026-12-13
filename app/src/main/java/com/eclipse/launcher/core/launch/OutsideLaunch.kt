package com.eclipse.launcher.core.launch

/** Remembers that ECLIPSE just opened a game or app, so coming back from it doesn't replay the startup animation. */
object OutsideLaunch {
    @Volatile var pending = false
}
