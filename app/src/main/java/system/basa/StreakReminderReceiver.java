package system.basa;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

public class StreakReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID   = "basa_streak_channel";
    private static final int    NOTIF_ID     = 1001;

    @Override
    public void onReceive(Context context, Intent intent) {

        // If device rebooted — reschedule the alarm
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            StreakReminderScheduler.schedule(context);
            return;
        }

        // Check if student already read today
        android.content.SharedPreferences prefs =
                context.getSharedPreferences("basa_streak", Context.MODE_PRIVATE);
        String lastRead = prefs.getString("last_read_date", "");
        String today    = new java.text.SimpleDateFormat(
                "yyyy-MM-dd", java.util.Locale.US)
                .format(new java.util.Date());

        if (today.equals(lastRead)) return; // already read today — skip

        // Create notification channel (Android 8+)
        createNotificationChannel(context);

        // Tap notification → open home page
        Intent openIntent = new Intent(context, home_page.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);

        // Get student streak from SharedPreferences
        android.content.SharedPreferences session =
                context.getSharedPreferences("basa_session", Context.MODE_PRIVATE);
        int streak = session.getInt("streak_cache", 0);

        String title;
        String message;

        if (streak == 0) {
            title   = "📚 Start your reading streak!";
            message = "Read an article today and begin your BASA journey.";
        } else if (streak < 3) {
            title   = "🔥 Keep your streak alive!";
            message = "You have a " + streak + "-day streak. Don't break it — read today!";
        } else if (streak < 7) {
            title   = "🔥 " + streak + "-day streak!";
            message = "You're on a roll! Read one article to keep your streak going.";
        } else {
            title   = "🏆 " + streak + "-day streak — Amazing!";
            message = "You're a reading champion! Don't stop now. Read today's article.";
        }

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle(title)
                        .setContentText(message)
                        .setStyle(new NotificationCompat.BigTextStyle()
                                .bigText(message))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setContentIntent(pendingIntent)
                        .setAutoCancel(true)
                        .setColor(0xFF7B2FBE);

        NotificationManager manager =
                (NotificationManager) context.getSystemService(
                        Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(NOTIF_ID, builder.build());
        }
    }

    private void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Reading Streak Reminder",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(
                    "Daily reminder to maintain your reading streak");
            channel.enableLights(true);
            channel.setLightColor(0xFF7B2FBE);

            NotificationManager manager =
                    (NotificationManager) context.getSystemService(
                            Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}