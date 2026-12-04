package com.aethertune.optimizer

import android.app.Application
import android.os.Build
import com.aethertune.optimizer.engine.AccessBridge
import org.conscrypt.Conscrypt
import java.security.Security

class AetherTuneApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT < 29) {
            Security.insertProviderAt(Conscrypt.newProvider(), 1)
        }
        AccessBridge.install(this)
    }
}