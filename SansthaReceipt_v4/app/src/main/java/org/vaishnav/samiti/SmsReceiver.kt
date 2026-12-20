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
        val p = Parser.parse(body) ?: return
        val ts = p.ts ?: msgs[0].timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis()
        val db = Db(c)
        val id = db.addFromSms(ts, p, body)
        if (id <= 0 || p.type != "credit") return

        // Receipt number + JPG apne aap
        val t = try {
            Auto.makeDraft(c, db, id)
        } catch (e: Exception) {
            db.get(id)
        }
        notifyCredit(c, id, p.amount, t?.receiptNo ?: "")
    }

    private fun notifyCredit(c: Context, id: Long, amount: Double, receiptNo: String) {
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
        val text = if (receiptNo.isNotEmpty()) "रसीद $receiptNo बन गई। नाम/मोबाइल/पता भरकर भेजें"
        else "रसीद बनाने के लिए यहाँ दबाएँ"
        b.setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("₹${U.money(amount)} जमा हुए")
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
        nm.notify(id.toInt(), b.build())
    }
}
