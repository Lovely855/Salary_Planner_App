package com.example.salaryplanner;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class BudgetActivity extends AppCompatActivity {

    private SeekBar sbNeeds, sbWants, sbSavings;
    private TextView tvNeedsData, tvWantsData, tvSavingsData, tvTotalSalaryDisp, tvTotalAllocDisp;
    private double salaryAmount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        // 1. Initialize UI
        initViews();

        // 2. Load Salary — strip commas before parsing to avoid
        //    NumberFormatException when value was stored as "50,000"
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        String salaryStr = prefs.getString("salaryAmount", "0");
        try {
            salaryAmount = Double.parseDouble(salaryStr.replace(",", "").trim());
        } catch (NumberFormatException e) {
            salaryAmount = 0;
        }

        // Display salary with proper peso formatting
        tvTotalSalaryDisp.setText("₱" + String.format("%,.0f", salaryAmount));

        // 3. Restore previously saved percentages (handles back-navigation)
        sbNeeds.setProgress(prefs.getInt("percentNeeds", 50));
        sbWants.setProgress(prefs.getInt("percentWants", 30));
        sbSavings.setProgress(prefs.getInt("percentSavings", 20));

        // 4. Setup Interactive Listeners
        setupListeners();

        // 5. Initial Calculation
        updateUI();
    }

    private void initViews() {
        sbNeeds           = findViewById(R.id.sbNeeds);
        sbWants           = findViewById(R.id.sbWants);
        sbSavings         = findViewById(R.id.sbSavings);
        tvNeedsData       = findViewById(R.id.tvNeedsData);
        tvWantsData       = findViewById(R.id.tvWantsData);
        tvSavingsData     = findViewById(R.id.tvSavingsData);
        tvTotalSalaryDisp = findViewById(R.id.tvTotalSalaryDisp);
        tvTotalAllocDisp  = findViewById(R.id.tvTotalAllocDisp);
        Button btnStart   = findViewById(R.id.btnStartPlanning);

        btnStart.setOnClickListener(v -> saveBudgetAndNavigate());
    }

    private void saveBudgetAndNavigate() {
        int total = sbNeeds.getProgress() + sbWants.getProgress() + sbSavings.getProgress();

        // FIX: Allow ±1 tolerance to handle slider rounding edge cases
        if (total < 99 || total > 101) {
            Toast.makeText(this, "Allocation must total 100% (currently " + total + "%)", Toast.LENGTH_SHORT).show();
            return;
        }

        // Save all three percentages and mark setup as complete
        // so the user goes straight to Dashboard on future logins
        int needs   = sbNeeds.getProgress();
        int wants   = sbWants.getProgress();
        int savings = sbSavings.getProgress();

        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        prefs.edit()
                .putInt("percentNeeds",        needs)
                .putInt("percentWants",        wants)
                .putInt("percentSavings",      savings)
                .putBoolean("isSetupComplete", true)
                .apply();

// Save to DB so this user's budget is restored on next login
        long userId = prefs.getLong("loggedInUserId", -1);
        if (userId != -1) {
            new DatabaseHelper(this).saveUserSetup(userId, salaryAmount, needs, wants, savings);
        }

        Toast.makeText(this, "Plan Started!", Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(BudgetActivity.this, DashboardActivity.class);
        startActivity(intent);
        finish();
    }

    private void setupListeners() {
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    adjustSliders(seekBar, progress);
                    updateUI();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };

        sbNeeds.setOnSeekBarChangeListener(listener);
        sbWants.setOnSeekBarChangeListener(listener);
        sbSavings.setOnSeekBarChangeListener(listener);
    }

    private void adjustSliders(SeekBar changedBar, int newProgress) {
        int total = sbNeeds.getProgress() + sbWants.getProgress() + sbSavings.getProgress();
        int delta = total - 100;

        if (delta == 0) return;

        SeekBar bar1, bar2;
        if (changedBar == sbNeeds) {
            bar1 = sbWants;  bar2 = sbSavings;
        } else if (changedBar == sbWants) {
            bar1 = sbNeeds;  bar2 = sbSavings;
        } else {
            bar1 = sbNeeds;  bar2 = sbWants;
        }

        if (delta > 0) {
            for (int i = 0; i < delta; i++) {
                if (bar1.getProgress() > bar2.getProgress() && bar1.getProgress() > 0) {
                    bar1.setProgress(bar1.getProgress() - 1);
                } else if (bar2.getProgress() > 0) {
                    bar2.setProgress(bar2.getProgress() - 1);
                } else if (bar1.getProgress() > 0) {
                    bar1.setProgress(bar1.getProgress() - 1);
                }
            }
        } else {
            int absoluteDelta = Math.abs(delta);
            for (int i = 0; i < absoluteDelta; i++) {
                if (bar1.getProgress() < bar2.getProgress()) {
                    bar1.setProgress(bar1.getProgress() + 1);
                } else {
                    bar2.setProgress(bar2.getProgress() + 1);
                }
            }
        }
    }

    private void updateUI() {
        int n = sbNeeds.getProgress();
        int w = sbWants.getProgress();
        int s = sbSavings.getProgress();

        double nAmt = salaryAmount * (n / 100.0);
        double wAmt = salaryAmount * (w / 100.0);
        double sAmt = salaryAmount * (s / 100.0);

        tvNeedsData.setText(n   + "% • ₱" + String.format("%,.0f", nAmt));
        tvWantsData.setText(w   + "% • ₱" + String.format("%,.0f", wAmt));
        tvSavingsData.setText(s + "% • ₱" + String.format("%,.0f", sAmt));

        int total = n + w + s;
        tvTotalAllocDisp.setText(total + "%");

        // Tint the total red if not at 100%, green if correct
        int color = (total >= 99 && total <= 101) ? 0xFF22C55E : 0xFFEF4444;
        tvTotalAllocDisp.setTextColor(color);
    }
}