package com.example.salaryplanner;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        if (prefs.getBoolean("isLoggedIn", false)) {
            startActivity(new Intent(this, DashboardActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_login);
        dbHelper   = new DatabaseHelper(this);
        etEmail    = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        Button btnLogin       = findViewById(R.id.btnLogin);
        TextView tvGoRegister = findViewById(R.id.tvGoRegister);

        btnLogin.setOnClickListener(v -> attemptLogin());
        tvGoRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });
    }

    private void attemptLogin() {
        String email    = etEmail.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, "Please enter email and password", Toast.LENGTH_SHORT).show();
            return;
        }

        Cursor cursor = dbHelper.loginUser(email, password);
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            Toast.makeText(this, "Incorrect email or password", Toast.LENGTH_SHORT).show();
            return;
        }

        // Pull user data from DB
        long    userId          = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_ID));
        String  firstName       = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_FNAME));
        double  salary          = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_SALARY));
        int     needs           = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_NEEDS));
        int     wants           = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_WANTS));
        int     savings         = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_SAVINGS));
        boolean isSetupComplete = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_SETUP)) == 1;
        cursor.close();

        // Store session + restore this user's salary/budget into SharedPreferences
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        prefs.edit()
                .putLong("loggedInUserId",   userId)
                .putBoolean("isLoggedIn",    true)
                .putString("salaryAmount",   String.valueOf(salary))
                .putInt("percentNeeds",      needs)
                .putInt("percentWants",      wants)
                .putInt("percentSavings",    savings)
                .apply();

        Toast.makeText(this, "Welcome back, " + firstName + "!", Toast.LENGTH_SHORT).show();

        Intent intent = isSetupComplete
                ? new Intent(this, DashboardActivity.class)
                : new Intent(this, SalaryActivity.class);
        startActivity(intent);
        finish();
    }
}