package com.example.salaryplanner;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Calendar;

public class WelcomeActivity extends AppCompatActivity {

    private EditText etFirstName, etLastName, etDOB;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);

        etFirstName = findViewById(R.id.etFirstName);
        etLastName = findViewById(R.id.etLastName);
        etDOB = findViewById(R.id.etDOB);
        Button btnContinue = findViewById(R.id.btnContinue);

        // 1. DATE PICKER LOGIC
        etDOB.setOnClickListener(v -> {
            Calendar calendar = Calendar.getInstance();
            int year = calendar.get(Calendar.YEAR);
            int month = calendar.get(Calendar.MONTH);
            int day = calendar.get(Calendar.DAY_OF_MONTH);

            DatePickerDialog datePicker = new DatePickerDialog(WelcomeActivity.this,
                    (view, year1, monthOfYear, dayOfMonth) -> {
                        String dateStr = (monthOfYear + 1) + "/" + dayOfMonth + "/" + year1;
                        etDOB.setText(dateStr);
                    }, year, month, day);
            datePicker.show();
        });

        // 2. CONTINUE BUTTON LOGIC
        btnContinue.setOnClickListener(v -> {
            String fName = etFirstName.getText().toString().trim();
            String lName = etLastName.getText().toString().trim();
            String dob = etDOB.getText().toString().trim();

            if (fName.isEmpty() || lName.isEmpty() || dob.isEmpty()) {
                Toast.makeText(this, "Please complete all fields", Toast.LENGTH_SHORT).show();
            } else {
                saveDataAndMoveOn(fName, lName, dob);
            }
        });
    }

    private void saveDataAndMoveOn(String fName, String lName, String dob) {
        // Save to local memory (SharedPreferences)
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("firstName", fName);
        editor.putString("lastName", lName);
        editor.putString("dob", dob);
        editor.putBoolean("isSetupComplete", true);
        editor.apply();

        Toast.makeText(this, "Profile Saved!", Toast.LENGTH_SHORT).show();

        // FIXED NAVIGATION: Move to SalaryActivity instead of DashboardActivity
        Intent intent = new Intent(WelcomeActivity.this, SalaryActivity.class);
        startActivity(intent);

        // finish() prevents the user from coming back to this setup screen
        // if they press the back button from the Salary screen.
        finish();
    }
}