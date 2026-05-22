package com.example.salaryplanner;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class ReportsActivity extends AppCompatActivity {

    private TextView tvIncome, tvExpenses, tvSavings, tvRemaining, tvCurrentMonth;
    private LinearLayout containerPastMonths;
    private DatabaseHelper dbHelper;
    private long userId;

    private double totalIncome, budgetNeeds, budgetWants, budgetSavings;
    private double totalPaidNeeds, totalPaidWants, totalPaidBillSavings;
    private double totalGoalSaved, totalGoalTarget, totalGoalMonthly;
    private double totalExpenses, remainingBalance;

    private int selectedMonth, selectedYear;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reports);

        dbHelper = new DatabaseHelper(this);
        userId   = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getLong("loggedInUserId", -1);

        Calendar cal  = Calendar.getInstance();
        selectedMonth = cal.get(Calendar.MONTH) + 1;
        selectedYear  = cal.get(Calendar.YEAR);

        initViews();
        buildPastMonthRows();
        loadReportData();
        updateSummaryCards();
        setupBarChart();
        setupPieChart();
        setupNavigation();

        ImageButton btnExport = findViewById(R.id.btnExportPDF);
        if (btnExport != null) btnExport.setOnClickListener(v -> generateFinancialReport());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadReportData();
        updateSummaryCards();
        setupBarChart();
        setupPieChart();
    }

    private void initViews() {
        tvIncome            = findViewById(R.id.tvTotalIncomeValue);
        tvExpenses          = findViewById(R.id.tvTotalExpensesValue);
        tvSavings           = findViewById(R.id.tvTotalSavingsValue);
        tvRemaining         = findViewById(R.id.tvRemainingValue);
        tvCurrentMonth      = findViewById(R.id.tvCurrentMonth);
        containerPastMonths = findViewById(R.id.containerPastMonths);
    }

    // ── Load data: salary from DB (source of truth), bills + goals from DB ──
    private void loadReportData() {
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);

        // 1. Try DB first for salary/percentages, fall back to SharedPreferences
        Cursor userCursor = dbHelper.getUserById(userId);
        if (userCursor != null && userCursor.moveToFirst()) {
            totalIncome = userCursor.getDouble(
                    userCursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_SALARY));
            int pNeeds   = userCursor.getInt(
                    userCursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_NEEDS));
            int pWants   = userCursor.getInt(
                    userCursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_WANTS));
            int pSavings = userCursor.getInt(
                    userCursor.getColumnIndexOrThrow(DatabaseHelper.COL_USER_SAVINGS));
            budgetNeeds   = totalIncome * (pNeeds   / 100.0);
            budgetWants   = totalIncome * (pWants   / 100.0);
            budgetSavings = totalIncome * (pSavings / 100.0);
            userCursor.close();
        } else {
            if (userCursor != null) userCursor.close();
            // Fallback to SharedPreferences
            totalIncome   = Double.parseDouble(
                    prefs.getString("salaryAmount", "0").replace(",", ""));
            budgetNeeds   = totalIncome * (prefs.getInt("percentNeeds",   50) / 100.0);
            budgetWants   = totalIncome * (prefs.getInt("percentWants",   30) / 100.0);
            budgetSavings = totalIncome * (prefs.getInt("percentSavings", 20) / 100.0);
        }

        // 2. Bills paid this month per category
        totalPaidNeeds       = dbHelper.getPaidTotalByCategoryAndMonth(userId, "Needs",   selectedMonth, selectedYear);
        totalPaidWants       = dbHelper.getPaidTotalByCategoryAndMonth(userId, "Wants",   selectedMonth, selectedYear);
        totalPaidBillSavings = dbHelper.getPaidTotalByCategoryAndMonth(userId, "Savings", selectedMonth, selectedYear);

        // 3. Savings goals aggregates (all time — goals are ongoing)
        totalGoalSaved   = dbHelper.getTotalSaved(userId);
        totalGoalTarget  = dbHelper.getTotalTarget(userId);
        totalGoalMonthly = dbHelper.getTotalMonthlyContribution(userId);

        // 4. Compute totals
        totalExpenses    = totalPaidNeeds + totalPaidWants;
        double combined  = totalPaidBillSavings + totalGoalSaved;
        remainingBalance = totalIncome - totalExpenses - combined;
    }

    private void updateSummaryCards() {
        if (tvCurrentMonth != null) {
            Calendar cal = Calendar.getInstance();
            cal.set(selectedYear, selectedMonth - 1, 1);
            tvCurrentMonth.setText(
                    new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.getTime()));
        }
        double combinedSavings = totalPaidBillSavings + totalGoalSaved;
        if (tvIncome   != null) tvIncome.setText(formatPeso(totalIncome));
        if (tvExpenses != null) tvExpenses.setText(formatPeso(totalExpenses));
        if (tvSavings  != null) tvSavings.setText(formatPeso(combinedSavings));
        if (tvRemaining != null) {
            tvRemaining.setText(formatPeso(remainingBalance));
            tvRemaining.setTextColor(remainingBalance >= 0
                    ? Color.parseColor("#22C55E") : Color.parseColor("#EF4444"));
        }
    }

    private void buildPastMonthRows() {
        containerPastMonths.removeAllViews();
        Calendar cal = Calendar.getInstance();
        for (int i = 0; i < 6; i++) {
            final int rowMonth = cal.get(Calendar.MONTH) + 1;
            final int rowYear  = cal.get(Calendar.YEAR);
            String label = new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.getTime());
            boolean isCurrent = (rowMonth == selectedMonth && rowYear == selectedYear);

            LinearLayout row = new LinearLayout(this);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(56));
            rp.setMargins(dpToPx(16), dpToPx(4), dpToPx(16), 0);
            row.setLayoutParams(rp);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dpToPx(16), 0, dpToPx(16), 0);
            row.setBackgroundResource(isCurrent
                    ? R.drawable.bg_card_green_filled : R.drawable.bg_card_dark);

            TextView tvLabel = new TextView(this);
            tvLabel.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tvLabel.setText(label);
            tvLabel.setTextColor(Color.WHITE);
            tvLabel.setTextSize(15f);
            if (isCurrent) tvLabel.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(tvLabel);

            if (isCurrent) {
                TextView tvBadge = new TextView(this);
                tvBadge.setText("Currently viewing");
                tvBadge.setTextColor(Color.parseColor("#D1FAE5"));
                tvBadge.setTextSize(13f);
                row.addView(tvBadge);
            }

            row.setOnClickListener(v -> {
                selectedMonth = rowMonth;
                selectedYear  = rowYear;
                buildPastMonthRows();
                loadReportData();
                updateSummaryCards();
                setupBarChart();
                setupPieChart();
            });

            containerPastMonths.addView(row);
            cal.add(Calendar.MONTH, -1);
        }
    }

    private void setupBarChart() {
        BarChart barChart = findViewById(R.id.barChartTrend);
        if (barChart == null) return;

        double combinedSavingsPaid   = totalPaidBillSavings + totalGoalSaved;
        double combinedSavingsBudget = budgetSavings + totalGoalTarget;

        ArrayList<BarEntry> entries = new ArrayList<>();
        entries.add(new BarEntry(0, new float[]{(float) budgetNeeds,           (float) totalPaidNeeds}));
        entries.add(new BarEntry(1, new float[]{(float) budgetWants,           (float) totalPaidWants}));
        entries.add(new BarEntry(2, new float[]{(float) combinedSavingsBudget, (float) combinedSavingsPaid}));

        BarDataSet dataSet = new BarDataSet(entries, "");
        dataSet.setColors(Color.parseColor("#334155"), Color.parseColor("#22C55E"));
        dataSet.setStackLabels(new String[]{"Budget", "Paid/Saved"});
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(10f);

        BarData barData = new BarData(dataSet);
        barData.setBarWidth(0.5f);
        barChart.setData(barData);

        XAxis xAxis = barChart.getXAxis();
        xAxis.setValueFormatter(new IndexAxisValueFormatter(new String[]{"Needs", "Wants", "Savings"}));
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setTextColor(Color.WHITE);
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f);
        barChart.getAxisLeft().setTextColor(Color.WHITE);
        barChart.getAxisLeft().setGridColor(Color.parseColor("#334155"));
        barChart.getAxisRight().setEnabled(false);
        barChart.getLegend().setTextColor(Color.WHITE);
        barChart.getDescription().setEnabled(false);
        barChart.setFitBars(true);
        barChart.animateY(600);
        barChart.invalidate();
    }

    private void setupPieChart() {
        PieChart pieChart = findViewById(R.id.pieChartBreakdown);
        if (pieChart == null) return;

        ArrayList<PieEntry> entries = new ArrayList<>();
        if (totalPaidNeeds       > 0) entries.add(new PieEntry((float) totalPaidNeeds,       "Needs"));
        if (totalPaidWants       > 0) entries.add(new PieEntry((float) totalPaidWants,       "Wants"));
        if (totalPaidBillSavings > 0) entries.add(new PieEntry((float) totalPaidBillSavings, "Bill Savings"));
        if (totalGoalSaved       > 0) entries.add(new PieEntry((float) totalGoalSaved,       "Goal Savings"));
        if (remainingBalance     > 0) entries.add(new PieEntry((float) remainingBalance,     "Remaining"));

        if (entries.isEmpty()) {
            ArrayList<PieEntry> empty = new ArrayList<>();
            empty.add(new PieEntry(1f, "No data yet"));
            PieDataSet emptySet = new PieDataSet(empty, "");
            emptySet.setColor(Color.parseColor("#334155"));
            emptySet.setValueTextColor(Color.WHITE);
            pieChart.setData(new PieData(emptySet));
            pieChart.setCenterText("No Data");
            pieChart.setCenterTextColor(Color.WHITE);
            pieChart.invalidate();
            return;
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(
                Color.parseColor("#22C55E"), Color.parseColor("#EF4444"),
                Color.parseColor("#60A5FA"), Color.parseColor("#A78BFA"),
                Color.parseColor("#334155"));
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(11f);
        dataSet.setSliceSpace(2f);

        pieChart.setData(new PieData(dataSet));
        pieChart.setHoleColor(Color.parseColor("#1E293B"));
        pieChart.setCenterText("Spending\nBreakdown");
        pieChart.setCenterTextColor(Color.WHITE);
        pieChart.setCenterTextSize(12f);
        pieChart.setDrawEntryLabels(false);
        pieChart.getLegend().setTextColor(Color.WHITE);
        pieChart.getLegend().setTextSize(11f);
        pieChart.getDescription().setEnabled(false);
        pieChart.animateXY(600, 600);
        pieChart.invalidate();
    }

    private void generateFinancialReport() {
        PdfDocument doc = new PdfDocument();
        Paint p  = new Paint();
        Paint lp = new Paint();
        PdfDocument.Page page = doc.startPage(
                new PdfDocument.PageInfo.Builder(595, 900, 1).create());
        Canvas canvas = page.getCanvas();

        Calendar cal = Calendar.getInstance();
        cal.set(selectedYear, selectedMonth - 1, 1);
        String period = new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.getTime());

        p.setColor(Color.parseColor("#1A2E1A"));
        canvas.drawRect(0, 0, 595, 80, p);
        p.setColor(Color.WHITE); p.setTextSize(22f); p.setFakeBoldText(true);
        canvas.drawText("Salary Planner — Financial Report", 40f, 45f, p);
        p.setTextSize(13f); p.setFakeBoldText(false);
        canvas.drawText("Period: " + period, 40f, 65f, p);
        lp.setColor(Color.parseColor("#22C55E")); lp.setStrokeWidth(2f);
        canvas.drawLine(40f, 90f, 555f, 90f, lp);

        p.setColor(Color.BLACK); p.setTextSize(16f); p.setFakeBoldText(true);
        canvas.drawText("Summary", 40f, 125f, p);
        p.setFakeBoldText(false); p.setTextSize(13f);

        double combined = totalPaidBillSavings + totalGoalSaved;
        int y = 155, lh = 28;
        drawRow(canvas, p, lp, "Total Income",         formatPeso(totalIncome),          40f, y); y += lh;
        drawRow(canvas, p, lp, "Budget — Needs",       formatPeso(budgetNeeds),          40f, y); y += lh;
        drawRow(canvas, p, lp, "Budget — Wants",       formatPeso(budgetWants),          40f, y); y += lh;
        drawRow(canvas, p, lp, "Budget — Savings",     formatPeso(budgetSavings),        40f, y); y += lh;
        drawRow(canvas, p, lp, "Needs Paid (Bills)",   formatPeso(totalPaidNeeds),       40f, y); y += lh;
        drawRow(canvas, p, lp, "Wants Paid (Bills)",   formatPeso(totalPaidWants),       40f, y); y += lh;
        drawRow(canvas, p, lp, "Savings Paid (Bills)", formatPeso(totalPaidBillSavings), 40f, y); y += lh;
        drawRow(canvas, p, lp, "Total Expenses",       formatPeso(totalExpenses),        40f, y); y += lh + 10;

        p.setFakeBoldText(true); p.setTextSize(16f);
        canvas.drawText("Savings Goals", 40f, y, p); y += 30;
        p.setFakeBoldText(false); p.setTextSize(13f);
        drawRow(canvas, p, lp, "Total Saved",         formatPeso(totalGoalSaved),   40f, y); y += lh;
        drawRow(canvas, p, lp, "Total Target",        formatPeso(totalGoalTarget),  40f, y); y += lh;
        drawRow(canvas, p, lp, "Monthly Contribution",formatPeso(totalGoalMonthly), 40f, y); y += lh;
        drawRow(canvas, p, lp, "Combined Savings",    formatPeso(combined),         40f, y); y += lh + 5;

        p.setColor(remainingBalance >= 0 ? Color.parseColor("#166534") : Color.parseColor("#7F1D1D"));
        canvas.drawRect(40f, y, 555f, y + 35f, p);
        p.setColor(Color.WHITE); p.setFakeBoldText(true); p.setTextSize(14f);
        canvas.drawText("Remaining Balance", 50f, y + 22f, p);
        canvas.drawText(formatPeso(remainingBalance), 430f, y + 22f, p);
        y += 55;

        p.setColor(Color.BLACK); p.setFakeBoldText(true); p.setTextSize(16f);
        canvas.drawText("Budget Progress", 40f, y + 10f, p); y += 35;
        p.setFakeBoldText(false); p.setTextSize(13f);
        drawBar(canvas, p, lp, "Needs",   totalPaidNeeds, budgetNeeds,   40f, y); y += 45;
        drawBar(canvas, p, lp, "Wants",   totalPaidWants, budgetWants,   40f, y); y += 45;
        drawBar(canvas, p, lp, "Savings", combined, budgetSavings + totalGoalTarget, 40f, y);

        lp.setColor(Color.parseColor("#CCCCCC")); canvas.drawLine(40f, 850f, 555f, 850f, lp);
        p.setColor(Color.GRAY); p.setTextSize(10f);
        canvas.drawText("Salary Planner  •  Auto-generated  •  " + period, 40f, 870f, p);

        doc.finishPage(page);
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        String fn = "Financial_Report_"
                + new SimpleDateFormat("MMM_yyyy", Locale.getDefault()).format(cal.getTime()) + ".pdf";
        File file = new File(dir, fn);
        try {
            doc.writeTo(new FileOutputStream(file));
            Toast.makeText(this, "Saved to Downloads!", Toast.LENGTH_SHORT).show();
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", file);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/pdf");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share Report via:"));
        } catch (IOException e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        doc.close();
    }

    private void drawRow(Canvas c, Paint p, Paint lp, String label, String value, float x, float y) {
        p.setColor(Color.parseColor("#374151")); c.drawText(label + ":", x, y, p);
        p.setColor(Color.parseColor("#111827")); p.setFakeBoldText(true);
        c.drawText(value, 390f, y, p); p.setFakeBoldText(false);
        lp.setColor(Color.parseColor("#E5E7EB")); lp.setStrokeWidth(1f);
        c.drawLine(x, y + 5f, 555f, y + 5f, lp);
    }

    private void drawBar(Canvas c, Paint p, Paint lp,
                         String cat, double paid, double budget, float x, float y) {
        int pct = budget > 0 ? (int) Math.min((paid / budget) * 100, 100) : 0;
        p.setColor(Color.BLACK);
        c.drawText(cat + ":  " + formatPeso(paid) + " / " + formatPeso(budget) + "  (" + pct + "%)", x, y, p);
        lp.setColor(Color.parseColor("#E5E7EB")); lp.setStrokeWidth(10f);
        c.drawLine(x, y + 12f, 515f, y + 12f, lp);
        float fw = budget > 0 ? (float)(475 * (paid / budget)) : 0;
        lp.setColor(pct >= 100 ? Color.parseColor("#EF4444") : Color.parseColor("#22C55E"));
        c.drawLine(x, y + 12f, x + fw, y + 12f, lp);
    }

    private String formatPeso(double v) { return String.format(Locale.US, "₱%,.0f", v); }
    private int dpToPx(int dp) { return Math.round(dp * getResources().getDisplayMetrics().density); }

    private void setupNavigation() {
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        if (bottomNav == null) return;
        bottomNav.setSelectedItemId(R.id.nav_reports);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_reports) return true;

            Intent intent = null;
            if      (id == R.id.home)             intent = new Intent(this, DashboardActivity.class);
            else if (id == R.id.nav_expenses)     intent = new Intent(this, ExpensesActivity.class);
            else if (id == R.id.nav_savings)      intent = new Intent(this, SavingsActivity.class);
            else if (id == R.id.nav_profile)      intent = new Intent(this, ProfileActivity.class);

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