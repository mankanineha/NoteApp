package com.example.noteapp;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public class NoteWorker extends Worker {

    private static final String CHANNEL_ID = "media_notes_channel_33";
    private static final int NOTIFICATION_ID = 33;

    public NoteWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        sendReminderNotification();
        return Result.success();
    }

    private void sendReminderNotification() {
        Context context = getApplicationContext();
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        // Create notification channel for API 26+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "MediaNotes Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Periodic reminders to review your notes");
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        // Roll No 33 mod 3 = 0 → "Review your saved notes today"
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("MediaNotes_33")
                .setContentText("Review your saved notes today")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Review your saved notes today"))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);

        if (manager != null) {
            manager.notify(NOTIFICATION_ID, builder.build());
        }
    }
}
