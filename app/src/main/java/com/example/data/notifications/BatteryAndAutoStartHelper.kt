package com.example.data.notifications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

enum class OemBrandFamily {
    XIAOMI,
    OPPO_REALME,
    VIVO,
    ONEPLUS,
    HUAWEI_HONOR,
    SAMSUNG,
    ASUS,
    TRANSSION,
    LENOVO,
    STOCK_OTHER,
}

object BatteryAndAutoStartHelper {

    fun detectOemBrand(
        manufacturer: String = Build.MANUFACTURER,
        brand: String = Build.BRAND,
    ): OemBrandFamily {
        val normalized = "$manufacturer $brand".trim().lowercase()
        return when {
            normalized.contains("xiaomi") ||
                normalized.contains("redmi") ||
                normalized.contains("poco") ||
                normalized.contains("blackshark") -> OemBrandFamily.XIAOMI

            normalized.contains("oppo") ||
                normalized.contains("realme") ||
                normalized.contains("oplus") -> OemBrandFamily.OPPO_REALME

            normalized.contains("vivo") ||
                normalized.contains("iqoo") -> OemBrandFamily.VIVO

            normalized.contains("oneplus") -> OemBrandFamily.ONEPLUS

            normalized.contains("huawei") ||
                normalized.contains("honor") -> OemBrandFamily.HUAWEI_HONOR

            normalized.contains("samsung") -> OemBrandFamily.SAMSUNG

            normalized.contains("asus") -> OemBrandFamily.ASUS

            normalized.contains("infinix") ||
                normalized.contains("tecno") ||
                normalized.contains("itel") ||
                normalized.contains("transsion") -> OemBrandFamily.TRANSSION

            normalized.contains("lenovo") -> OemBrandFamily.LENOVO

            else -> OemBrandFamily.STOCK_OTHER
        }
    }

    fun oemDisplayName(
        brandFamily: OemBrandFamily = detectOemBrand(),
        isBangla: Boolean = false,
    ): String {
        return when (brandFamily) {
            OemBrandFamily.XIAOMI -> "Xiaomi / Redmi / POCO"
            OemBrandFamily.OPPO_REALME -> "OPPO / realme"
            OemBrandFamily.VIVO -> "vivo / iQOO"
            OemBrandFamily.ONEPLUS -> "OnePlus"
            OemBrandFamily.HUAWEI_HONOR -> "Huawei / Honor"
            OemBrandFamily.SAMSUNG -> "Samsung"
            OemBrandFamily.ASUS -> "ASUS"
            OemBrandFamily.TRANSSION -> "Infinix / TECNO / itel"
            OemBrandFamily.LENOVO -> "Lenovo"
            OemBrandFamily.STOCK_OTHER -> if (isBangla) "অ্যান্ড্রয়েড ডিভাইস" else "Android Device"
        }
    }

    fun candidateAutoStartComponents(brandFamily: OemBrandFamily): List<Pair<String, String>> {
        return when (brandFamily) {
            OemBrandFamily.XIAOMI -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
                "com.miui.securitycenter" to "com.miui.powercenter.PowerSettings",
            )

            OemBrandFamily.OPPO_REALME -> listOf(
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
                "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
                "com.coloros.oppoguardelf" to "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
            )

            OemBrandFamily.VIVO -> listOf(
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            )

            OemBrandFamily.ONEPLUS -> listOf(
                "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
                "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            )

            OemBrandFamily.HUAWEI_HONOR -> listOf(
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
                "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            )

            OemBrandFamily.SAMSUNG -> listOf(
                "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
                "com.samsung.android.sm" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            )

            OemBrandFamily.ASUS -> listOf(
                "com.asus.mobilemanager" to "com.asus.mobilemanager.autostart.AutoStartActivity",
                "com.asus.mobilemanager" to "com.asus.mobilemanager.powersaver.PowerSaverSettings",
            )

            OemBrandFamily.TRANSSION -> listOf(
                "com.transsion.phonemaster" to "com.transsion.phonemaster.autostart.AutoStartActivity",
                "com.transsion.hios.settings" to "com.transsion.hios.settings.AutoStartActivity",
            )

            OemBrandFamily.LENOVO -> listOf(
                "com.lenovo.security" to "com.lenovo.security.purebackground.PureBackgroundActivity",
            )

            OemBrandFamily.STOCK_OTHER -> emptyList()
        }
    }

    fun resolveDirectBatteryWhitelistIntent(context: Context): Intent? {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)) {
            return null
        }
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        val resolved = runCatching {
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        return if (resolved != null) intent else null
    }

    fun buildBatterySettingsFallbackIntent(context: Context): Intent {
        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val resolved = runCatching {
            context.packageManager.resolveActivity(listIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        if (resolved != null) return listIntent
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun resolveAutoStartIntent(context: Context): Intent? {
        val brandFamily = detectOemBrand()
        if (brandFamily == OemBrandFamily.STOCK_OTHER) return null
        val candidates = candidateAutoStartComponents(brandFamily)
        for ((pkg, cls) in candidates) {
            val intent = Intent().apply {
                component = ComponentName(pkg, cls)
            }
            val resolveInfo = runCatching {
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()
            if (resolveInfo?.activityInfo?.exported == true) {
                return intent
            }
        }
        return null
    }

    fun hasOemAutoStartOrBatteryControls(context: Context): Boolean {
        return resolveAutoStartIntent(context) != null
    }

    fun buildAutoStartOrAppInfoIntent(context: Context): Intent {
        return resolveAutoStartIntent(context)
            ?: Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
    }
}
