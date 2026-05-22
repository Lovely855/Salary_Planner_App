package com.example.salaryplanner;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder> {

    private final List<Expense> expenseList;
    private final Context context;
    private final DatabaseHelper dbHelper;
    private OnExpenseActionListener listener;

    public interface OnExpenseActionListener {
        void onMarkPaid(Expense expense, int position);
        void onEdit(Expense expense, int position);
        void onDelete(Expense expense, int position);
    }

    public ExpenseAdapter(List<Expense> expenseList, Context context) {
        this.expenseList = expenseList;
        this.context     = context;
        this.dbHelper    = new DatabaseHelper(context);
    }

    public void setOnExpenseActionListener(OnExpenseActionListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder, int position) {
        Expense expense = expenseList.get(position);

        // ── Bill Name ──
        holder.tvBillName.setText(expense.getName());

        // ── Amount ──
        holder.tvAmount.setText("₱" + String.format("%,.0f", expense.getAmount()));

        // ── Category pill ──
        holder.tvCategory.setText(expense.getCategory());
        switch (expense.getCategory()) {
            case "Wants":
                holder.tvCategory.setTextColor(0xFFFFA500);
                break;
            case "Savings":
                holder.tvCategory.setTextColor(0xFF60A5FA);
                break;
            default: // Needs
                holder.tvCategory.setTextColor(0xFF22C55E);
                break;
        }

        // ── Due Date + Days Remaining ──
        holder.tvDueDate.setText(formatDueDate(expense.getDate()));

        // ── Paid / Unpaid state ──
        if (expense.isPaid()) {
            holder.btnMarkPaid.setVisibility(View.GONE);
            holder.tvPaidLabel.setVisibility(View.VISIBLE);
        } else {
            holder.btnMarkPaid.setVisibility(View.VISIBLE);
            holder.tvPaidLabel.setVisibility(View.GONE);
        }

        // ── Mark as Paid ──
        holder.btnMarkPaid.setOnClickListener(v -> {
            boolean success = dbHelper.updatePaidStatus(expense.getId(), true);
            if (success) {
                expense.setPaid(true);
                notifyItemChanged(holder.getAdapterPosition());
                if (listener != null) listener.onMarkPaid(expense, holder.getAdapterPosition());
            } else {
                Toast.makeText(context, "Failed to update. Please try again.", Toast.LENGTH_SHORT).show();
            }
        });

        // ── Edit — show inline dialog ──
        holder.btnEdit.setOnClickListener(v -> showEditDialog(expense, holder.getAdapterPosition()));

        // ── Delete — show confirmation dialog ──
        holder.btnDelete.setOnClickListener(v -> showDeleteDialog(expense, holder.getAdapterPosition()));
    }

    // ── Edit Dialog ──────────────────────────────────────────────────
    private void showEditDialog(Expense expense, int position) {
        // Inflate a simple input layout
        View dialogView = LayoutInflater.from(context).inflate(android.R.layout.activity_list_item, null);

        // Build dialog manually with EditTexts
        AlertDialog.Builder builder = new AlertDialog.Builder(context, android.R.style.Theme_Material_Dialog_Alert);
        builder.setTitle("Edit Bill");

        // Create input fields programmatically
        android.widget.LinearLayout layout = new android.widget.LinearLayout(context);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (16 * context.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, 0);

        // Bill Name field
        TextView labelName = new TextView(context);
        labelName.setText("Bill Name");
        labelName.setTextColor(0xFF9BA3AF);
        labelName.setPadding(0, 0, 0, 8);
        layout.addView(labelName);

        EditText etName = new EditText(context);
        etName.setText(expense.getName());
        etName.setTextColor(0xFFFFFFFF);
        etName.setHintTextColor(0xFF475569);
        etName.setHint("Bill Name");
        etName.setBackgroundColor(0xFF1E293B);
        etName.setPadding(pad, pad / 2, pad, pad / 2);
        layout.addView(etName);

        // Amount field
        TextView labelAmount = new TextView(context);
        labelAmount.setText("Amount");
        labelAmount.setTextColor(0xFF9BA3AF);
        labelAmount.setPadding(0, pad, 0, 8);
        layout.addView(labelAmount);

        EditText etAmount = new EditText(context);
        etAmount.setText(String.valueOf((int) expense.getAmount()));
        etAmount.setTextColor(0xFFFFFFFF);
        etAmount.setHint("Amount");
        etAmount.setHintTextColor(0xFF475569);
        etAmount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etAmount.setBackgroundColor(0xFF1E293B);
        etAmount.setPadding(pad, pad / 2, pad, pad / 2);
        layout.addView(etAmount);

        builder.setView(layout);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newName   = etName.getText().toString().trim();
            String amountStr = etAmount.getText().toString().trim();

            if (newName.isEmpty() || amountStr.isEmpty()) {
                Toast.makeText(context, "Fields cannot be empty", Toast.LENGTH_SHORT).show();
                return;
            }

            double newAmount;
            try {
                newAmount = Double.parseDouble(amountStr);
            } catch (NumberFormatException e) {
                Toast.makeText(context, "Invalid amount", Toast.LENGTH_SHORT).show();
                return;
            }

            // Update in DB
            boolean success = dbHelper.updateBill(expense.getId(), newName, newAmount,
                    expense.getCategory(), expense.getDate());

            if (success) {
                // Update model in-place (Expense only has setters for id and isPaid,
                // so we reload from DB via the listener)
                Toast.makeText(context, "Bill updated!", Toast.LENGTH_SHORT).show();
                if (listener != null) listener.onEdit(expense, position);
            } else {
                Toast.makeText(context, "Update failed. Try again.", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    // ── Delete Confirmation Dialog ───────────────────────────────────
    private void showDeleteDialog(Expense expense, int position) {
        new AlertDialog.Builder(context, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Delete Bill")
                .setMessage("Delete \"" + expense.getName() + "\"? This cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    boolean success = dbHelper.deleteBill(expense.getId());
                    if (success) {
                        expenseList.remove(position);
                        notifyItemRemoved(position);
                        notifyItemRangeChanged(position, expenseList.size());
                        if (listener != null) listener.onDelete(expense, position);
                        Toast.makeText(context, "Bill deleted", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(context, "Delete failed. Try again.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .show();
    }

    @Override
    public int getItemCount() {
        return expenseList.size();
    }

    // ── Due date formatter: "Due: May 15  (2 days)" ──────────────────
    private String formatDueDate(String dueDateStr) {
        if (dueDateStr == null || dueDateStr.isEmpty()) return "No due date";
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
            Date dueDate = sdf.parse(dueDateStr);
            Date today   = new Date();
            if (dueDate == null) return "Due: " + dueDateStr;

            long diffDays = TimeUnit.MILLISECONDS.toDays(dueDate.getTime() - today.getTime());
            String displayDate = new SimpleDateFormat("MMM d", Locale.getDefault()).format(dueDate);

            if (diffDays < 0)       return "Due: " + displayDate + "  (overdue)";
            else if (diffDays == 0) return "Due: " + displayDate + "  (today)";
            else                    return "Due: " + displayDate + "  (" + diffDays + " days)";
        } catch (Exception e) {
            return "Due: " + dueDateStr;
        }
    }

    // ── ViewHolder ────────────────────────────────────────────────────
    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        TextView    tvBillName, tvCategory, tvAmount, tvDueDate, tvPaidLabel;
        Button      btnMarkPaid;
        ImageButton btnEdit, btnDelete;

        public ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvBillName  = itemView.findViewById(R.id.tvBillName);
            tvCategory  = itemView.findViewById(R.id.tvCategory);
            tvAmount    = itemView.findViewById(R.id.tvAmount);
            tvDueDate   = itemView.findViewById(R.id.tvDueDate);
            tvPaidLabel = itemView.findViewById(R.id.tvPaidLabel);
            btnMarkPaid = itemView.findViewById(R.id.btnMarkPaid);
            btnEdit     = itemView.findViewById(R.id.btnEdit);
            btnDelete   = itemView.findViewById(R.id.btnDelete);
        }
    }
}