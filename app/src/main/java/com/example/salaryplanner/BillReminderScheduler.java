package com.example.salaryplanner;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Build;
import android.util.Log;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class BillReminderScheduler {

    private static final String TAG         = "BillReminderScheduler";
    private static final String DATE_FORMAT = "yyyy-MM-dd";
    // Notify at 9:00 AM on the reminder day
    private static final int NOTIFY_HOUR   = 9;
    private static final int NOTIFY_MINUTE = 0;

    /**
     * Reads all unpaid bills for the logged-in user and schedules an exact alarm
     * for each one that fires `daysBefore` days before the due date at 9:00 AM.
     * Also persists `daysBefore` so it can be restored after reboot.
     */
    public static void scheduleAllReminders(Context context, int daysBefore) {
        // Persist the setting for boot restore
        context.getSharedPreferences("NotifPrefs", Context.MODE_PRIVATE)
                .edit().putInt("days_before", daysBefore).apply();

        SharedPreferences userPrefs = context.getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);
        long userId = userPrefs.getLong("loggedInUserId", -1);
        if (userId == -1) return;

        DatabaseHelper db = new DatabaseHelper(context);
        Cursor cursor = db.getReadableDatabase().rawQuery(
                "SELECT " + DatabaseHelper.COL_ID + ", " +
                        DatabaseHelper.COL_NAME + ", " +
                        DatabaseHelper.COL_AMOUNT + ", " +
                        DatabaseHelper.COL_DATE +
                        " FROM " + DatabaseHelper.TABLE_BILLS +
                        " WHERE " + DatabaseHelper.COL_BILL_USER_ID + "=? AND " +
                        DatabaseHelper.COL_IS_PAID + "=0",
                new String[]{String.valueOf(userId)});

        if (cursor == null) return;

        SimpleDateFormat sdf = new SimpleDateFormat(DATE_FORMAT, Locale.getDefault());

        while (cursor.moveToNext()) {
            long   id     = cursor.getLong(0);
            String name   = cursor.getString(1);
            double amount = cursor.getDouble(2);
            String date   = cursor.getString(3);

            try {
                Date dueDate = sdf.parse(date);
                if (dueDate == null) continue;

                // Calculate the trigger time: dueDate - daysBefore days, at 9:00 AM
                Calendar triggerCal = Calendar.getInstance();
                triggerCal.setTime(dueDate);
                triggerCal.add(Calendar.DAY_OF_YEAR, -daysBefore);
                triggerCal.set(Calendar.HOUR_OF_DAY, NOTIFY_HOUR);
                triggerCal.set(Calendar.MINUTE, NOTIFY_MINUTE);
                triggerCal.set(Calendar.SECOND, 0);
                triggerCal.set(Calendar.MILLISECOND, 0);

                long triggerMillis = triggerCal.getTimeInMillis();

                // Skip if trigger time is already in the past
                if (triggerMillis <= System.currentTimeMillis()) {
                    Log.d(TAG, "Skipping past reminder for bill: " + name);
                    continue;
                }

                scheduleReminder(context, id, name, date, amount, triggerMillis);
                Log.d(TAG, "Scheduled reminder for '" + name + "' at " + triggerCal.getTime());

            } catch (ParseException e) {
                Log.e(TAG, "Failed to parse due date for bill: " + name + " date=" + date, e);
            }
        }
        cursor.close();
    }

    /**
     * Schedules a single exact alarm for a bill.
     */
    public static void scheduleReminder(Context context, long billId, String billName,
                                        String dueDate, double amount, long triggerMillis) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, NotificationReceiver.class);
        intent.putExtra(NotificationReceiver.EXTRA_BILL_ID,     billId);
        intent.putExtra(NotificationReceiver.EXTRA_BILL_NAME,   billName);
        intent.putExtra(NotificationReceiver.EXTRA_BILL_DATE,   dueDate);
        intent.putExtra(NotificationReceiver.EXTRA_BILL_AMOUNT, amount);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                (int) billId,   // unique request code per bill
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Use setExactAndAllowWhileIdle so the alarm fires even in Doze mode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // On Android 12+ check if we can schedule exact alarms
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (!alarmManager.canScheduleExactAlarms()) {
                    // Fall back to inexact alarm — still works, just less precise
                    alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
                    return;
                }
            }
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
        }
    }

    /**
     * Cancels the alarm for a specific bill (call when bill is marked paid or deleted).
     */
    public static void cancelReminder(Context context, long billId) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, NotificationReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                (int) billId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        alarmManager.cancel(pendingIntent);
        Log.d(TAG, "Cancelled reminder for bill ID: " + billId);
    }

    /**
     * Call this after adding a new bill so it gets scheduled immediately.
     */
    public static void scheduleOneReminder(Context context, long billId, String billName,
                                           String dueDate, double amount) {
        SharedPreferences prefs = context.getSharedPreferences("NotifPrefs", Context.MODE_PRIVATE);
        int daysBefore = prefs.getInt("days_before", 1);

        SimpleDateFormat sdf = new SimpleDateFormat(DATE_FORMAT, Locale.getDefault());
        try {
            Date due = sdf.parse(dueDate);
            if (due == null) return;

            Calendar triggerCal = Calendar.getInstance();
            triggerCal.setTime(due);
            triggerCal.add(Calendar.DAY_OF_YEAR, -daysBefore);
            triggerCal.set(Calendar.HOUR_OF_DAY, NOTIFY_HOUR);
            triggerCal.set(Calendar.MINUTE, NOTIFY_MINUTE);
            triggerCal.set(Calendar.SECOND, 0);
            triggerCal.set(Calendar.MILLISECOND, 0);

            long triggerMillis = triggerCal.getTimeInMillis();
            if (triggerMillis <= System.currentTimeMillis()) return;

            scheduleReminder(context, billId, billName, dueDate, amount, triggerMillis);
        } catch (ParseException e) {
            Log.e(TAG, "Failed to parse due date: " + dueDate, e);
        }
    }
}