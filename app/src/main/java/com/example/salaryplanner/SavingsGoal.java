package com.example.salaryplanner;

public class SavingsGoal {
    public long   id;
    public String name;
    public double target;
    public double saved;
    public double monthly;
    public String deadline; // "yyyy-MM"

    public SavingsGoal(long id, String name, double target,
                       double saved, double monthly, String deadline) {
        this.id       = id;
        this.name     = name;
        this.target   = target;
        this.saved    = saved;
        this.monthly  = monthly;
        this.deadline = deadline;
    }
}