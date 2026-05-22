package com.example.salaryplanner;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import com.example.salaryplanner.BuildConfig;

public class AiSuggestionHelper {

    public interface OnSuggestionListener {
        void onSuccess(String suggestion);
        void onError(String error);
    }

    // FIX 1: Read API key from BuildConfig instead of hardcoding it
    private static final String API_KEY = BuildConfig.ANTHROPIC_API_KEY;
    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final MediaType JSON  = MediaType.get("application/json");

    // FIX 4: Reuse a single OkHttpClient instance across all calls
    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient();

    // FIX 5: Helper to post callbacks back to the main (UI) thread
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public static void getSuggestions(Context context, OnSuggestionListener listener) {

        // ── 1. Load salary & budget settings ──────────────────────────
        SharedPreferences prefs = context.getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);

        // FIX 2: Read salary as Float (SharedPreferences has no Double support).
        //        Make sure you save it with putFloat() wherever salary is stored.
// AFTER - safely handles both String and Float
        double salary;
        try {
            salary = prefs.getFloat("salaryAmount", 0f);
        } catch (ClassCastException e) {
            String raw = prefs.getString("salaryAmount", "0");
            try { salary = Double.parseDouble(raw); } catch (NumberFormatException ex) { salary = 0; }
        }        int needsPct     = prefs.getInt("percentNeeds",   50);
        int wantsPct     = prefs.getInt("percentWants",   30);
        int savingsPct   = prefs.getInt("percentSavings", 20);

        double needsBudget   = salary * needsPct   / 100.0;
        double wantsBudget   = salary * wantsPct   / 100.0;
        double savingsBudget = salary * savingsPct / 100.0;

        // ── 2. Load bills from DB ──────────────────────────────────────
        DatabaseHelper db = new DatabaseHelper(context);
        long userId = prefs.getLong("loggedInUserId", -1);

        double totalPaidNeeds   = db.getPaidTotalByCategory(userId, "Needs");
        double totalPaidWants   = db.getPaidTotalByCategory(userId, "Wants");
        double totalPaidSavings = db.getPaidTotalByCategory(userId, "Savings");

        double remainingNeeds   = needsBudget   - totalPaidNeeds;
        double remainingWants   = wantsBudget   - totalPaidWants;
        double remainingSavings = savingsBudget - totalPaidSavings;
        double totalExpenses    = totalPaidNeeds + totalPaidWants;
        double remainingBalance = salary - totalExpenses - totalPaidSavings;

        // Spend ratios (0.0 – 1.0+, can exceed 1.0 if overspent)
        double needsRatio   = needsBudget   > 0 ? totalPaidNeeds   / needsBudget   : 0;
        double wantsRatio   = wantsBudget   > 0 ? totalPaidWants   / wantsBudget   : 0;
        double savingsRatio = savingsBudget > 0 ? totalPaidSavings / savingsBudget : 0;

        // Unpaid bills detail
        Cursor cursor = db.getAllBills(userId);
        int    unpaidCount  = 0;
        double unpaidTotal  = 0;
        StringBuilder unpaidDetail = new StringBuilder();

        if (cursor != null) {
            while (cursor.moveToNext()) {
                String  name   = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_NAME));
                double  amount = cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_AMOUNT));
                String  cat    = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_CATEGORY));
                boolean paid   = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_IS_PAID)) == 1;
                if (!paid) {
                    unpaidCount++;
                    unpaidTotal += amount;
                    unpaidDetail.append("  • ").append(name)
                            .append(" [").append(cat).append("]")
                            .append(": ₱").append(String.format("%.2f", amount)).append("\n");
                }
            }
            cursor.close();
        }

        // ── 3. Build a context-aware status string ─────────────────────
        StringBuilder status = new StringBuilder();

        if (needsRatio > 1.0)
            status.append("⚠️ OVERSPENT on Needs by ₱").append(String.format("%.2f", -remainingNeeds)).append(". ");
        else if (needsRatio >= 0.85)
            status.append("🔶 Needs budget is ").append((int)(needsRatio*100)).append("% used — nearing limit. ");
        else
            status.append("✅ Needs spending is healthy at ").append((int)(needsRatio*100)).append("%. ");

        if (wantsRatio > 1.0)
            status.append("⚠️ OVERSPENT on Wants by ₱").append(String.format("%.2f", -remainingWants)).append(". ");
        else if (wantsRatio >= 0.85)
            status.append("🔶 Wants budget is ").append((int)(wantsRatio*100)).append("% used — nearing limit. ");
        else
            status.append("✅ Wants spending is at ").append((int)(wantsRatio*100)).append("%. ");

        if (savingsRatio >= 1.0)
            status.append("🎉 Savings goal fully met! ");
        else if (savingsRatio >= 0.5)
            status.append("💰 Savings at ").append((int)(savingsRatio*100)).append("% of goal. ");
        else
            status.append("⚡ Savings only at ").append((int)(savingsRatio*100)).append("% of goal — needs attention. ");

        // ── 4. Build the prompt ────────────────────────────────────────
        String prompt =
                "You are a friendly, empathetic personal finance coach for a Filipino user. " +
                        "Analyze the data below and give exactly 3 personalized, actionable tips. " +
                        "Be specific — mention actual peso amounts when relevant. " +
                        "Be warm and encouraging, never harsh. Keep each tip to 2 sentences max. " +
                        "Format your response as a numbered list (1. 2. 3.) with NO extra headers or intro text.\n\n" +

                        "=== FINANCIAL SNAPSHOT ===\n" +
                        "Monthly Salary: ₱" + String.format("%.2f", salary) + "\n\n" +

                        "BUDGET vs ACTUAL SPENDING:\n" +
                        "  Needs   — Budget: ₱" + String.format("%.2f", needsBudget)
                        + " | Spent: ₱" + String.format("%.2f", totalPaidNeeds)
                        + " | Remaining: ₱" + String.format("%.2f", remainingNeeds) + "\n" +
                        "  Wants   — Budget: ₱" + String.format("%.2f", wantsBudget)
                        + " | Spent: ₱" + String.format("%.2f", totalPaidWants)
                        + " | Remaining: ₱" + String.format("%.2f", remainingWants) + "\n" +
                        "  Savings — Budget: ₱" + String.format("%.2f", savingsBudget)
                        + " | Saved: ₱"  + String.format("%.2f", totalPaidSavings)
                        + " | Remaining: ₱" + String.format("%.2f", remainingSavings) + "\n\n" +

                        "OVERALL BALANCE: ₱" + String.format("%.2f", remainingBalance)
                        + (remainingBalance < 0 ? " (OVERSPENT ⚠️)" : " (surplus)") + "\n\n" +

                        "UNPAID BILLS: " + unpaidCount + " bill(s) totalling ₱" + String.format("%.2f", unpaidTotal) + "\n" +
                        (unpaidDetail.length() > 0 ? unpaidDetail.toString() : "  None\n") + "\n" +

                        "STATUS SUMMARY: " + status.toString() + "\n\n" +

                        "=== YOUR TASK ===\n" +
                        "Give 3 specific tips based on the data above. " +
                        "If there is overspending, address it directly. " +
                        "If savings are low, suggest a realistic amount to redirect. " +
                        "If unpaid bills are high, suggest a priority order. " +
                        "Do NOT give generic advice — every tip must reference the actual numbers above.";

        // ── 5. Call the API ────────────────────────────────────────────
        try {
            JSONObject message = new JSONObject();
            message.put("role", "user");
            message.put("content", prompt);

            JSONArray messages = new JSONArray();
            messages.put(message);

            JSONObject body = new JSONObject();
            body.put("model", "claude-sonnet-4-20250514");
            body.put("max_tokens", 400);
            body.put("messages", messages);

            Request request = new Request.Builder()
                    .url(API_URL)
                    .post(RequestBody.create(body.toString(), JSON))
                    .addHeader("x-api-key", API_KEY)
                    .addHeader("anthropic-version", "2023-06-01")
                    .addHeader("content-type", "application/json")
                    .build();

            // FIX 4: Use the shared client, not a new instance
            HTTP_CLIENT.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    // FIX 5: Deliver error on the main thread so callers can update UI safely
                    MAIN_HANDLER.post(() -> listener.onError("Network error: " + e.getMessage()));
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    // FIX 3: Null-check the response body before calling .string()
                    if (response.body() == null) {
                        MAIN_HANDLER.post(() -> listener.onError("Empty response from server."));
                        return;
                    }
                    try {
                        String responseBody = response.body().string();
                        JSONObject json     = new JSONObject(responseBody);
                        String text         = json.getJSONArray("content")
                                .getJSONObject(0)
                                .getString("text");
                        // FIX 5: Deliver success on the main thread
                        MAIN_HANDLER.post(() -> listener.onSuccess(text.trim()));
                    } catch (Exception e) {
                        MAIN_HANDLER.post(() -> listener.onError("Could not parse AI response."));
                    }
                }
            });

        } catch (Exception e) {
            listener.onError("Failed to build request: " + e.getMessage());
        }
    }
}