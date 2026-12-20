package org.vaishnav.samiti

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(c: Context, i: Intent) {
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(i) ?: return
        if (msgs.isEmpty()) return
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        val ts = msgs[0].timestampMillis
        val p = Parser.parse(body) ?: return
        val id = Db(c).addFromSms(if (ts > 0) ts else System.currentTimeMillis(), p, body)
        if (id > 0 && p.type == "credit") notifyCredit(c, id, p.amount)
    }

    private fun notifyCredit(c: Context, id: Long, amount: Double) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("credit", "जमा राशि", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val open = Intent(c, MainActivity::class.java).apply {
            putExtra("txn", id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(
            c, id.toInt(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        @Suppress("DEPRECATION")
        val b = android.app.Notification.Builder(c)
        if (Build.VERSION.SDK_INT >= 26) b.setChannelId("credit")
        b.setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("₹${U.money(amount)} जमा हुए")
            .setContentText("रसीद बनाने के लिए यहाँ दबाएँ")
            .setContentIntent(pi)
            .setAutoCancel(true)
        nm.notify(id.toInt(), b.build())
    }
}
