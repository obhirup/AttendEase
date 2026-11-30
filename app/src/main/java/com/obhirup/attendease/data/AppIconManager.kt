package com.obhirup.attendease.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Manages switching the active Android launcher `<activity-alias>` corresponding to the
 * user's selected app icon accent key (`irisPastel`, `blue`, `pastelRed`, `pink`, `emerald`, `amber`).
 */
object AppIconManager {

    const val DEFAULT_ICON_KEY: String = "irisPastel"

    private val iconAliases: Map<String, String> = linkedMapOf(
        "irisPastel" to "MainActivityIris",
        "blue" to "MainActivityBlue",
        "pastelRed" to "MainActivityRed",
        "pink" to "MainActivityPink",
        "emerald" to "MainActivityEmerald",
        "amber" to "MainActivityAmber",
    )

    fun supportedIconKeys(): Set<String> = iconAliases.keys

    fun aliasForKey(iconKey: String): String? = iconAliases[iconKey]

    /**
     * Enables the `<activity-alias>` for [targetKey] before disabling all other aliases so
     * at least one launcher entry stays active at all times.
     */
    fun applyLauncherIcon(context: Context, targetKey: String): Boolean {
        val targetAlias = iconAliases[targetKey] ?: return false
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName
        val targetComponent = ComponentName(pkg, "$pkg.$targetAlias")

        if (pm.getComponentEnabledSetting(targetComponent) !=
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        ) {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }

        for ((key, alias) in iconAliases) {
            if (key == targetKey) continue
            val component = ComponentName(pkg, "$pkg.$alias")
            if (pm.getComponentEnabledSetting(component) !=
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            ) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
        return true
    }

    /**
     * Resolves the currently enabled launcher icon key, defaulting to [DEFAULT_ICON_KEY].
     */
    fun resolveCurrentIconKey(context: Context): String {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName

        for ((key, alias) in iconAliases) {
            val component = ComponentName(pkg, "$pkg.$alias")
            val state = pm.getComponentEnabledSetting(component)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return key
            }
            if (key == DEFAULT_ICON_KEY &&
                state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            ) {
                return key
            }
        }
        return DEFAULT_ICON_KEY
    }
}
