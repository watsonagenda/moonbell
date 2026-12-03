package io.github.watsonagenda.moonbell.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Best-effort entry points into the vendor's background/autostart settings. */
data class OemGuide(
    val brand: String,
    val autostart: List<Intent>,
    val power: List<Intent>,
)

object OemGuidance {

    fun brand(): String {
        val name = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return when {
            name.contains("xiaomi") || name.contains("redmi") || name.contains("poco") ->
                "Xiaomi / HyperOS"
            name.contains("oppo") || name.contains("oneplus") || name.contains("realme") ->
                "OPPO / OnePlus"
            name.contains("vivo") || name.contains("iqoo") -> "vivo / iQOO"
            name.contains("honor") -> "HONOR"
            name.contains("huawei") -> "Huawei"
            name.contains("samsung") -> "Samsung"
            else -> {
                val manufacturer = Build.MANUFACTURER
                if (manufacturer.isBlank() || manufacturer.equals("unknown", ignoreCase = true)) {
                    "Android"
                } else {
                    manufacturer
                }
            }
        }
    }

    fun guide(): OemGuide {
        val name = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        val autostart = mutableListOf<Intent>()
        val power = mutableListOf<Intent>()
        when {
            name.contains("xiaomi") || name.contains("redmi") || name.contains("poco") -> {
                autostart += component(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                )
                power += component("com.miui.securitycenter", "com.miui.powercenter.PowerSettings")
            }

            name.contains("huawei") || name.contains("honor") -> {
                val packageName = if (name.contains("honor")) {
                    "com.hihonor.systemmanager"
                } else {
                    "com.huawei.systemmanager"
                }
                autostart += component(
                    packageName,
                    "com.${if (name.contains("honor")) "hihonor" else "huawei"}.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                )
                power += component(
                    packageName,
                    "com.${if (name.contains("honor")) "hihonor" else "huawei"}.systemmanager.optimize.process.ProtectActivity",
                )
            }

            name.contains("oppo") || name.contains("oneplus") || name.contains("realme") -> {
                autostart += component(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.startupapp.StartupAppListActivity",
                )
                autostart += component(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                )
                autostart += component(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.startupapp.StartupAppListActivity",
                )
                power += component(
                    "com.coloros.oppoguardelf",
                    "com.coloros.powermgr.PowerUsageDetailActivity",
                )
            }

            name.contains("vivo") || name.contains("iqoo") -> {
                autostart += component(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                )
                autostart += component(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                )
            }

            name.contains("samsung") -> {
                power += component(
                    "com.samsung.android.lool",
                    "com.samsung.android.sm.ui.battery.BatteryActivity",
                )
                power += component(
                    "com.samsung.android.lool",
                    "com.samsung.android.sm.ui.ram.RamActivity",
                )
            }
        }
        return OemGuide(brand(), autostart, power)
    }

    fun tryOpen(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            try {
                context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Exception) {
                // The vendor page is absent on this build; try the next one / fallback.
            }
        }
        return false
    }

    fun openAppDetails(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            // Nothing else we can do without a settings activity.
        }
    }

    private fun component(packageName: String, className: String): Intent =
        Intent().setComponent(ComponentName(packageName, className))
}
