package com.example.salaryplanner;

import android.Manifest;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity {

    private RecyclerView rvNotifications;
    private NotificationAdapter adapter;
    private List<Bill> billList;
    private DatabaseHelper dbHelper;
    private int selectedDaysBefore = 3; // default matches "3 days" pill

    // ── Pill buttons ───────────────────────────────────────────────────
    private TextView btn1Day, btn3Days, btn5Days, btn7Days;

    // Launcher for POST_NOTIFICATIONS permission (Android 13+)
    private final ActivityResultLauncher<String> notifPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    BillReminderScheduler.scheduleAllReminders(this, selectedDaysBefore);
                    Toast.makeText(this, "Notifications enabled!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this,
                            "Notification permission denied — reminders won't appear.",
                            Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        dbHelper = new DatabaseHelper(this);

        // Restore saved days-before preference
        selectedDaysBefore = getSharedPreferences("NotifPrefs", MODE_PRIVATE)
                .getInt("days_before", 3);

        // ── Back button ────────────────────────────────────────────────
        ImageButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        // ── Pill day buttons ───────────────────────────────────────────
        btn1Day  = findViewById(R.id.btn1Day);
        btn3Days = findViewById(R.id.btn3Days);
        btn5Days = findViewById(R.id.btn5Days);
        btn7Days = findViewById(R.id.btn7Days);

        // Set initial highlight based on saved preference
        updatePillSelection(selectedDaysBefore);

        btn1Day.setOnClickListener(v  -> onDaySelected(1));
        btn3Days.setOnClickListener(v -> onDaySelected(3));
        btn5Days.setOnClickListener(v -> onDaySelected(5));
        btn7Days.setOnClickListener(v -> onDaySelected(7));

        // ── RecyclerView ───────────────────────────────────────────────
        rvNotifications = findViewById(R.id.rvNotifications);
        billList = new ArrayList<>();
        loadBillsFromDatabase();

        adapter = new NotificationAdapter(billList, this::onMarkAsPaid);
        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        rvNotifications.setAdapter(adapter);

        // ── Update upcoming count in header ────────────────────────────
        updateUpcomingCount();

        // ── Request notification permission then schedule ──────────────
        requestNotifPermissionAndSchedule();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadBillsFromDatabase();
        updateUpcomingCount();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    // ── Pill selection logic ───────────────────────────────────────────
    private void onDaySelected(int days) {
        selectedDaysBefore = days;

        // Persist
        getSharedPreferences("NotifPrefs", MODE_PRIVATE)
                .edit().putInt("days_before", days).apply();

        // Reschedule
        BillReminderScheduler.scheduleAllReminders(this, selectedDaysBefore);

        Toast.makeText(this,
                "Reminders set to " + days + " day(s) before due date",
                Toast.LENGTH_SHORT).show();

        updatePillSelection(days);
    }

    private void updatePillSelection(int days) {
        // Reset all to inactive
        setPillInactive(btn1Day);
        setPillInactive(btn3Days);
        setPillInactive(btn5Days);
        setPillInactive(btn7Days);

        // Activate the selected one
        switch (days) {
            case 1:  setPillActive(btn1Day);  break;
            case 3:  setPillActive(btn3Days); break;
            case 5:  setPillActive(btn5Days); break;
            case 7:  setPillActive(btn7Days); break;
            default: setPillActive(btn3Days); break;
        }
    }

    private void setPillActive(TextView pill) {
        pill.setBackgroundResource(R.drawable.bg_pill_active);
        pill.setTextColor(0xFFFFFFFF);
    }

    private void setPillInactive(TextView pill) {
        pill.setBackgroundResource(R.drawable.bg_pill_inactive);
        pill.setTextColor(0xFF94A3B8);
    }

    // ── Update the "X Upcoming Bills" header count ─────────────────────
    private void updateUpcomingCount() {
        TextView tvUpcomingCount = findViewById(R.id.tvUpcomingCount);
        if (tvUpcomingCount == null) return;
        long unpaid = 0;
        for (Bill b : billList) {
            if (!b.isPaid) unpaid++;
        }
        tvUpcomingCount.setText(unpaid + " Upcoming Bill" + (unpaid == 1 ? "" : "s"));
    }

    // ── Load bills from DB ─────────────────────────────────────────────
    private void loadBillsFromDatabase() {
        billList.clear();
        long userId = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getLong("loggedInUserId", -1);
        Cursor cursor = dbHelper.getAllBills(userId);
        if (cursor != null) {
            while (cursor.moveToNext()) {
                long    id     = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_ID));
                String  name   = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_NAME));
                double  amount = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_AMOUNT));
                String  cat    = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_CATEGORY));
                String  date   = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_DATE));
                boolean paid   = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_IS_PAID)) == 1;
                billList.add(new Bill(id, name, amount, cat, date, paid));
            }
            cursor.close();
        }
    }

    // ── Mark as paid callback ──────────────────────────────────────────
    private void onMarkAsPaid(Bill bill, int position) {
        boolean updated = dbHelper.updatePaidStatus(bill.id, true);
        if (updated) {
            bill.isPaid = true;
            adapter.notifyItemChanged(position);
            BillReminderScheduler.cancelReminder(this, bill.id);
            updateUpcomingCount();
            Toast.makeText(this, bill.name + " marked as paid!", Toast.LENGTH_SHORT).show();
        }
    }

    // ── Permission + schedule ──────────────────────────────────────────
    private void requestNotifPermissionAndSchedule() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }
        BillReminderScheduler.scheduleAllReminders(this, selectedDaysBefore);
    }
}