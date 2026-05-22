package com.example.salaryplanner;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Calendar;

public class AddSavingsGoalDialog extends Dialog {

    public interface OnGoalSavedListener {
        void onGoalSaved();
    }

    private final DatabaseHelper dbHelper;
    private final OnGoalSavedListener listener;
    private final SavingsGoal editGoal; // null = add mode, non-null = edit mode

    private String selectedDeadline = "";

    // Add mode
    public AddSavingsGoalDialog(Context context, DatabaseHelper dbHelper,
                                OnGoalSavedListener listener) {
        super(context);
        this.dbHelper  = dbHelper;
        this.listener  = listener;
        this.editGoal  = null;
    }

    // Edit mode
    public AddSavingsGoalDialog(Context context, DatabaseHelper dbHelper,
                                OnGoalSavedListener listener, SavingsGoal goal) {
        super(context);
        this.dbHelper  = dbHelper;
        this.listener  = listener;
        this.editGoal  = goal;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        View view = LayoutInflater.from(getContext())
                .inflate(R.layout.dialog_add_savings_goal, null);
        setContentView(view);

        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().setLayout(
                    (int) (getContext().getResources().getDisplayMetrics().widthPixels * 0.92),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView  tvTitle    = view.findViewById(R.id.tvDialogTitle);
        EditText  etName     = view.findViewById(R.id.etGoalName);
        EditText  etTarget   = view.findViewById(R.id.etTargetAmount);
        EditText  etSaved    = view.findViewById(R.id.etSavedAmount);
        EditText  etMonthly  = view.findViewById(R.id.etMonthlyContribution);
        TextView  tvDeadline = view.findViewById(R.id.tvDeadlinePicker);
        Button    btnSave    = view.findViewById(R.id.btnSaveGoal);
        Button    btnCancel  = view.findViewById(R.id.btnCancelGoal);

        // Pre-fill if editing
        if (editGoal != null) {
            tvTitle.setText("Edit Goal");
            etName.setText(editGoal.name);
            etTarget.setText(String.valueOf((int) editGoal.target));
            etSaved.setText(String.valueOf((int) editGoal.saved));
            etMonthly.setText(String.valueOf((int) editGoal.monthly));
            tvDeadline.setText(editGoal.deadline);
            selectedDeadline = editGoal.deadline;
        }

        // Deadline picker
        tvDeadline.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(getContext(), (datePicker, year, month, day) -> {
                selectedDeadline = String.format("%04d-%02d", year, month + 1);
                tvDeadline.setText(selectedDeadline);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), 1).show();
        });

        btnCancel.setOnClickListener(v -> dismiss());

        btnSave.setOnClickListener(v -> {
            String name  = etName.getText().toString().trim();
            String tStr  = etTarget.getText().toString().trim();
            String sStr  = etSaved.getText().toString().trim();
            String mStr  = etMonthly.getText().toString().trim();

            if (name.isEmpty() || tStr.isEmpty() || mStr.isEmpty() || selectedDeadline.isEmpty()) {
                Toast.makeText(getContext(), "Please fill in all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            double target  = Double.parseDouble(tStr);
            double saved   = sStr.isEmpty() ? 0 : Double.parseDouble(sStr);
            double monthly = Double.parseDouble(mStr);

            if (editGoal == null) {
                // FIX 1: Use the same SharedPreferences file as SavingsActivity
                long userId = getContext()
                        .getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
                        .getLong("loggedInUserId", -1);

                if (userId == -1) {
                    Toast.makeText(getContext(), "User not found. Please log in again.", Toast.LENGTH_SHORT).show();
                    return;
                }

                // FIX 2: Actually insert the goal into the database
                long result = dbHelper.addSavingsGoal(userId, name, target, saved, monthly, selectedDeadline);
                if (result == -1) {
                    Toast.makeText(getContext(), "Failed to save goal", Toast.LENGTH_SHORT).show();
                    return;
                }
            } else {
                // Edit mode — update existing goal
                dbHelper.updateSavingsGoal(editGoal.id, name, target, saved, monthly, selectedDeadline);
            }

            listener.onGoalSaved();
            dismiss();
        });
    }
}