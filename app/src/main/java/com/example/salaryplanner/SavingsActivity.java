package com.example.salaryplanner;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.ArrayList;
import java.util.List;

public class SavingsActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private LinearLayout goalsContainer;
    private TextView tvTotalSaved, tvRemainingToGoal;
    private ProgressBar mainProgressBar;
    private List<SavingsGoal> goalList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_savings);

        dbHelper        = new DatabaseHelper(this);
        goalsContainer  = findViewById(R.id.goalsContainer);
        tvTotalSaved    = findViewById(R.id.tvTotalSaved);
        tvRemainingToGoal = findViewById(R.id.tvRemainingToGoal);
        mainProgressBar = findViewById(R.id.mainProgressBar);

        // FAB — Add new goal
        FloatingActionButton fabAdd = findViewById(R.id.fabAddGoal);
        fabAdd.setOnClickListener(v -> openAddGoalDialog());

        setupNavigation();
        loadGoals();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadGoals();
    }

    // ----------------------------------------------------------------
    // Load all goals from DB and render them
    // ----------------------------------------------------------------
    private void loadGoals() {
        goalList.clear();
        long userId = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getLong("loggedInUserId", -1);
        Cursor cursor = dbHelper.getAllSavingsGoals(userId);
        if (cursor != null) {
            while (cursor.moveToNext()) {
                long   id      = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_GOAL_ID));
                String name    = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_GOAL_NAME));
                double target  = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_GOAL_TARGET));
                double saved   = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_GOAL_SAVED));
                double monthly = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_GOAL_MONTHLY));
                String deadline= cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_GOAL_DEADLINE));
                goalList.add(new SavingsGoal(id, name, target, saved, monthly, deadline));
            }
            cursor.close();
        }
        updateHeader();
        renderGoalCards();
    }

    // ----------------------------------------------------------------
    // Update the header totals
    // ----------------------------------------------------------------
    private void updateHeader() {
        long userId = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getLong("loggedInUserId", -1);
        double totalSaved  = dbHelper.getTotalSaved(userId);
        double totalTarget = dbHelper.getTotalTarget(userId);
        double remaining   = totalTarget - totalSaved;

        tvTotalSaved.setText("₱" + String.format("%,.0f", totalSaved));
        tvRemainingToGoal.setText("₱" + String.format("%,.0f", remaining)
                + " to reach ₱" + String.format("%,.0f", totalTarget));

        int progress = totalTarget > 0
                ? (int) Math.min((totalSaved / totalTarget) * 100, 100) : 0;
        mainProgressBar.setProgress(progress);
    }

    // ----------------------------------------------------------------
    // Inflate a card for each goal dynamically
    // ----------------------------------------------------------------
    private void renderGoalCards() {
        goalsContainer.removeAllViews();

        if (goalList.isEmpty()) {
            View empty = LayoutInflater.from(this)
                    .inflate(R.layout.item_empty_savings, goalsContainer, false);
            goalsContainer.addView(empty);
            return;
        }

        for (SavingsGoal goal : goalList) {
            View card = LayoutInflater.from(this)
                    .inflate(R.layout.item_goal_card, goalsContainer, false);
            bindGoalCard(card, goal);
            goalsContainer.addView(card);
        }
    }

    // ----------------------------------------------------------------
    // Bind data to a goal card view
    // ----------------------------------------------------------------
    private void bindGoalCard(View card, SavingsGoal goal) {
        TextView  tvTitle    = card.findViewById(R.id.tvGoalTitle);
        TextView  tvDate     = card.findViewById(R.id.tvTargetDate);
        TextView  tvSaved    = card.findViewById(R.id.tvSavedAmt);
        TextView  tvTarget   = card.findViewById(R.id.tvTargetAmt);
        TextView  tvMonthly  = card.findViewById(R.id.tvMonthlyAmt);
        TextView  tvPercent  = card.findViewById(R.id.tvProgressPercent);
        TextView  tvEstComp  = card.findViewById(R.id.tvEstCompletion);
        ProgressBar pb       = card.findViewById(R.id.goalProgressBar);
        ImageButton btnEdit  = card.findViewById(R.id.btnEditGoal);
        ImageButton btnDelete= card.findViewById(R.id.btnDeleteGoal);

        tvTitle.setText(goal.name);
        tvDate.setText("Target: " + formatDeadline(goal.deadline));
        tvSaved.setText("₱" + String.format("%,.0f", goal.saved));
        tvTarget.setText("₱" + String.format("%,.0f", goal.target));
        tvMonthly.setText("₱" + String.format("%,.0f", goal.monthly));

        int progress = goal.target > 0
                ? (int) Math.min((goal.saved / goal.target) * 100, 100) : 0;
        pb.setProgress(progress);
        tvPercent.setText(progress + "%");

        // Estimated completion
        double remaining = goal.target - goal.saved;
        if (remaining <= 0) {
            tvEstComp.setText("✅ Completed!");
            tvEstComp.setTextColor(getColor(android.R.color.holo_green_light));
        } else if (goal.monthly > 0) {
            int months = (int) Math.ceil(remaining / goal.monthly);
            tvEstComp.setText(months + " month" + (months == 1 ? "" : "s"));
        } else {
            tvEstComp.setText("—");
        }

        // Edit
        btnEdit.setOnClickListener(v ->
                new AddSavingsGoalDialog(this, dbHelper, this::loadGoals, goal).show());

        // Delete
        btnDelete.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Delete Goal")
                        .setMessage("Delete \"" + goal.name + "\"?")
                        .setPositiveButton("Delete", (d, w) -> {
                            dbHelper.deleteSavingsGoal(goal.id);
                            loadGoals();
                            Toast.makeText(this, "Goal deleted", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());
    }

    // ----------------------------------------------------------------
    // Open Add Goal dialog
    // ----------------------------------------------------------------
    private void openAddGoalDialog() {
        new AddSavingsGoalDialog(this, dbHelper, this::loadGoals).show();
    }

    // ----------------------------------------------------------------
    // Format "2026-12" → "Dec 2026"
    // ----------------------------------------------------------------
    private String formatDeadline(String yyyyMM) {
        try {
            String[] parts = yyyyMM.split("-");
            int month = Integer.parseInt(parts[1]);
            int year  = Integer.parseInt(parts[0]);
            String[] months = {"Jan","Feb","Mar","Apr","May","Jun",
                    "Jul","Aug","Sep","Oct","Nov","Dec"};
            return months[month - 1] + " " + year;
        } catch (Exception e) {
            return yyyyMM;
        }
    }

    private void setupNavigation() {
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_savings);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_savings) return true;
            Intent intent = null;
            if (id == R.id.home)             intent = new Intent(this, DashboardActivity.class);
            else if (id == R.id.nav_expenses) intent = new Intent(this, ExpensesActivity.class);
            else if (id == R.id.nav_reports)  intent = new Intent(this, ReportsActivity.class);
            else if (id == R.id.nav_profile)  intent = new Intent(this, ProfileActivity.class);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }
}