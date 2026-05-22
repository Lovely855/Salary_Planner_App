package com.example.salaryplanner;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class SalaryActivity extends AppCompatActivity {

    private Button btnMonthly, btnSemiMonthly;
    private EditText etSalaryAmount;
    private TextView tvSalarySub;
    private boolean isSemiMonthly = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_salary);

        // Initialize UI
        btnMonthly      = findViewById(R.id.btnMonthly);
        btnSemiMonthly  = findViewById(R.id.btnSemiMonthly);
        etSalaryAmount  = findViewById(R.id.etSalaryAmount);
        tvSalarySub     = findViewById(R.id.tvSalarySub);
        Button btnContinue = findViewById(R.id.btnContinueSalary);

        // Toggle Click Listeners
        btnMonthly.setOnClickListener(v -> updateToggleState(false));
        btnSemiMonthly.setOnClickListener(v -> updateToggleState(true));

        btnContinue.setOnClickListener(v -> {
            // FIX: Strip commas before parsing so "50,000" doesn't crash
            String rawInput = etSalaryAmount.getText().toString().trim();
            String cleanedInput = rawInput.replace(",", ""); // e.g. "50,000" → "50000"

            if (cleanedInput.isEmpty()) {
                Toast.makeText(this, "Please enter your salary", Toast.LENGTH_SHORT).show();
                return;
            }

            double salaryValue;
            try {
                salaryValue = Double.parseDouble(cleanedInput);
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Please enter a valid salary amount", Toast.LENGTH_SHORT).show();
                return;
            }

            if (salaryValue <= 0) {
                Toast.makeText(this, "Salary must be greater than zero", Toast.LENGTH_SHORT).show();
                return;
            }

            // FIX: Always save the cleaned numeric string (no commas) so every
            // other Activity can safely call Double.parseDouble() on it.
            SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
            prefs.edit()
                    .putString("salaryAmount", cleanedInput)
                    .putBoolean("isSemiMonthly", isSemiMonthly)
                    .putInt("percentNeeds",   50)
                    .putInt("percentWants",   30)
                    .putInt("percentSavings", 20)
                    .apply();

// Also save salary to DB so it's tied to this user account
            long userId = prefs.getLong("loggedInUserId", -1);
            if (userId != -1) {
                new DatabaseHelper(this).updateUserSalary(userId, salaryValue);
            }

            Intent intent = new Intent(SalaryActivity.this, BudgetActivity.class);
            startActivity(intent);
            finish();
        });
    }

    private void updateToggleState(boolean semi) {
        isSemiMonthly = semi;
        if (isSemiMonthly) {
            btnSemiMonthly.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.green_main));
            btnSemiMonthly.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnMonthly.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.dark_grey));
            btnMonthly.setTextColor(ContextCompat.getColor(this, R.color.grey_text));
            tvSalarySub.setText("Enter your semi-monthly salary");
        } else {
            btnMonthly.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.green_main));
            btnMonthly.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnSemiMonthly.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.dark_grey));
            btnSemiMonthly.setTextColor(ContextCompat.getColor(this, R.color.grey_text));
            tvSalarySub.setText("Enter your monthly salary");
        }
    }
}