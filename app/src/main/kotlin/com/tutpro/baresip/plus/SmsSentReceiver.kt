package com.tutpro.baresip.plus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val aor = intent.getStringExtra("aor") ?: ""
        val time = intent.getLongExtra("time", 0L)
        val resultCode = resultCode

        Log.d("Baresip", "SMS Sent Result: $resultCode for $aor at $time")

        if (aor.isNotEmpty() && time != 0L)
            Utils.onSmsPartSent(aor, time, resultCode)
    }
}
