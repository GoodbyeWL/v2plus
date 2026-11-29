package com.v2plus.app

import android.content.Context
import androidx.multidex.MultiDexApplication
import com.tencent.mmkv.MMKV
import com.v2plus.app.AppConfig.ANG_PACKAGE
import com.v2plus.app.handler.SettingsManager
import com.v2plus.app.handler.V2RayNativeManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AngApplication : MultiDexApplication() {
    companion object {
        lateinit var application: AngApplication
    }

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Attaches the base context to the application.
     * @param base The base context.
     */
    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        application = this
    }

    /**
     * Initializes the application.
     */
    override fun onCreate() {
        super.onCreate()

        MMKV.initialize(this)

        // Ensure critical preference defaults are present in MMKV early
        SettingsManager.initApp(this)
        SettingsManager.setNightMode()

        try {
            V2RayNativeManager.ensureCoreEnv(this)
        } catch (e: Exception) {
            Log.e(AppConfig.TAG, "Core env init deferred until VPN service starts", e)
        }

        es.dmoral.toasty.Toasty.Config.getInstance()
            .setGravity(android.view.Gravity.BOTTOM, 0, 300)
            .apply()
    }
}
