package com.salloum.tv.util

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

enum class DeviceType {
    MOBILE,
    TV
}

object DeviceTypeDetector {

    fun getDeviceType(context: Context): DeviceType {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTvMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        val packageManager = context.packageManager
        val hasLeanbackFeature = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val hasTvFeature = packageManager.hasSystemFeature(PackageManager.FEATURE_TELEVISION)

        return if (isTvMode || hasLeanbackFeature || hasTvFeature) {
            DeviceType.TV
        } else {
            DeviceType.MOBILE
        }
    }
}
