package `in`.nabiul.mail.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import `in`.nabiul.mail.MainActivity
import `in`.nabiul.mail.R
import `in`.nabiul.mail.model.EmailMessage

object NotificationHelper {
    private const val CHANNEL_ID = "nabiul_mail_inbox"
    private const val CHANNEL_NAME = "Nabiul Mail Alerts"
    private const val CHANNEL_DESC = "Instant notifications for new emails & OTPs across all @nabiul.in mailboxes"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC
                    enableLights(true)
                    enableVibration(true)
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }

    fun showNewMailNotification(
        context: Context,
        mailboxAddress: String,
        mail: EmailMessage
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_address", mailboxAddress)
            putExtra("open_mail_id", mail.id)
        }
        val notifId = (mailboxAddress.hashCode() * 31) + mail.id
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val otp = mail.otpCodes.firstOrNull()
        val title = if (otp != null) {
            "OTP $otp • $mailboxAddress"
        } else {
            "New Mail • $mailboxAddress"
        }
        val preview = mail.textBody.replace(Regex("\\s+"), " ").trim().take(220)
        val bigText = buildString {
            append("From: ").append(mail.source).append('\n')
            append("Subject: ").append(mail.subject)
            if (preview.isNotBlank()) {
                append("\n\n").append(preview)
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mail)
            .setColor(0xFF1A73E8.toInt())
            .setContentTitle(title)
            .setContentText("${mail.source} — ${mail.subject}")
            .setSubText(mailboxAddress)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(bigText)
                    .setSummaryText("Nabiul Mail")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EMAIL)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (otp != null) {
            val copyIntent = Intent(context, CopyOtpReceiver::class.java).apply {
                putExtra("otp_code", otp)
                putExtra("notif_id", notifId)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                R.drawable.ic_stat_mail,
                "Copy OTP ($otp)",
                copyPending
            )
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }
}
