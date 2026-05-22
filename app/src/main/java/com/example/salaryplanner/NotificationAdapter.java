package com.example.salaryplanner;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    public interface OnMarkPaidListener {
        void onMarkPaid(Bill bill, int position);
    }

    private List<Bill> bills;
    private OnMarkPaidListener listener;

    public NotificationAdapter(List<Bill> bills, OnMarkPaidListener listener) {
        this.bills = bills;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_bill_notification, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Bill bill = bills.get(position);

        holder.tvBillName.setText(bill.name);
        holder.tvAmount.setText("₱" + String.format("%.2f", bill.amount));
        holder.tvDueDate.setText("Due: " + bill.dueDate);
        holder.tvCategory.setText(bill.category);

        if (bill.isPaid) {
            holder.tvStatus.setText("✅ PAID");
            holder.tvStatus.setTextColor(Color.parseColor("#4CAF50"));
            holder.btnMarkPaid.setVisibility(View.GONE);
        } else {
            holder.tvStatus.setText("⏳ UNPAID");
            holder.tvStatus.setTextColor(Color.parseColor("#FF5722"));
            holder.btnMarkPaid.setVisibility(View.VISIBLE);
            holder.btnMarkPaid.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (pos != RecyclerView.NO_ID) {
                    listener.onMarkPaid(bill, pos);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return bills.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvBillName, tvAmount, tvDueDate, tvCategory, tvStatus;
        Button btnMarkPaid;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvBillName  = itemView.findViewById(R.id.tvBillName);
            tvAmount    = itemView.findViewById(R.id.tvAmount);
            tvDueDate   = itemView.findViewById(R.id.tvDueDate);
            tvCategory  = itemView.findViewById(R.id.tvCategory);
            tvStatus    = itemView.findViewById(R.id.tvStatus);
            btnMarkPaid = itemView.findViewById(R.id.btnMarkPaid);
        }
    }
}