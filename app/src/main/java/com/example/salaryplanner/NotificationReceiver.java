package com.example.salaryplanner;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Build;

import androidx.core.app.NotificationCompat;

public class NotificationReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID       = "bill_reminders";
    public static final String CHANNEL_NAME     = "Bill Reminders";
    public static final String EXTRA_BILL_ID    = "bill_id";
    public static final String EXTRA_BILL_NAME  = "bill_name";
    public static final String EXTRA_BILL_DATE  = "bill_due_date";
    public static final String EXTRA_BILL_AMOUNT= "bill_amount";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();

        // ── On device boot: reschedule all alarms ──────────────────
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            SharedPreferences prefs = context.getSharedPreferences("NotifPrefs", Context.MODE_PRIVATE);
            int daysBefore = prefs.getInt("days_before", 1);
            BillReminderScheduler.scheduleAllReminders(context, daysBefore);
            return;
        }

        // ── Alarm fired for a specific bill ───────────────────────
        long   billId   = intent.getLongExtra(EXTRA_BILL_ID, -1);
        String billName = intent.getStringExtra(EXTRA_BILL_NAME);
        String dueDate  = intent.getStringExtra(EXTRA_BILL_DATE);
        double amount   = intent.getDoubleExtra(EXTRA_BILL_AMOUNT, 0);

        if (billId == -1 || billName == null) return;

        // Check the bill is still unpaid before notifying
        DatabaseHelper db = new DatabaseHelper(context);
        SharedPreferences userPrefs = context.getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);
        long userId = userPrefs.getLong("loggedInUserId", -1);

        Cursor cursor = db.getReadableDatabase().rawQuery(
                "SELECT " + DatabaseHelper.COL_IS_PAID + " FROM " + DatabaseHelper.TABLE_BILLS +
                        " WHERE " + DatabaseHelper.COL_ID + "=? AND " +
                        DatabaseHelper.COL_BILL_USER_ID + "=?",
                new String[]{String.valueOf(billId), String.valueOf(userId)});

        boolean isPaid = false;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                isPaid = cursor.getInt(0) == 1;
            }
            cursor.close();
        }

        if (!isPaid) {
            showNotification(context, billId, billName, dueDate, amount);
        }
    }

    public static void showNotification(Context context, long billId,
                                        String billName, String dueDate, double amount) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        // Create channel (required on Android 8+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Reminders for upcoming unpaid bills");
            manager.createNotificationChannel(channel);
        }

        // Tap notification → open NotificationsActivity
        Intent openIntent = new Intent(context, NotificationsActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, (int) billId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = "Bill Due Soon: " + billName;
        String body  = String.format("₱%.2f due on %s — tap to review.", amount, dueDate);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        manager.notify((int) billId, builder.build());
    }
}