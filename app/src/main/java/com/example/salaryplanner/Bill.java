package com.example.salaryplanner;

public class Bill {
    public long id;
    public String name;
    public double amount;
    public String category;
    public String dueDate; // format: "yyyy-MM-dd"
    public boolean isPaid;

    public Bill(long id, String name, double amount, String category, String dueDate, boolean isPaid) {
        this.id = id;
        this.name = name;
        this.amount = amount;
        this.category = category;
        this.dueDate = dueDate;
        this.isPaid = isPaid;
    }
}