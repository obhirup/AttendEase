package com.obhirup.attendease.update

import android.content.Context

object UpdateProvider {
    fun create(@Suppress("UNUSED_PARAMETER") context: Context): AppUpdater = NoOpAppUpdater
}
