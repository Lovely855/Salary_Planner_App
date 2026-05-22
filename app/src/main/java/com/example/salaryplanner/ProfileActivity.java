package com.example.salaryplanner;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvDisplayName, tvDisplayEmail;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);

        // ── Bind header views ──────────────────────────────────────────
        tvDisplayName  = findViewById(R.id.tvDisplayName);
        tvDisplayEmail = findViewById(R.id.tvDisplayEmail);

        loadProfileHeader();

        // ── Section: User's Information ───────────────────────────────
        CardView cardUserInfo = findViewById(R.id.cardUserInfo);
        cardUserInfo.setOnClickListener(v -> showEditProfileDialog());

        // ── Section: Privacy & Security ───────────────────────────────
        CardView cardPrivacy = findViewById(R.id.cardPrivacy);
        cardPrivacy.setOnClickListener(v -> showChangePasswordDialog());

        // ── Section: Help Center ──────────────────────────────────────
        CardView cardHelp = findViewById(R.id.cardHelp);
        cardHelp.setOnClickListener(v -> showHelpDialog());

        // ── Section: Logout ───────────────────────────────────────────
        CardView cardLogout = findViewById(R.id.cardLogout);
        cardLogout.setOnClickListener(v -> confirmLogout());

        // ── Bottom Navigation ─────────────────────────────────────────
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_profile);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_profile) return true;

            Intent intent = null;
            if      (id == R.id.home)         intent = new Intent(this, DashboardActivity.class);
            else if (id == R.id.nav_expenses) intent = new Intent(this, ExpensesActivity.class);
            else if (id == R.id.nav_savings)  intent = new Intent(this, SavingsActivity.class);
            else if (id == R.id.nav_reports)  intent = new Intent(this, ReportsActivity.class);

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

    // ── Load header ────────────────────────────────────────────────────
    private void loadProfileHeader() {
        long userId = prefs.getLong("loggedInUserId", -1);
        DatabaseHelper dbHelper = new DatabaseHelper(this);
        android.database.Cursor cursor = dbHelper.getUserById(userId);

        String fName = "", lName = "", email = "";
        if (cursor != null && cursor.moveToFirst()) {
            fName = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_FNAME));
            lName = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_LNAME));
            email = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_EMAIL));
            cursor.close();
        }

        tvDisplayName.setText(fName + " " + lName);
        tvDisplayEmail.setText(email);

        TextView tvInitials = findViewById(R.id.tvInitials);
        String initials = "";
        if (!fName.isEmpty()) initials += fName.charAt(0);
        if (!lName.isEmpty()) initials += lName.charAt(0);
        tvInitials.setText(initials.toUpperCase());
    }

    // ── Edit Profile Dialog ────────────────────────────────────────────
    private void showEditProfileDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_profile, null);

        EditText etFirst = dialogView.findViewById(R.id.etEditFirstName);
        EditText etLast  = dialogView.findViewById(R.id.etEditLastName);
        EditText etDob   = dialogView.findViewById(R.id.etEditDOB);
        EditText etEmail = dialogView.findViewById(R.id.etEditEmail);

        long userId = prefs.getLong("loggedInUserId", -1);
        DatabaseHelper dbHelper = new DatabaseHelper(this);
        android.database.Cursor cursor = dbHelper.getUserById(userId);

        if (cursor != null && cursor.moveToFirst()) {
            etFirst.setText(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_FNAME)));
            etLast.setText(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_LNAME)));
            etDob.setText(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_DOB)));
            etEmail.setText(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_EMAIL)));
            cursor.close();
        }

        new AlertDialog.Builder(this, R.style.DarkDialogTheme)
                .setTitle("Edit Profile")
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    String fName = etFirst.getText().toString().trim();
                    String lName = etLast.getText().toString().trim();
                    String dob   = etDob.getText().toString().trim();
                    String email = etEmail.getText().toString().trim().toLowerCase();

                    if (TextUtils.isEmpty(fName) || TextUtils.isEmpty(lName)
                            || TextUtils.isEmpty(dob) || TextUtils.isEmpty(email)) {
                        Toast.makeText(this, "All fields are required", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        Toast.makeText(this, "Enter a valid email", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Save to DB instead of SharedPreferences
                    android.content.ContentValues values = new android.content.ContentValues();
                    values.put(DatabaseHelper.COL_USER_FNAME, fName);
                    values.put(DatabaseHelper.COL_USER_LNAME, lName);
                    values.put(DatabaseHelper.COL_USER_DOB,   dob);
                    values.put(DatabaseHelper.COL_USER_EMAIL, email);
                    dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, values,
                            DatabaseHelper.COL_USER_ID + "=?",
                            new String[]{String.valueOf(userId)});

                    loadProfileHeader();
                    Toast.makeText(this, "Profile updated!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Change Password Dialog ─────────────────────────────────────────
    private void showChangePasswordDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_change_password, null);

        EditText etCurrent = dialogView.findViewById(R.id.etCurrentPassword);
        EditText etNew     = dialogView.findViewById(R.id.etNewPassword);
        EditText etConfirm = dialogView.findViewById(R.id.etConfirmNewPassword);

        long userId = prefs.getLong("loggedInUserId", -1);
        DatabaseHelper dbHelper = new DatabaseHelper(this);

        new AlertDialog.Builder(this, R.style.DarkDialogTheme)
                .setTitle("Change Password")
                .setView(dialogView)
                .setPositiveButton("Update", (dialog, which) -> {
                    String current = etCurrent.getText().toString();
                    String newPass = etNew.getText().toString();
                    String confirm = etConfirm.getText().toString();

                    // Get current password from DB
                    android.database.Cursor c = dbHelper.getUserById(userId);
                    String savedPass = "";
                    if (c != null && c.moveToFirst()) {
                        savedPass = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_USER_PASS));
                        c.close();
                    }

                    if (!current.equals(savedPass)) {
                        Toast.makeText(this, "Current password is incorrect", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (newPass.length() < 6) {
                        Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!newPass.equals(confirm)) {
                        Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Save new password to DB
                    android.content.ContentValues values = new android.content.ContentValues();
                    values.put(DatabaseHelper.COL_USER_PASS, newPass);
                    dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, values,
                            DatabaseHelper.COL_USER_ID + "=?",
                            new String[]{String.valueOf(userId)});

                    Toast.makeText(this, "Password updated!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Help Center Dialog ─────────────────────────────────────────────
    private void showHelpDialog() {
        String[] questions = {
                "How do I set my salary?",
                "How do I allocate my budget?",
                "How do I add bills and expenses?",
                "How do I track savings goals?",
                "How do I view spending reports?",
                "💡 Budget tip",
                "📧 Support"
        };

        String[] answers = {
                "Go to the Salary screen from your profile or first-time setup. Enter your monthly or semi-monthly salary and tap Continue.",
                "Use the Needs / Wants / Savings sliders in the Budget screen. Make sure they total 100% before tapping Start Planning.",
                "Go to the Expenses tab and tap the + button. Fill in the bill name, amount, category, and due date.",
                "Go to the Savings tab and tap Add Goal. Set a target amount, monthly contribution, and deadline.",
                "Go to the Reports tab to see your spending breakdown by category, budget vs actual charts, and export a PDF report.",
                "Keep your Needs under 50% of your salary for a healthy and balanced budget.",
                "salaryplanner@support.com"
        };

        boolean[] expanded = new boolean[questions.length];

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        container.setPadding(8, 8, 8, 8);

        for (int i = 0; i < questions.length; i++) {
            final int index = i;

            // Question row
            android.widget.LinearLayout row = new android.widget.LinearLayout(this);
            row.setOrientation(android.widget.LinearLayout.VERTICAL);
            row.setBackground(createRippleBackground());
            row.setPadding(16, 20, 16, 20);

            // Divider (skip first)
            if (i > 0) {
                android.view.View divider = new android.view.View(this);
                divider.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1));
                divider.setBackgroundColor(android.graphics.Color.parseColor("#2D3748"));
                container.addView(divider);
            }

            // Question text + arrow
            android.widget.LinearLayout questionRow = new android.widget.LinearLayout(this);
            questionRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);

            android.widget.TextView tvQ = new android.widget.TextView(this);
            tvQ.setText(questions[i]);
            tvQ.setTextColor(android.graphics.Color.WHITE);
            tvQ.setTextSize(14f);
            tvQ.setTypeface(null, android.graphics.Typeface.BOLD);
            android.widget.LinearLayout.LayoutParams qParams =
                    new android.widget.LinearLayout.LayoutParams(
                            0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tvQ.setLayoutParams(qParams);

            android.widget.TextView tvArrow = new android.widget.TextView(this);
            tvArrow.setText("▼");
            tvArrow.setTextColor(android.graphics.Color.parseColor("#22C55E"));
            tvArrow.setTextSize(12f);
            tvArrow.setPadding(8, 0, 0, 0);

            questionRow.addView(tvQ);
            questionRow.addView(tvArrow);

            // Answer text (hidden by default)
            android.widget.TextView tvA = new android.widget.TextView(this);
            tvA.setText(answers[i]);
            tvA.setTextColor(android.graphics.Color.parseColor("#94A3B8"));
            tvA.setTextSize(13f);
            tvA.setPadding(0, 10, 0, 0);
            tvA.setVisibility(android.view.View.GONE);

            row.addView(questionRow);
            row.addView(tvA);

            // Toggle on tap
            row.setOnClickListener(v -> {
                expanded[index] = !expanded[index];
                tvA.setVisibility(expanded[index]
                        ? android.view.View.VISIBLE
                        : android.view.View.GONE);
                tvArrow.setText(expanded[index] ? "▲" : "▼");
            });

            container.addView(row);
        }

        // Wrap in ScrollView
        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        scrollView.addView(container);

        new AlertDialog.Builder(this, R.style.DarkDialogTheme)
                .setTitle("Help Center")
                .setView(scrollView)
                .setPositiveButton("Got it", null)
                .show();
    }

    private android.graphics.drawable.Drawable createRippleBackground() {
        android.graphics.drawable.ColorDrawable color =
                new android.graphics.drawable.ColorDrawable(
                        android.graphics.Color.TRANSPARENT);
        return color;
    }

    // ── Logout ─────────────────────────────────────────────────────────
    private void confirmLogout() {
        // Custom dialog view
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setGravity(android.view.Gravity.CENTER);
        layout.setPadding(48, 40, 48, 24);
        layout.setBackgroundColor(android.graphics.Color.parseColor("#1E293B"));

        // Icon
        android.widget.TextView tvIcon = new android.widget.TextView(this);
        tvIcon.setText("👋");
        tvIcon.setTextSize(48f);
        tvIcon.setGravity(android.view.Gravity.CENTER);
        tvIcon.setPadding(0, 0, 0, 16);

        // Title
        android.widget.TextView tvTitle = new android.widget.TextView(this);
        tvTitle.setText("Logging Out?");
        tvTitle.setTextColor(android.graphics.Color.WHITE);
        tvTitle.setTextSize(20f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setGravity(android.view.Gravity.CENTER);
        tvTitle.setPadding(0, 0, 0, 10);

        // Message
        android.widget.TextView tvMsg = new android.widget.TextView(this);
        tvMsg.setText("Your data is safely saved.\nYou can log back in anytime.");
        tvMsg.setTextColor(android.graphics.Color.parseColor("#94A3B8"));
        tvMsg.setTextSize(13f);
        tvMsg.setGravity(android.view.Gravity.CENTER);
        tvMsg.setPadding(0, 0, 0, 32);

        // Divider
        android.view.View divider = new android.view.View(this);
        divider.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1));
        divider.setBackgroundColor(android.graphics.Color.parseColor("#2D3748"));

        // Button row
        android.widget.LinearLayout btnRow = new android.widget.LinearLayout(this);
        btnRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        btnRow.setWeightSum(2f);
        btnRow.setPadding(0, 16, 0, 0);

        // Cancel button
        android.widget.Button btnCancel = new android.widget.Button(this);
        android.widget.LinearLayout.LayoutParams cancelParams =
                new android.widget.LinearLayout.LayoutParams(0,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.setMarginEnd(8);
        btnCancel.setLayoutParams(cancelParams);
        btnCancel.setText("Stay");
        btnCancel.setTextColor(android.graphics.Color.parseColor("#94A3B8"));
        btnCancel.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                android.graphics.Color.parseColor("#2D3748")));
        btnCancel.setTextSize(14f);
        btnCancel.setPadding(0, 12, 0, 12);

        // Logout button
        android.widget.Button btnLogout = new android.widget.Button(this);
        android.widget.LinearLayout.LayoutParams logoutParams =
                new android.widget.LinearLayout.LayoutParams(0,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnLogout.setLayoutParams(logoutParams);
        btnLogout.setText("Log Out");
        btnLogout.setTextColor(android.graphics.Color.WHITE);
        btnLogout.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                android.graphics.Color.parseColor("#EF4444")));
        btnLogout.setTextSize(14f);
        btnLogout.setTypeface(null, android.graphics.Typeface.BOLD);
        btnLogout.setPadding(0, 12, 0, 12);

        btnRow.addView(btnCancel);
        btnRow.addView(btnLogout);

        layout.addView(tvIcon);
        layout.addView(tvTitle);
        layout.addView(tvMsg);
        layout.addView(divider);
        layout.addView(btnRow);

        // Build dialog
        androidx.appcompat.app.AlertDialog dialog = new AlertDialog.Builder(this, R.style.DarkDialogTheme)
                .setView(layout)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnLogout.setOnClickListener(v -> {
            dialog.dismiss();
            // Only clear session flags — all real data lives in DB
            prefs.edit()
                    .putBoolean("isLoggedIn", false)
                    .remove("loggedInUserId")
                    .remove("salaryAmount")
                    .remove("percentNeeds")
                    .remove("percentWants")
                    .remove("percentSavings")
                    .apply();

            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        dialog.show();
    }
}