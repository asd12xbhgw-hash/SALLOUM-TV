package com.salloum.tv

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.salloum.tv.ui.mobile.MobileLiveTvApp
import com.salloum.tv.ui.tv.TvLiveTvApp
import com.salloum.tv.util.AppUpdateManager
import com.salloum.tv.util.DeviceType
import com.salloum.tv.util.DeviceTypeDetector
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val detectedDeviceType = DeviceTypeDetector.getDeviceType(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0F0F13),
                    surface = Color(0xFF16161E),
                    primary = Color(0xFFE50914)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0F0F13)
                ) {
                    when (detectedDeviceType) {
                        DeviceType.TV -> TvLiveTvApp()
                        DeviceType.MOBILE -> MobileLiveTvApp()
                    }
                }

                // Self-update check at launch (silent when no update)
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                LaunchedEffect(Unit) {
                    scope.launch {
                        val update = AppUpdateManager.checkForUpdate(
                            context.packageManager.getPackageInfo(context.packageName, 0).let {
                                if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else it.versionCode
                            }
                        )
                        if (update != null && update.apkUrl.isNotBlank()) {
                            Toast.makeText(context, "يتوفر تحديث جديد v${update.versionName} — جاري التنزيل...", Toast.LENGTH_LONG).show()
                            val apk = AppUpdateManager.downloadApk(update.apkUrl, context)
                            if (apk != null && apk.length() > 0) {
                                AppUpdateManager.installApk(context, apk)
                            }
                        }
                    }
                }
            }
        }
    }
}
