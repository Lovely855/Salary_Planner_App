package com.example.salaryplanner;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME    = "SalaryPlanner.db";
    private static final int    DATABASE_VERSION = 5; // bumped for reminder_days column

    // ── Users table ──────────────────────────────────────────────────
    public static final String TABLE_USERS      = "users";
    public static final String COL_USER_ID      = "id";
    public static final String COL_USER_FNAME   = "first_name";
    public static final String COL_USER_LNAME   = "last_name";
    public static final String COL_USER_DOB     = "dob";
    public static final String COL_USER_EMAIL   = "email";
    public static final String COL_USER_PASS    = "password";
    public static final String COL_USER_SALARY  = "salary_amount";
    public static final String COL_USER_NEEDS   = "percent_needs";
    public static final String COL_USER_WANTS   = "percent_wants";
    public static final String COL_USER_SAVINGS = "percent_savings";
    public static final String COL_USER_SETUP   = "is_setup_complete";

    // ── Bills table ──────────────────────────────────────────────────
    public static final String TABLE_BILLS       = "bills_table";
    public static final String COL_ID            = "id";
    public static final String COL_NAME          = "bill_name";
    public static final String COL_AMOUNT        = "amount";
    public static final String COL_CATEGORY      = "category";
    public static final String COL_DATE          = "due_date";
    public static final String COL_IS_PAID       = "is_paid";
    public static final String COL_BILL_USER_ID  = "user_id";
    public static final String COL_REMINDER_DAYS = "reminder_days"; // NEW

    // ── Savings Goals table ──────────────────────────────────────────
    public static final String TABLE_SAVINGS     = "savings_goals";
    public static final String COL_GOAL_ID       = "id";
    public static final String COL_GOAL_NAME     = "goal_name";
    public static final String COL_GOAL_TARGET   = "target_amount";
    public static final String COL_GOAL_SAVED    = "saved_amount";
    public static final String COL_GOAL_MONTHLY  = "monthly_contribution";
    public static final String COL_GOAL_DEADLINE = "deadline";
    public static final String COL_GOAL_USER_ID  = "user_id";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_USERS + " (" +
                COL_USER_ID      + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_USER_FNAME   + " TEXT NOT NULL, " +
                COL_USER_LNAME   + " TEXT NOT NULL, " +
                COL_USER_DOB     + " TEXT NOT NULL, " +
                COL_USER_EMAIL   + " TEXT NOT NULL UNIQUE, " +
                COL_USER_PASS    + " TEXT NOT NULL, " +
                COL_USER_SALARY  + " REAL DEFAULT 0, " +
                COL_USER_NEEDS   + " INTEGER DEFAULT 50, " +
                COL_USER_WANTS   + " INTEGER DEFAULT 30, " +
                COL_USER_SAVINGS + " INTEGER DEFAULT 20, " +
                COL_USER_SETUP   + " INTEGER DEFAULT 0)");

        db.execSQL("CREATE TABLE " + TABLE_BILLS + " (" +
                COL_ID            + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_BILL_USER_ID  + " INTEGER NOT NULL, " +
                COL_NAME          + " TEXT NOT NULL, " +
                COL_AMOUNT        + " REAL NOT NULL, " +
                COL_CATEGORY      + " TEXT NOT NULL, " +
                COL_DATE          + " TEXT NOT NULL, " +
                COL_IS_PAID       + " INTEGER DEFAULT 0, " +
                COL_REMINDER_DAYS + " INTEGER DEFAULT 1)");

        db.execSQL("CREATE TABLE " + TABLE_SAVINGS + " (" +
                COL_GOAL_ID      + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_GOAL_USER_ID + " INTEGER NOT NULL, " +
                COL_GOAL_NAME    + " TEXT NOT NULL, " +
                COL_GOAL_TARGET  + " REAL NOT NULL, " +
                COL_GOAL_SAVED   + " REAL DEFAULT 0, " +
                COL_GOAL_MONTHLY + " REAL NOT NULL, " +
                COL_GOAL_DEADLINE+ " TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 5) {
            // Safe: add reminder_days without dropping existing data
            try {
                db.execSQL("ALTER TABLE " + TABLE_BILLS +
                        " ADD COLUMN " + COL_REMINDER_DAYS + " INTEGER DEFAULT 1");
            } catch (Exception ignored) {} // column may already exist
        }
    }

    // ════════════════════════════════════════════════════════════════
    // USERS
    // ════════════════════════════════════════════════════════════════

    public long registerUser(String firstName, String lastName, String dob,
                             String email, String password) {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            ContentValues v = new ContentValues();
            v.put(COL_USER_FNAME, firstName); v.put(COL_USER_LNAME, lastName);
            v.put(COL_USER_DOB, dob);         v.put(COL_USER_EMAIL, email.toLowerCase());
            v.put(COL_USER_PASS, password);
            return db.insertOrThrow(TABLE_USERS, null, v);
        } catch (Exception e) { return -1; }
    }

    public Cursor loginUser(String email, String password) {
        return getReadableDatabase().rawQuery(
                "SELECT * FROM " + TABLE_USERS +
                        " WHERE " + COL_USER_EMAIL + "=? AND " + COL_USER_PASS + "=?",
                new String[]{email.toLowerCase(), password});
    }

    public boolean isEmailTaken(String email) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COL_USER_ID + " FROM " + TABLE_USERS +
                        " WHERE " + COL_USER_EMAIL + "=?", new String[]{email.toLowerCase()});
        boolean taken = c != null && c.moveToFirst();
        if (c != null) c.close();
        return taken;
    }

    public Cursor getUserById(long userId) {
        return getReadableDatabase().rawQuery(
                "SELECT * FROM " + TABLE_USERS + " WHERE " + COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
    }

    public boolean saveUserSetup(long userId, double salary, int needs, int wants, int savings) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_USER_SALARY, salary);   v.put(COL_USER_NEEDS, needs);
        v.put(COL_USER_WANTS, wants);     v.put(COL_USER_SAVINGS, savings);
        v.put(COL_USER_SETUP, 1);
        return db.update(TABLE_USERS, v, COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)}) > 0;
    }

    public boolean updateUserSalary(long userId, double salary) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_USER_SALARY, salary);
        return db.update(TABLE_USERS, v, COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)}) > 0;
    }

    // ════════════════════════════════════════════════════════════════
    // BILLS
    // ════════════════════════════════════════════════════════════════

    public long addBill(long userId, String name, double amount,
                        String category, String date, int reminderDays) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_BILL_USER_ID, userId); v.put(COL_NAME, name);
        v.put(COL_AMOUNT, amount);       v.put(COL_CATEGORY, category);
        v.put(COL_DATE, date);           v.put(COL_IS_PAID, 0);
        v.put(COL_REMINDER_DAYS, reminderDays);
        return db.insert(TABLE_BILLS, null, v);
    }

    // Overload without reminderDays for backward compatibility
    public long addBill(long userId, String name, double amount,
                        String category, String date) {
        return addBill(userId, name, amount, category, date, 1);
    }

    public boolean updateBill(long id, String name, double amount,
                              String category, String date, int reminderDays) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_NAME, name);       v.put(COL_AMOUNT, amount);
        v.put(COL_CATEGORY, category); v.put(COL_DATE, date);
        v.put(COL_REMINDER_DAYS, reminderDays);
        return db.update(TABLE_BILLS, v, COL_ID + "=?",
                new String[]{String.valueOf(id)}) > 0;
    }

    public boolean updateBill(long id, String name, double amount,
                              String category, String date) {
        return updateBill(id, name, amount, category, date, 1);
    }

    public boolean updatePaidStatus(long id, boolean isPaid) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_IS_PAID, isPaid ? 1 : 0);
        return db.update(TABLE_BILLS, v, COL_ID + "=?",
                new String[]{String.valueOf(id)}) > 0;
    }

    public boolean deleteBill(long id) {
        return getWritableDatabase().delete(TABLE_BILLS,
                COL_ID + "=?", new String[]{String.valueOf(id)}) > 0;
    }

    public Cursor getAllBills(long userId) {
        return getReadableDatabase().rawQuery(
                "SELECT * FROM " + TABLE_BILLS +
                        " WHERE " + COL_BILL_USER_ID + "=? ORDER BY " + COL_ID + " DESC",
                new String[]{String.valueOf(userId)});
    }

    public Cursor getBillsByCategory(long userId, String category) {
        return getReadableDatabase().rawQuery(
                "SELECT * FROM " + TABLE_BILLS +
                        " WHERE " + COL_BILL_USER_ID + "=? AND " + COL_CATEGORY + "=?" +
                        " ORDER BY " + COL_ID + " DESC",
                new String[]{String.valueOf(userId), category});
    }

    /** Paid total for a category — all time. Used by ExpensesActivity progress bars. */
    public double getPaidTotalByCategory(long userId, String category) {
        return querySum(
                "SELECT SUM(" + COL_AMOUNT + ") FROM " + TABLE_BILLS +
                        " WHERE " + COL_BILL_USER_ID + "=? AND " +
                        COL_CATEGORY + "=? AND " + COL_IS_PAID + "=1",
                new String[]{String.valueOf(userId), category});
    }

    /**
     * Paid total for a category filtered by month/year.
     * due_date stored as "MM/dd/yyyy" — matched with LIKE "MM/%/yyyy".
     * Used by ReportsActivity.
     */
    public double getPaidTotalByCategoryAndMonth(long userId, String category,
                                                 int month, int year) {
        String pattern = String.format("%02d/%%/%04d", month, year);
        return querySum(
                "SELECT SUM(" + COL_AMOUNT + ") FROM " + TABLE_BILLS +
                        " WHERE " + COL_BILL_USER_ID + "=? AND " +
                        COL_CATEGORY + "=? AND " + COL_IS_PAID + "=1 AND " +
                        COL_DATE + " LIKE ?",
                new String[]{String.valueOf(userId), category, pattern});
    }

    public double getTotalByCategory(long userId, String category) {
        return querySum(
                "SELECT SUM(" + COL_AMOUNT + ") FROM " + TABLE_BILLS +
                        " WHERE " + COL_BILL_USER_ID + "=? AND " + COL_CATEGORY + "=?",
                new String[]{String.valueOf(userId), category});
    }

    // ════════════════════════════════════════════════════════════════
    // SAVINGS GOALS
    // ════════════════════════════════════════════════════════════════

    public long addSavingsGoal(long userId, String name, double target,
                               double saved, double monthly, String deadline) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_GOAL_USER_ID, userId); v.put(COL_GOAL_NAME, name);
        v.put(COL_GOAL_TARGET, target);  v.put(COL_GOAL_SAVED, saved);
        v.put(COL_GOAL_MONTHLY, monthly); v.put(COL_GOAL_DEADLINE, deadline);
        return db.insert(TABLE_SAVINGS, null, v);
    }

    public boolean updateSavingsGoal(long id, String name, double target,
                                     double saved, double monthly, String deadline) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_GOAL_NAME, name);      v.put(COL_GOAL_TARGET, target);
        v.put(COL_GOAL_SAVED, saved);    v.put(COL_GOAL_MONTHLY, monthly);
        v.put(COL_GOAL_DEADLINE, deadline);
        return db.update(TABLE_SAVINGS, v, COL_GOAL_ID + "=?",
                new String[]{String.valueOf(id)}) > 0;
    }

    public boolean updateSavedAmount(long id, double newSaved) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(COL_GOAL_SAVED, newSaved);
        return db.update(TABLE_SAVINGS, v, COL_GOAL_ID + "=?",
                new String[]{String.valueOf(id)}) > 0;
    }

    public boolean deleteSavingsGoal(long id) {
        return getWritableDatabase().delete(TABLE_SAVINGS,
                COL_GOAL_ID + "=?", new String[]{String.valueOf(id)}) > 0;
    }

    public Cursor getAllSavingsGoals(long userId) {
        return getReadableDatabase().rawQuery(
                "SELECT * FROM " + TABLE_SAVINGS +
                        " WHERE " + COL_GOAL_USER_ID + "=? ORDER BY " + COL_GOAL_ID + " ASC",
                new String[]{String.valueOf(userId)});
    }

    /** Sum of saved_amount for a user. Used by SavingsActivity + ReportsActivity. */
    public double getTotalSaved(long userId) {
        return querySum(
                "SELECT SUM(" + COL_GOAL_SAVED + ") FROM " + TABLE_SAVINGS +
                        " WHERE " + COL_GOAL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
    }

    /** Sum of target_amount for a user. Used by SavingsActivity + ReportsActivity. */
    public double getTotalTarget(long userId) {
        return querySum(
                "SELECT SUM(" + COL_GOAL_TARGET + ") FROM " + TABLE_SAVINGS +
                        " WHERE " + COL_GOAL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
    }

    /** Sum of monthly_contribution for a user. Used by ReportsActivity. */
    public double getTotalMonthlyContribution(long userId) {
        return querySum(
                "SELECT SUM(" + COL_GOAL_MONTHLY + ") FROM " + TABLE_SAVINGS +
                        " WHERE " + COL_GOAL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
    }

    // ── Internal helper ──────────────────────────────────────────────
    private double querySum(String sql, String[] args) {
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        double total = 0;
        if (c != null) {
            if (c.moveToFirst() && !c.isNull(0)) total = c.getDouble(0);
            c.close();
        }
        return total;
    }
}