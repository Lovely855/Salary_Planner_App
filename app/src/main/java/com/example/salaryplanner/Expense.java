package com.example.salaryplanner;

public class Expense {
    private long id;         // DB row ID — needed to update paid status in SQLite
    private String name;
    private double amount;
    private String date;
    private String category;
    private boolean isPaid;

    public Expense(String name, double amount, String date, String category) {
        this.id = -1; // Default: not yet assigned from DB
        this.name = name;
        this.amount = amount;
        this.date = date;
        this.category = category;
        this.isPaid = false;
    }

    // Getters
    public long getId()           { return id; }
    public String getName()       { return name; }
    public double getAmount()     { return amount; }
    public String getDate()       { return date; }
    public String getCategory()   { return category; }
    public boolean isPaid()       { return isPaid; }

    // Setters
    public void setId(long id)        { this.id = id; }
    public void setPaid(boolean paid) { this.isPaid = paid; }
}