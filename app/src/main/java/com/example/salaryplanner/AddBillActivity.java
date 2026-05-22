package com.example.salaryplanner;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Calendar;

public class AddBillActivity extends AppCompatActivity {

    private EditText etBillName, etAmount, etDate;
    private Spinner  spinnerCategory;

    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        setContentView(R.layout.activity_add_bill);

        dbHelper = new DatabaseHelper(this);

        // ── Bind views ─────────────────────────────────────────────────
        etBillName      = findViewById(R.id.etBillName);
        etAmount        = findViewById(R.id.etAmount);
        etDate = findViewById(R.id.etDOB);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        Button btnCancel     = findViewById(R.id.btnCancel);
        Button btnSubmit     = findViewById(R.id.btnAddBillSubmit);

        // ── Category spinner ───────────────────────────────────────────
        String[] categories = {"Needs", "Wants", "Savings"};
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                this, R.layout.spinner_item, categories);
        catAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinnerCategory.setAdapter(catAdapter);

        // ── Date picker ────────────────────────────────────────────────
        etDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    android.R.style.Theme_DeviceDefault_Dialog,
                    (view, year, month, day) ->
                            etDate.setText(String.format("%04d-%02d-%02d", year, month + 1, day)),
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            );
            dialog.getWindow().setType(
                    android.view.WindowManager.LayoutParams.TYPE_APPLICATION);
            dialog.show();
        });

        // ── Close / Cancel ─────────────────────────────────────────────
        if (btnCancel != null) btnCancel.setOnClickListener(v -> finish());

        // ── Submit ─────────────────────────────────────────────────────
        if (btnSubmit != null) btnSubmit.setOnClickListener(v -> {
            String name  = etBillName.getText().toString().trim();
            String amtStr = etAmount.getText().toString().trim();
            String date  = etDate.getText().toString().trim();
            String category = spinnerCategory.getSelectedItem().toString();

            if (name.isEmpty()) {
                etBillName.setError("Enter a bill name");
                return;
            }
            if (amtStr.isEmpty()) {
                etAmount.setError("Enter an amount");
                return;
            }
            if (date.isEmpty()) {
                etDate.setError("Select a due date");
                return;
            }

            double amount = Double.parseDouble(amtStr);

            long userId = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                    .getLong("loggedInUserId", -1);

            // addBill(userId, name, amount, category, date, reminderDays)
            long rowId = dbHelper.addBill(userId, name, amount, category, date);
            if (rowId != -1) {
                Toast.makeText(this, "Bill added!", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            } else {
                Toast.makeText(this, "Failed to add bill.", Toast.LENGTH_SHORT).show();
            }
        });
    }
}