package com.example.salaryplanner;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Calendar;

public class RegisterActivity extends AppCompatActivity {

    private EditText etFirstName, etLastName, etDOB, etEmail, etPassword, etConfirmPassword;
    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        dbHelper          = new DatabaseHelper(this);
        etFirstName       = findViewById(R.id.etFirstName);
        etLastName        = findViewById(R.id.etLastName);
        etDOB             = findViewById(R.id.etDOB);
        etEmail           = findViewById(R.id.etEmail);
        etPassword        = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        Button btnRegister = findViewById(R.id.btnRegister);
        TextView tvGoLogin = findViewById(R.id.tvGoLogin);

        etDOB.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(this,
                    (view, year, month, day) ->
                            etDOB.setText((month + 1) + "/" + day + "/" + year),
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            ).show();
        });

        btnRegister.setOnClickListener(v -> attemptRegister());
        tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void attemptRegister() {
        String fName    = etFirstName.getText().toString().trim();
        String lName    = etLastName.getText().toString().trim();
        String dob      = etDOB.getText().toString().trim();
        String email    = etEmail.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString();
        String confirm  = etConfirmPassword.getText().toString();

        if (TextUtils.isEmpty(fName) || TextUtils.isEmpty(lName) ||
                TextUtils.isEmpty(dob)   || TextUtils.isEmpty(email) ||
                TextUtils.isEmpty(password) || TextUtils.isEmpty(confirm)) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Enter a valid email address", Toast.LENGTH_SHORT).show();
            return;
        }
        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!password.equals(confirm)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }
        if (dbHelper.isEmailTaken(email)) {
            Toast.makeText(this, "Email already registered. Please log in.", Toast.LENGTH_SHORT).show();
            return;
        }

        long userId = dbHelper.registerUser(fName, lName, dob, email, password);
        if (userId == -1) {
            Toast.makeText(this, "Registration failed. Try again.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Store the logged-in user's ID in SharedPreferences
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        prefs.edit()
                .putLong("loggedInUserId", userId)
                .putBoolean("isLoggedIn",  true)
                .apply();

        Toast.makeText(this, "Account created!", Toast.LENGTH_SHORT).show();
        startActivity(new Intent(this, SalaryActivity.class));
        finish();
    }
}