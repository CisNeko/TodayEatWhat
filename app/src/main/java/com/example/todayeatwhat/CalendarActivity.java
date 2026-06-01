package com.example.todayeatwhat;

import static java.util.OptionalInt.empty;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.text.SimpleDateFormat;
import java.util.*;

public class CalendarActivity extends AppCompatActivity {

    private boolean isWeekMode = false;
    RecyclerView recyclerView;
    TextView tvTitle;
    ImageButton btnPrev, btnNext, btnToggle;
    LinearLayout mealCheckbox, tvDayHeader;

    Calendar current = Calendar.getInstance();
    Calendar weekStart = Calendar.getInstance();

    FirebaseFirestore db;
    FirebaseUser user;

    CalendarAdapter monthAdapter;
    WeekAdapter weekAdapter;

    List<CalendarDay> monthDays = new ArrayList<>();
    List<WeekMealModel> weekDays = new ArrayList<>();

    SimpleDateFormat keyFormat = new SimpleDateFormat("yyyy-M-d", Locale.getDefault());
    SimpleDateFormat fullFormat = new SimpleDateFormat("d/M/yyyy (EEEE)", Locale.getDefault());

    private static final String PREF_NAME = "calendar_pref";
    private static final String KEY_VIEW_MODE = "view_mode";

    CheckBox cbBreakfast, cbLunch, cbDinner;
    boolean showBreakfast = true, showLunch = true, showDinner = true;

    private static final String KEY_BREAKFAST = "show_breakfast";
    private static final String KEY_LUNCH = "show_lunch";
    private static final String KEY_DINNER = "show_dinner";

    private int refreshCounter = 0;
    private List<RecipeModel> recipes = new ArrayList<>();
    private ListenerRegistration mealListenerRegistration;

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);

        recyclerView = findViewById(R.id.calendarRecycler);
        tvTitle = findViewById(R.id.tvMonth);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        btnToggle = findViewById(R.id.btnToggleView);
        tvDayHeader = findViewById(R.id.tvDayHeader);
        mealCheckbox = findViewById(R.id.mealCheckbox);
        cbBreakfast = findViewById(R.id.cbBreakfast);
        cbLunch = findViewById(R.id.cbLunch);
        cbDinner = findViewById(R.id.cbDinner);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        db = FirebaseFirestore.getInstance();
        user = FirebaseAuth.getInstance().getCurrentUser();

        weekStart.setFirstDayOfWeek(Calendar.MONDAY);
        weekStart.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);

        monthAdapter = new CalendarAdapter(monthDays, this::openDay);
        weekAdapter = new WeekAdapter(weekDays, dateKey -> {
            if (dateKey != null && !dateKey.isEmpty()) {
                startActivity(new Intent(this, MealLogActivity.class).putExtra("date", dateKey));
            }
        });

        restoreMealFilter();
        weekAdapter.setMealVisibility(showBreakfast, showLunch, showDinner);
        restoreLastViewMode();
        fetchGlobalRecipes();

        btnToggle.setOnClickListener(v -> {
            isWeekMode = !isWeekMode;
            saveViewMode(isWeekMode ? "week" : "month");
            applyMode();
        });

        btnPrev.setOnClickListener(v -> {
            if (isWeekMode) weekStart.add(Calendar.WEEK_OF_YEAR, -1);
            else current.add(Calendar.MONTH, -1);
            applyMode();
        });

        btnNext.setOnClickListener(v -> {
            if (isWeekMode) weekStart.add(Calendar.WEEK_OF_YEAR, 1);
            else current.add(Calendar.MONTH, 1);
            applyMode();
        });

        cbBreakfast.setOnCheckedChangeListener((b, checked) -> {
            showBreakfast = checked;
            saveMealFilter();
            weekAdapter.setMealVisibility(showBreakfast, showLunch, showDinner);
        });

        cbLunch.setOnCheckedChangeListener((b, checked) -> {
            showLunch = checked;
            saveMealFilter();
            weekAdapter.setMealVisibility(showBreakfast, showLunch, showDinner);
        });

        cbDinner.setOnCheckedChangeListener((b, checked) -> {
            showDinner = checked;
            saveMealFilter();
            weekAdapter.setMealVisibility(showBreakfast, showLunch, showDinner);
        });

        ImageButton btnRefresh = findViewById(R.id.btnRefreshPlan);
        btnRefresh.setOnClickListener(v -> {
            refreshCounter++;
            v.animate().rotationBy(360).setDuration(400).start();
            generateRandomMealPlan(false);
            if (refreshCounter > 5) showRefreshHint(v);
        });

        btnRefresh.setOnLongClickListener(v -> {
            generateRandomMealPlan(true);
            return true;
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        removeMealListener();
    }

    private void applyMode() {
        if (isWeekMode) {
            tvDayHeader.setVisibility(View.GONE);
            mealCheckbox.setVisibility(View.VISIBLE);
            btnToggle.setImageResource(R.drawable.ic_calendar);
            recyclerView.setLayoutManager(new LinearLayoutManager(this));
            recyclerView.setAdapter(weekAdapter);
            loadWeek();
        } else {
            tvDayHeader.setVisibility(View.VISIBLE);
            mealCheckbox.setVisibility(View.GONE);
            btnToggle.setImageResource(R.drawable.ic_week);
            recyclerView.setLayoutManager(new GridLayoutManager(this, 7));
            recyclerView.setAdapter(monthAdapter);
            loadMonth();
        }
        updateTitle();
    }

    // ================= DATA LOADING LAYER =================

    @SuppressWarnings("unchecked")
    private void fetchGlobalRecipes() {
        db.collection("recipes").get().addOnSuccessListener(snapshot -> {
            recipes.clear();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                RecipeModel recipe = new RecipeModel(
                        doc.getId(),
                        doc.getString("Name"),
                        (List<String>) doc.get("Ingredients"),
                        doc.getString("Steps"),
                        null // Image data ignored explicitly
                );
                recipe.setCategories((List<String>) doc.get("categories"));
                recipes.add(recipe);
            }
        }).addOnFailureListener(e -> Log.e("FIRESTORE", "Error pulling complete listing collection", e));
    }

    private void loadMonth() {
        monthDays.clear();

        // Create a clone to manipulate without changing the global "current" calendar
        Calendar temp = (Calendar) current.clone();
        temp.set(Calendar.DAY_OF_MONTH, 1);

        // Calculate how many days from the previous month to show
        // Sunday = 1, Monday = 2... Saturday = 7
        // If Month starts on Friday (6), and we want to start from Sunday: 6 - 1 = 5 leading days
        int dayOfWeekOfFirst = temp.get(Calendar.DAY_OF_WEEK);
        int leadingEmptyDays = dayOfWeekOfFirst - 1;

        // 1. Add Previous Month's trailing days
        if (leadingEmptyDays > 0) {
            Calendar prevMonth = (Calendar) temp.clone();
            prevMonth.add(Calendar.MONTH, -1);
            int maxDaysInPrev = prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH);

            for (int i = leadingEmptyDays - 1; i >= 0; i--) {
                prevMonth.set(Calendar.DAY_OF_MONTH, maxDaysInPrev - i);
                CalendarDay day = new CalendarDay(keyFormat.format(prevMonth.getTime()), maxDaysInPrev - i);
                day.isCurrentMonth = false; // Add a boolean flag to your CalendarDay model
                monthDays.add(day);
            }
        }

        // 2. Add Current Month's days
        int max = current.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int i = 1; i <= max; i++) {
            temp.set(Calendar.DAY_OF_MONTH, i);
            CalendarDay day = new CalendarDay(keyFormat.format(temp.getTime()), i);
            day.isCurrentMonth = true;
            monthDays.add(day);
        }

        monthAdapter.notifyDataSetChanged();
        loadMonthMeals();
    }

    private void loadMonthMeals() {
        if (user == null) return;
        removeMealListener();
        mealListenerRegistration = db.collection("mealPlans").document(user.getUid()).collection("dates")
                .addSnapshotListener((snap, e) -> {
                    if (snap == null) return;

                    // STEP 1: Crucial Reset! Clear ALL dots for ALL days first.
                    for (CalendarDay day : monthDays) {
                        day.hasBreakfast = false;
                        day.hasLunch = false;
                        day.hasDinner = false;
                    }

                    // STEP 2: Only turn on the dots that ACTUALLY exist in Firestore right now
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        String docId = doc.getId(); // e.g., "2026-6-1"

                        for (CalendarDay day : monthDays) {
                            if (day.date != null && day.date.equals(docId)) {
                                // Extract values safely
                                String breakfastName = extractMealName(doc.get("breakfast"));
                                String lunchName = extractMealName(doc.get("lunch"));
                                String dinnerName = extractMealName(doc.get("dinner"));

                                // Only set to true if the meal name is not null, not empty, and not "-"
                                day.hasBreakfast = (breakfastName != null && !breakfastName.trim().isEmpty() && !breakfastName.equals("-"));
                                day.hasLunch = (lunchName != null && !lunchName.trim().isEmpty() && !lunchName.equals("-"));
                                day.hasDinner = (dinnerName != null && !dinnerName.trim().isEmpty() && !dinnerName.equals("-"));

                                break; // Found the day, stop looking through the inner loop for this document
                            }
                        }
                    }
                    // STEP 3: Tell the adapter to refresh the UI with clean data
                    monthAdapter.notifyDataSetChanged();
                });
    }

    private void loadWeek() {
        weekDays.clear();
        Calendar temp = (Calendar) weekStart.clone();
        for (int i = 0; i < 7; i++) {
            WeekMealModel m = new WeekMealModel();
            m.dateKey = keyFormat.format(temp.getTime());
            m.dateTitle = fullFormat.format(temp.getTime());
            weekDays.add(m);
            temp.add(Calendar.DAY_OF_MONTH, 1);
        }
        weekAdapter.notifyDataSetChanged();
        loadWeekMeals();
    }

    private void loadWeekMeals() {
        if (user == null) return;
        removeMealListener();
        mealListenerRegistration = db.collection("mealPlans").document(user.getUid()).collection("dates")
                .addSnapshotListener((snap, e) -> {
                    if (snap == null) return;
                    for (WeekMealModel m : weekDays) { m.breakfast = ""; m.lunch = ""; m.dinner = ""; }
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        for (WeekMealModel m : weekDays) {
                            if (m.dateKey.equals(doc.getId())) {
                                m.breakfast = extractMealName(doc.get("breakfast"));
                                m.lunch = extractMealName(doc.get("lunch"));
                                m.dinner = extractMealName(doc.get("dinner"));
                            }
                        }
                    }
                    weekAdapter.notifyDataSetChanged();
                });
    }

    // ================= DYNAMIC CATEGORY FILTER RANDOMIZER =================

    private void generateRandomMealPlan(boolean fromFridgeOnly) {
        if (!cbBreakfast.isChecked() && !cbLunch.isChecked() && !cbDinner.isChecked()) {
            Toast.makeText(this, "Please check at least one meal category checkbox above", Toast.LENGTH_SHORT).show();
            return;
        }
        if (fromFridgeOnly) fetchFridgeAndFilter();
        else processRandomization();
    }

    private void processRandomization() {
        Random r = new Random();
        Map<String, Map<String, Object>> weeklyPlan = new HashMap<>();
        List<String> targetDays = getCurrentWeekDateKeys();

        List<RecipeModel> bPool = filterPoolByCategory("breakfast");
        List<RecipeModel> lPool = filterPoolByCategory("lunch");
        List<RecipeModel> dPool = filterPoolByCategory("dinner");

        for (String day : targetDays) {
            Map<String, Object> daily = new HashMap<>();

            // Assign only to slots where layout checkboxes match true conditions
            if (cbBreakfast.isChecked() && !bPool.isEmpty()) daily.put("breakfast", toSaveMap(bPool.get(r.nextInt(bPool.size()))));
            if (cbLunch.isChecked() && !lPool.isEmpty()) daily.put("lunch", toSaveMap(lPool.get(r.nextInt(lPool.size()))));
            if (cbDinner.isChecked() && !dPool.isEmpty()) daily.put("dinner", toSaveMap(dPool.get(r.nextInt(dPool.size()))));

            if (!daily.isEmpty()) weeklyPlan.put(day, daily);
        }
        saveMealPlanBatch(weeklyPlan);
    }

    private void fetchFridgeAndFilter() {
        db.collection("fridgeItems").whereEqualTo("userId", user.getUid()).get().addOnSuccessListener(snapshot -> {
            Map<String, Integer> tempFridge = new HashMap<>();
            for (QueryDocumentSnapshot doc : snapshot) {
                String name = doc.getString("name");
                Long useTime = doc.getLong("useTime");
                if (name != null && useTime != null && useTime > 0) {
                    tempFridge.put(name.trim().toLowerCase(), useTime.intValue());
                }
            }

            Map<String, Map<String, Object>> weeklyPlan = new HashMap<>();
            List<String> targetDays = getCurrentWeekDateKeys();
            List<RecipeModel> bPool = filterPoolByCategory("breakfast");
            List<RecipeModel> lPool = filterPoolByCategory("lunch");
            List<RecipeModel> dPool = filterPoolByCategory("dinner");

            for (String day : targetDays) {
                Map<String, Object> daily = new HashMap<>();
                if (cbBreakfast.isChecked()) daily.put("breakfast", findAndDeduct(bPool, tempFridge));
                if (cbLunch.isChecked()) daily.put("lunch", findAndDeduct(lPool, tempFridge));
                if (cbDinner.isChecked()) daily.put("dinner", findAndDeduct(dPool, tempFridge));

                if (!daily.isEmpty()) weeklyPlan.put(day, daily);
            }
            saveMealPlanBatch(weeklyPlan);
        });
    }

    private Map<String, Object> findAndDeduct(List<RecipeModel> pool, Map<String, Integer> fridge) {
        List<RecipeModel> valid = new ArrayList<>();
        for (RecipeModel res : pool) {
            if (res.getIngredients() == null) continue;
            boolean canAssemble = true;
            for (String ing : res.getIngredients()) {
                if (fridge.getOrDefault(ing.toLowerCase().trim(), 0) <= 0) { canAssemble = false; break; }
            }
            if (canAssemble) valid.add(res);
        }

        if (valid.isEmpty()) return toSaveMap(null); // Emits safe blank indicator placeholder maps

        RecipeModel pick = valid.get(new Random().nextInt(valid.size()));
        for (String ing : pick.getIngredients()) {
            String s = ing.toLowerCase().trim();
            fridge.put(s, fridge.get(s) - 1);
        }
        return toSaveMap(pick);
    }

    private void saveMealPlanBatch(Map<String, Map<String, Object>> data) {
        if (user == null || data.isEmpty()) return;
        WriteBatch batch = db.batch();
        for (Map.Entry<String, Map<String, Object>> entry : data.entrySet()) {
            batch.set(db.collection("mealPlans")
                    .document(user.getUid())
                    .collection("dates")
                    .document(entry.getKey()), entry.getValue(), com.google.firebase.firestore.SetOptions.merge());
        }
        batch.commit().addOnSuccessListener(aVoid ->
                Toast.makeText(this, "Weekly plan randomized successfully!", Toast.LENGTH_SHORT).show()
        ).addOnFailureListener(e ->
                Toast.makeText(this, "Failed to write modifications to batch layout.", Toast.LENGTH_SHORT).show()
        );
    }

    private List<RecipeModel> filterPoolByCategory(String cat) {
        List<RecipeModel> pool = new ArrayList<>();
        for (RecipeModel r : recipes) {
            if (r.getCategories() != null) {
                for (String categoryString : r.getCategories()) {
                    if (categoryString.trim().toLowerCase().equals(cat.trim().toLowerCase())) {
                        pool.add(r);
                        break;
                    }
                }
            }
        }
        return pool;
    }

    private Map<String, Object> toSaveMap(RecipeModel model) {
        Map<String, Object> map = new HashMap<>();
        map.put("recipeId", model != null ? model.getId() : "");
        map.put("name", model != null ? model.getName() : "-");
        return map;
    }

    // ================= UI PLUMBING INTERFACES =================

    private void updateTitle() {
        if (isWeekMode) {
            Calendar end = (Calendar) weekStart.clone(); end.add(Calendar.DAY_OF_MONTH, 6);
            String startMonth = weekStart.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault());
            String endMonth = end.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault());
            int startYear = weekStart.get(Calendar.YEAR);
            int endYear = end.get(Calendar.YEAR);

            if (weekStart.get(Calendar.MONTH) == end.get(Calendar.MONTH) && startYear == endYear) {
                tvTitle.setText(startMonth + " " + startYear);
            } else {
                tvTitle.setText(startMonth + " " + startYear + " - " + endMonth + " " + endYear);
            }
        } else {
            tvTitle.setText(current.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault()) + " " + current.get(Calendar.YEAR));
        }
    }

    private String extractMealName(Object obj) {
        if (obj instanceof Map) return (String) ((Map) obj).get("name");
        if (obj instanceof String) return (String) obj;
        return null;
    }

    private List<String> getCurrentWeekDateKeys() {
        List<String> keys = new ArrayList<>();
        Calendar temp = (Calendar) weekStart.clone();
        for (int i = 0; i < 7; i++) { keys.add(keyFormat.format(temp.getTime())); temp.add(Calendar.DAY_OF_MONTH, 1); }
        return keys;
    }

    private void removeMealListener() { if (mealListenerRegistration != null) { mealListenerRegistration.remove(); mealListenerRegistration = null; } }
    private void saveMealFilter() { getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().putBoolean(KEY_BREAKFAST, showBreakfast).putBoolean(KEY_LUNCH, showLunch).putBoolean(KEY_DINNER, showDinner).apply(); }

    private void restoreMealFilter() {
        SharedPreferences p = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        showBreakfast = p.getBoolean(KEY_BREAKFAST, true);
        showLunch = p.getBoolean(KEY_LUNCH, true);
        showDinner = p.getBoolean(KEY_DINNER, true);
        cbBreakfast.setChecked(showBreakfast);
        cbLunch.setChecked(showLunch);
        cbDinner.setChecked(showDinner);
    }

    private void saveViewMode(String m) { getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().putString(KEY_VIEW_MODE, m).apply(); }
    private void restoreLastViewMode() { isWeekMode = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getString(KEY_VIEW_MODE, "month").equals("week"); applyMode(); }
    private void showRefreshHint(View v) { Snackbar.make(v, "Hold for Fridge-based plan!", Snackbar.LENGTH_SHORT).show(); }

    private void openDay(String date) {
        if (date == null || date.isEmpty()) return;

        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.bottom_meal_preview, null);
        sheet.setContentView(view);

        TextView tvDate = view.findViewById(R.id.tvDate);
        TextView tvB = view.findViewById(R.id.tvBreakfast);
        TextView tvL = view.findViewById(R.id.tvLunch);
        TextView tvD = view.findViewById(R.id.tvDinner);
        Button btn = view.findViewById(R.id.btnEdit);

        tvDate.setText(date);

        db.collection("mealPlans")
                .document(user.getUid())
                .collection("dates")
                .document(date)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        tvB.setText(empty(extractMealName(doc.get("breakfast"))));
                        tvL.setText(empty(extractMealName(doc.get("lunch"))));
                        tvD.setText(empty(extractMealName(doc.get("dinner"))));
                    } else {
                        tvB.setText("-");
                        tvL.setText("-");
                        tvD.setText("-");
                    }
                });

        btn.setOnClickListener(v -> {
            sheet.dismiss();
            startActivity(new Intent(this, MealLogActivity.class).putExtra("date", date));
        });

        sheet.show();
    }

    private String empty(String s) {
        return (s == null || s.trim().isEmpty()) ? "-" : s;
    }
}