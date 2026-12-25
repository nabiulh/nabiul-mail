package `in`.nabiul.mail.notification

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import `in`.nabiul.mail.data.MailboxStorage
import `in`.nabiul.mail.data.NabiulMailApi
import java.util.concurrent.TimeUnit

class MailCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val storage = MailboxStorage(applicationContext)
        if (storage.getUserToken().isBlank()) return Result.success()

        val api = NabiulMailApi { storage.getApiBaseUrl() }
        val mailboxes = storage.getMailboxes()

        for (box in mailboxes) {
            val mails = api.fetchMails(box.jwt, limit = 10).getOrNull() ?: continue
            if (mails.isEmpty()) continue
            val maxId = mails.maxOf { it.id }
            val lastSeen = storage.getLastSeenMailId(box.address)
            if (lastSeen == -1) {
                storage.setLastSeenMailId(box.address, maxId)
            } else if (maxId > lastSeen) {
                val newMails = mails.filter { it.id > lastSeen }.sortedBy { it.id }
                newMails.forEach { mail ->
                    NotificationHelper.showNewMailNotification(applicationContext, box.address, mail)
                }
                storage.setLastSeenMailId(box.address, maxId)
            }
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "nabiul_mail_bg_check"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<MailCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
