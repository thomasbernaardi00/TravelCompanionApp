package com.example.travelcompanion

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.WorkerParameters
import androidx.work.CoroutineWorker
import com.example.travelcompanion.data.AppDatabase
import java.time.LocalDate
import java.time.temporal.ChronoUnit


class JourneyReminderWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {

        android.util.Log.d("WORKER_DEBUG", "JourneyReminderWorker eseguito")

        //NOTIFICA DI TEST
       // showNotification(
        //    "TEST Worker TravelCompanion",
       //     "il Worker funziona"
       // )

        val db = AppDatabase.getDatabase(applicationContext)
        val trips = db.tripDao().getAllTrips()

        if (trips.isEmpty()) {
            android.util.Log.d("WORKER_DEBUG", "Nessun viaggio trovato nel DB")
            return Result.success()
        }

        val formatter = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")

        val lastTrip = trips.maxByOrNull {
            LocalDate.parse(it.date, formatter)
        }

        val lastTripDate = LocalDate.parse(lastTrip!!.date, formatter)
        val today = LocalDate.now()

        val days = ChronoUnit.DAYS.between(lastTripDate, today)

        android.util.Log.d("WORKER_DEBUG", "Ultimo viaggio registrato: $days giorni fa")

        if (days >= 7) {
            showNotification(
                "È da un po’ che non registri un viaggio",
                "L'ultimo viaggio risale a $days giorni fa."
            )
        }

        return Result.success()
    }

    private fun showNotification(title: String, message: String) {
        val channelId = "trip_reminder_channel"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Promemoria Viaggi",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()

        manager.notify(1001, notification)
    }
}