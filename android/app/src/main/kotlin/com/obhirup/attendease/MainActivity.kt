package com.obhirup.attendease

import android.content.ComponentName
import android.content.pm.PackageManager
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    companion object {
        private const val CHANNEL = "com.obhirup.attendease/app_icon"
        private const val DEFAULT_ICON_KEY = "irisPastel"

        private val ICON_ALIASES = mapOf(
            "irisPastel" to "MainActivityIris",
            "blue" to "MainActivityBlue",
            "pastelRed" to "MainActivityRed",
            "pink" to "MainActivityPink",
            "emerald" to "MainActivityEmerald",
            "amber" to "MainActivityAmber"
        )
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "setIcon" -> {
                        val iconName = call.argument<String>("iconName")
                        if (iconName == null || !ICON_ALIASES.containsKey(iconName)) {
                            result.error(
                                "INVALID_ICON",
                                "Unsupported icon key: $iconName",
                                null
                            )
                            return@setMethodCallHandler
                        }
                        try {
                            applyLauncherIcon(iconName)
                            result.success(true)
                        } catch (e: Exception) {
                            result.error("SET_ICON_FAILED", e.message, null)
                        }
                    }
                    "getCurrentIcon" -> {
                        result.success(resolveCurrentIcon())
                    }
                    else -> result.notImplemented()
                }
            }
    }

    private fun applyLauncherIcon(targetKey: String) {
        val pm = packageManager
        val targetAlias = ICON_ALIASES[targetKey] ?: return
        val targetComponent = ComponentName(packageName, "$packageName.$targetAlias")

        // Enable the target alias before disabling others so at least one alias stays active.
        if (pm.getComponentEnabledSetting(targetComponent) !=
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        ) {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        for ((key, alias) in ICON_ALIASES) {
            if (key == targetKey) continue
            val component = ComponentName(packageName, "$packageName.$alias")
            if (pm.getComponentEnabledSetting(component) !=
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            ) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    private fun resolveCurrentIcon(): String {
        val pm = packageManager
        for ((key, alias) in ICON_ALIASES) {
            val component = ComponentName(packageName, "$packageName.$alias")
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
