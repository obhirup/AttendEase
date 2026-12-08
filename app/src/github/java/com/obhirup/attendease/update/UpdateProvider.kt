package com.obhirup.attendease.update

import android.content.Context

object UpdateProvider {
    fun create(context: Context): AppUpdater = GithubAppUpdater(context.applicationContext)
}
