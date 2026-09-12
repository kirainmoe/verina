package lv.aki.verina.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Telephony
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import lv.aki.verina.engine.RuleEngine
import lv.aki.verina.service.receiver.BatteryReceiver
import lv.aki.verina.service.receiver.PhoneCallReceiver
import lv.aki.verina.service.receiver.SmsReceiver

class EventMonitorRuntime(
    private val context: Context,
    ruleEngine: RuleEngine
) : EventMonitorController {
    private val smsReceiver = SmsReceiver(ruleEngine)
    private val phoneCallReceiver = PhoneCallReceiver(ruleEngine)
    private val batteryReceiver = BatteryReceiver(ruleEngine)

    override var running: Boolean = false
        private set

    override fun start() {
        if (running) return
        ContextCompat.registerReceiver(
            context,
            smsReceiver,
            IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )
        ContextCompat.registerReceiver(
            context,
            phoneCallReceiver,
            IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        running = true
    }

    override fun stop() {
        if (!running) return
        runCatching { context.unregisterReceiver(smsReceiver) }
        runCatching { context.unregisterReceiver(phoneCallReceiver) }
        runCatching { context.unregisterReceiver(batteryReceiver) }
        running = false
    }
}
