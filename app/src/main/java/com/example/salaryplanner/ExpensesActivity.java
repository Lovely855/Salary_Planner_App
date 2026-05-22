package com.example.salaryplanner;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.util.ArrayList;
import java.util.List;

public class ExpensesActivity extends AppCompatActivity {

    private RecyclerView rvExpenses;
    private ExpenseAdapter adapter;
    private List<Expense> expenseList;

    private ProgressBar pbNeeds, pbWants;
    private TextView tvNeedsStatus, tvWantsStatus;
    private BottomNavigationView bottomNav;

    private DatabaseHelper dbHelper;

    private final ActivityResultLauncher<Intent> addBillLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Intent data     = result.getData();
                    String name     = data.getStringExtra("bill_name");
                    double amount   = data.getDoubleExtra("bill_amount", 0.0);
                    String date     = data.getStringExtra("bill_date");
                    String category = data.getStringExtra("bill_category");
                    long id         = data.getLongExtra("bill_id", -1);

                    Expense newExpense = new Expense(name, (int) amount, date, category);
                    newExpense.setId(id);
                    newExpense.setPaid(false);

                    expenseList.add(0, newExpense);
                    adapter.notifyItemInserted(0);
                    rvExpenses.scrollToPosition(0);
                    updateProgress();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expenses);

        dbHelper = new DatabaseHelper(this);
        initViews();
        setupRecyclerView();
        setupNavigation();

        findViewById(R.id.btnAddBill).setOnClickListener(v -> {
            Intent intent = new Intent(this, AddBillActivity.class);
            addBillLauncher.launch(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) reloadFromDatabase();
    }

    private void initViews() {
        rvExpenses    = findViewById(R.id.rvExpenses);
        pbNeeds       = findViewById(R.id.pbNeeds);
        pbWants       = findViewById(R.id.pbWants);
        tvNeedsStatus = findViewById(R.id.tvNeedsStatus);
        tvWantsStatus = findViewById(R.id.tvWantsStatus);
        bottomNav     = findViewById(R.id.bottomNav);
    }

    private void setupRecyclerView() {
        expenseList = new ArrayList<>();
        loadBillsFromDatabase();

        adapter = new ExpenseAdapter(expenseList, this);
        rvExpenses.setLayoutManager(new LinearLayoutManager(this));
        rvExpenses.setAdapter(adapter);

        adapter.setOnExpenseActionListener(new ExpenseAdapter.OnExpenseActionListener() {
            @Override
            public void onMarkPaid(Expense expense, int position) {
                dbHelper.updatePaidStatus(expense.getId(), true);
                expense.setPaid(true);
                adapter.notifyItemChanged(position);
                updateProgress();
            }

            @Override
            public void onEdit(Expense expense, int position) {
                Intent intent = new Intent(ExpensesActivity.this, AddBillActivity.class);
                intent.putExtra("edit_mode",     true);
                intent.putExtra("bill_id",       expense.getId());
                intent.putExtra("bill_name",     expense.getName());
                intent.putExtra("bill_amount",   (double) expense.getAmount());
                intent.putExtra("bill_date",     expense.getDate());
                intent.putExtra("bill_category", expense.getCategory());
                addBillLauncher.launch(intent);
            }

            @Override
            public void onDelete(Expense expense, int position) {
                dbHelper.deleteBill(expense.getId());
                expenseList.remove(position);
                adapter.notifyItemRemoved(position);
                adapter.notifyItemRangeChanged(position, expenseList.size());
                updateProgress();
                Toast.makeText(ExpensesActivity.this, "Bill deleted", Toast.LENGTH_SHORT).show();
            }
        });

        updateProgress();
    }

    private void loadBillsFromDatabase() {
        expenseList.clear();
        long userId = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getLong("loggedInUserId", -1);
        Cursor cursor = dbHelper.getAllBills(userId);
        if (cursor != null) {
            while (cursor.moveToNext()) {
                long   id       = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_ID));
                String name     = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_NAME));
                int    amount   = (int) cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_AMOUNT));
                String date     = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_DATE));
                String category = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_CATEGORY));
                int    isPaid   = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_IS_PAID));

                Expense expense = new Expense(name, amount, date, category);
                expense.setId(id);
                expense.setPaid(isPaid == 1);
                expenseList.add(expense);
            }
            cursor.close();
        }
    }

    private void reloadFromDatabase() {
        loadBillsFromDatabase();
        adapter.notifyDataSetChanged();
        updateProgress();
    }

    public void updateProgress() {
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        String salaryStr = prefs.getString("salaryAmount", "0");
        double salary    = Double.parseDouble(salaryStr.replace(",", ""));

        int percentNeeds = prefs.getInt("percentNeeds", 50);
        int percentWants = prefs.getInt("percentWants", 30);

        double totalNeedsBudget = salary * (percentNeeds / 100.0);
        double totalWantsBudget = salary * (percentWants / 100.0);

        long userId = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getLong("loggedInUserId", -1);
        double paidNeeds = dbHelper.getPaidTotalByCategory(userId, "Needs");
        double paidWants = dbHelper.getPaidTotalByCategory(userId, "Wants");

        int needsProgress = (totalNeedsBudget > 0)
                ? (int) Math.min((paidNeeds / totalNeedsBudget) * 100, 100) : 0;
        pbNeeds.setProgress(needsProgress);
        tvNeedsStatus.setText("₱" + String.format("%,.0f", paidNeeds)
                + " / ₱" + String.format("%,.0f", totalNeedsBudget));

        int wantsProgress = (totalWantsBudget > 0)
                ? (int) Math.min((paidWants / totalWantsBudget) * 100, 100) : 0;
        pbWants.setProgress(wantsProgress);
        tvWantsStatus.setText("₱" + String.format("%,.0f", paidWants)
                + " / ₱" + String.format("%,.0f", totalWantsBudget));
    }

    private void setupNavigation() {
        bottomNav.setSelectedItemId(R.id.nav_expenses);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_expenses) return true;

            Intent intent = null;
            if (id == R.id.home)              intent = new Intent(this, DashboardActivity.class);
            else if (id == R.id.nav_savings)  intent = new Intent(this, SavingsActivity.class);
            else if (id == R.id.nav_reports)  intent = new Intent(this, ReportsActivity.class);
            else if (id == R.id.nav_profile)  intent = new Intent(this, ProfileActivity.class); // 👈 add this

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