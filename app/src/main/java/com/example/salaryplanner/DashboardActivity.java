package com.example.salaryplanner;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.util.ArrayList;

public class DashboardActivity extends AppCompatActivity {

    private PieChart budgetPieChart;
    private TextView tvWelcome, tvSalaryDisp;
    private TextView tvAiSuggestion;
    private LinearLayout tvAiLoading, tvAiError;
    private ImageButton btnRefreshAi;
    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        dbHelper = new DatabaseHelper(this);

        // ── Bind views ─────────────────────────────────────────────────
        budgetPieChart = findViewById(R.id.budgetPieChart);
        tvWelcome      = findViewById(R.id.tvWelcome);
        tvSalaryDisp   = findViewById(R.id.tvSalaryDisp);
        tvAiSuggestion = findViewById(R.id.tvAiSuggestion);
        tvAiLoading    = findViewById(R.id.tvAiLoading);
        tvAiError      = findViewById(R.id.tvAiError);
        btnRefreshAi   = findViewById(R.id.btnRefreshAi);

        // ── Notification button ────────────────────────────────────────
        ImageButton btnNotification = findViewById(R.id.btnNotification);
        btnNotification.setOnClickListener(v ->
                startActivity(new Intent(this, NotificationsActivity.class)));

        // ── Refresh AI button ──────────────────────────────────────────
        btnRefreshAi.setOnClickListener(v -> loadAiSuggestions());

        // ── Load data ──────────────────────────────────────────────────
        displayUserData();
        setupPieChart();
        updateRemainingBalance();
        loadAiSuggestions();

        // ── Bottom navigation ──────────────────────────────────────────
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.home);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.home) return true;

            Intent intent = null;
            if      (id == R.id.nav_expenses) intent = new Intent(this, ExpensesActivity.class);
            else if (id == R.id.nav_savings)  intent = new Intent(this, SavingsActivity.class);
            else if (id == R.id.nav_reports)  intent = new Intent(this, ReportsActivity.class);
            else if (id == R.id.nav_profile)  intent = new Intent(this, ProfileActivity.class);

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        displayUserData();
        setupPieChart();
        updateRemainingBalance();
    }

    // ── Display name & salary ──────────────────────────────────────────
    private void displayUserData() {
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        long userId = prefs.getLong("loggedInUserId", -1);
        String salaryStr = prefs.getString("salaryAmount", "0");

        // Get first name from DB
        String firstName = "User";
        android.database.Cursor cursor = dbHelper.getUserById(userId);
        if (cursor != null && cursor.moveToFirst()) {
            firstName = cursor.getString(
                    cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_FNAME));
            cursor.close();
        }

        try {
            double salaryValue = Double.parseDouble(salaryStr.replace(",", "").trim());
            tvSalaryDisp.setText("₱" + String.format("%,.0f", salaryValue));
        } catch (NumberFormatException e) {
            tvSalaryDisp.setText("₱0");
        }
        tvWelcome.setText("Welcome back,\n" + firstName);
    }

    // ── Remaining balance card ─────────────────────────────────────────
    private void updateRemainingBalance() {
        TextView tvRemaining = findViewById(R.id.tvRemainingBalance);
        if (tvRemaining == null) return;

        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        double salary;
        try {
            salary = Double.parseDouble(
                    prefs.getString("salaryAmount", "0").replace(",", "").trim());
        } catch (NumberFormatException e) {
            salary = 0;
        }

        long userId = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getLong("loggedInUserId", -1);
        double spent = dbHelper.getPaidTotalByCategory(userId, "Needs")
                + dbHelper.getPaidTotalByCategory(userId, "Wants")
                + dbHelper.getPaidTotalByCategory(userId, "Savings");
        double remaining = salary - spent;

        tvRemaining.setText("₱" + String.format("%,.0f", remaining));
        tvRemaining.setTextColor(remaining >= 0
                ? Color.parseColor("#22C55E")
                : Color.parseColor("#EF4444"));
    }

    // ── Pie chart ──────────────────────────────────────────────────────
    private void setupPieChart() {
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        float needs   = prefs.getInt("percentNeeds",   50);
        float wants   = prefs.getInt("percentWants",   30);
        float savings = prefs.getInt("percentSavings", 20);

        ArrayList<PieEntry> entries = new ArrayList<>();
        entries.add(new PieEntry(needs,   "Needs"));
        entries.add(new PieEntry(wants,   "Wants"));
        entries.add(new PieEntry(savings, "Savings"));

        ArrayList<Integer> colors = new ArrayList<>();
        colors.add(Color.parseColor("#22C55E"));
        colors.add(Color.parseColor("#166534"));
        colors.add(Color.parseColor("#4ADE80"));

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);
        dataSet.setSliceSpace(3f);

        PieData data = new PieData(dataSet);
        budgetPieChart.setData(data);
        budgetPieChart.getDescription().setEnabled(false);
        budgetPieChart.getLegend().setEnabled(false);
        budgetPieChart.setHoleRadius(60f);
        budgetPieChart.setHoleColor(Color.parseColor("#1E293B"));
        budgetPieChart.setEntryLabelColor(Color.TRANSPARENT);
        budgetPieChart.animateY(1000);
        budgetPieChart.invalidate();
    }

    // ── AI suggestions ─────────────────────────────────────────────────
    private void loadAiSuggestions() {
        tvAiLoading.setVisibility(View.VISIBLE);
        tvAiSuggestion.setVisibility(View.GONE);
        tvAiError.setVisibility(View.GONE);
        btnRefreshAi.setEnabled(false);

        AiSuggestionHelper.getSuggestions(this, new AiSuggestionHelper.OnSuggestionListener() {
            @Override
            public void onSuccess(String suggestion) {
                runOnUiThread(() -> {
                    tvAiLoading.setVisibility(View.GONE);
                    tvAiError.setVisibility(View.GONE);
                    tvAiSuggestion.setVisibility(View.VISIBLE);
                    tvAiSuggestion.setText(suggestion);
                    btnRefreshAi.setEnabled(true);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    tvAiLoading.setVisibility(View.GONE);
                    tvAiSuggestion.setVisibility(View.GONE);
                    tvAiError.setVisibility(View.VISIBLE);
                    btnRefreshAi.setEnabled(true);
                });
            }
        });
    }
}