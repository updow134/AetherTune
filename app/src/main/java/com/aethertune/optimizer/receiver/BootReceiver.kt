package com.aethertune.optimizer.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aethertune.optimizer.engine.TuneRepository
import com.aethertune.optimizer.service.WatchdogService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED) return
        val repo = TuneRepository(context)
        if (!repo.startOnBoot) return
        WatchdogService.start(context)
    }
}
