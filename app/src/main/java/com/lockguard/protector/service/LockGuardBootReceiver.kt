package com.lockguard.protector.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lockguard.protector.data.LockGuardPrefs

class LockGuardBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        LockGuardPrefs.ensureLoaded(context)
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            TelegramGuardService.syncState(context)
        }
    }
}
