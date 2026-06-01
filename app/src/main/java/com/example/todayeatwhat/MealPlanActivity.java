package com.example.todayeatwhat;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.*;

public class MealPlanActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private DocumentReference planRef;
    private FirebaseUser currentUser;

    private final Map<String, Map<String, String>> mealPlan = new HashMap<>();
    private final List<RecipeModel> recipes = new ArrayList<>();
    private final List<String> days = Arrays.asList("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday");
    private final Map<String, TextView> dayTextViews = new HashMap<>();
    private final Map<String, ImageView> dayImageViews = new HashMap<>();
    private int refreshCounter = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meal_plan);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, R.string.please_login_first, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        planRef = db.collection("mealPlans").document(currentUser.getUid());

        bindViews();
        loadRecipes();
        scheduleDailyNotification();
    }

    private void bindViews() {
        int[] textIds = {R.id.mealMonday, R.id.mealTuesday, R.id.mealWednesday, R.id.mealThursday, R.id.mealFriday, R.id.mealSaturday, R.id.mealSunday};
        int[] imageIds = {R.id.imgMealMonday, R.id.imgMealTuesday, R.id.imgMealWednesday, R.id.imgMealThursday, R.id.imgMealFriday, R.id.imgMealSaturday, R.id.imgMealSunday};

        for (int i = 0; i < days.size(); i++) {
            String day = days.get(i);
            TextView tv = findViewById(textIds[i]);
            dayTextViews.put(day, tv);
            dayImageViews.put(day, findViewById(imageIds[i]));
            tv.setOnClickListener(v -> showEditDialog(day));
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ImageButton btnRefresh = findViewById(R.id.btnRefreshPlan);
        btnRefresh.setOnClickListener(v -> {

            refreshCounter++;
            Log.d("REFRESH_COUNTER", "count = " + refreshCounter);

            generateRandomMealPlan(false);

            if (refreshCounter > 5) {
                showRefreshHint(v);

            }
        });
        btnRefresh.setOnLongClickListener(v -> {
            generateRandomMealPlan(true);
            return true;
        });

        ImageButton btnCalendar = findViewById(R.id.btnCalendar);

        btnCalendar.setOnClickListener(v -> {

            Intent intent =
                    new Intent(
                            MealPlanActivity.this,
                            CalendarActivity.class);

            startActivity(intent);
        });
    }

    private void loadRecipes() {
        db.collection("recipes")
                .whereEqualTo("userId", currentUser.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    recipes.clear();
                    for (QueryDocumentSnapshot doc : snapshot) {
                        recipes.add(new RecipeModel(
                                doc.getId(),
                                doc.getString("Name"),
                                (List<String>) doc.get("Ingredients"),
                                null,
                                doc.getString("ImageUrl")
                        ));
                    }
                    loadMealPlan();
                });
    }

    private void loadMealPlan() {
        planRef.get().addOnSuccessListener(doc -> {
            if (!doc.exists()) {
                generateRandomMealPlan(false);
                return;
            }

            for (String day : days) {
                Map<String, Object> data = (Map<String, Object>) doc.get(day);
                if (data != null) {
                    mealPlan.put(day, toSaveMap(
                            (String) data.get("id"),
                            (String) data.get("name"),
                            (String) data.get("imageUrl")));
                } else {
                    mealPlan.put(day, toSaveMap("", "-", ""));
                }
            }
            refreshUI();
        });
    }

    private void generateRandomMealPlan(boolean fromFridgeOnly) {
        if (fromFridgeOnly) {
            fetchFridgeAndFilter();
        } else {
            processRandomization(recipes);
        }
    }

    private void fetchFridgeAndFilter() {
        db.collection("fridgeItems")
                .whereEqualTo("userId", currentUser.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {

                    // 1️⃣ Load fridge items with remaining useTime
                    Map<String, Integer> fridgeCounts = new HashMap<>();
                    for (QueryDocumentSnapshot doc : snapshot) {
                        String name = doc.getString("name").trim().toLowerCase();
                        Long useTime = doc.getLong("useTime"); // number of times item can be used
                        if (useTime != null && useTime > 0) {
                            fridgeCounts.put(name, useTime.intValue());
                        }
                    }

                    // 2️⃣ Randomly assign meals for the week
                    Random r = new Random();
                    Map<String, Integer> tempFridge = new HashMap<>(fridgeCounts); // temp copy for this plan

                    for (String day : days) {
                        List<RecipeModel> validRecipes = new ArrayList<>();

                        for (RecipeModel recipe : recipes) {
                            if (recipe.getIngredients() == null) continue;
                            boolean canCook = true;
                            Map<String, Integer> required = new HashMap<>();

                            for (String ing : cleanList(recipe.getIngredients())) {
                                int available = tempFridge.getOrDefault(ing, 0);
                                required.put(ing, required.getOrDefault(ing, 0) + 1);
                                if (available < required.get(ing)) {
                                    canCook = false;
                                    break;
                                }
                            }

                            if (canCook) validRecipes.add(recipe);
                        }

                        if (!validRecipes.isEmpty()) {
                            RecipeModel selected = validRecipes.get(r.nextInt(validRecipes.size()));
                            mealPlan.put(day, toSaveMap(selected.getId(), selected.getName(), selected.getImageUrl()));

                            // Deduct useTime for used ingredients
                            for (String ing : cleanList(selected.getIngredients())) {
                                tempFridge.put(ing, tempFridge.get(ing) - 1);
                            }
                        } else {
                            mealPlan.put(day, toSaveMap("", "-", ""));
                        }
                    }

                    saveMealPlan();
                    refreshUI();
                });
    }
    private List<String> cleanList(List<String> list) {
        List<String> cleaned = new ArrayList<>();
        for (String s : list) cleaned.add(s.trim().toLowerCase());
        return cleaned;
    }

    private void processRandomization(List<RecipeModel> source) {
        Random r = new Random();
        for (String day : days) {
            if (!source.isEmpty()) {
                RecipeModel selection = source.get(r.nextInt(source.size()));
                mealPlan.put(day, toSaveMap(selection.getId(), selection.getName(), selection.getImageUrl()));
            } else {
                mealPlan.put(day, toSaveMap("", "-", ""));
            }
        }
        saveMealPlan();
        refreshUI();
    }

    private void showEditDialog(String day) {
        String[] names = recipes.stream().map(RecipeModel::getName).toArray(String[]::new);
        new AlertDialog.Builder(this)
                .setTitle(day)
                .setItems(names, (d, which) -> {
                    RecipeModel selected = recipes.get(which);
                    mealPlan.put(day, toSaveMap(selected.getId(), selected.getName(), selected.getImageUrl()));
                    saveMealPlan();
                    refreshUI();
                })
                .setNegativeButton(R.string.manual_input, (d, w) -> showManualInputDialog(day))
                .show();
    }

    private void showManualInputDialog(String day) {
        EditText input = new EditText(this);
        new AlertDialog.Builder(this)
                .setTitle(R.string.manual_plan)
                .setView(input)
                .setPositiveButton(R.string.bt_save, (d, w) -> {
                    String food = input.getText().toString().trim();
                    if (!food.isEmpty()) {
                        mealPlan.put(day, toSaveMap("", food, ""));
                        saveMealPlan();
                        refreshUI();
                    }
                }).show();
    }

    private void saveMealPlan() {
        planRef.set(mealPlan).addOnFailureListener(e -> Toast.makeText(this, "Save Failed", Toast.LENGTH_SHORT).show());
    }

    private void refreshUI() {
        for (String day : days) {
            Map<String, String> data = mealPlan.get(day);
            if (data == null) continue;

            TextView tv = dayTextViews.get(day);
            ImageView iv = dayImageViews.get(day);

            tv.setText(data.get("name"));

            // USE FILENAME TO URI BRIDGE
            String fileName = data.get("imageUrl");
            Glide.with(this)
                    .load(BaseRecipeActivity.getLocalUriFromFilename(this, fileName))
                    .placeholder(R.drawable.ic_image)
                    .error(R.drawable.ic_image)
                    .into(iv);
        }
    }

    private Map<String, String> toSaveMap(String id, String name, String imageUrl) {
        Map<String, String> m = new HashMap<>();
        m.put("id", id); m.put("name", name); m.put("imageUrl", imageUrl);
        return m;
    }

    private void scheduleDailyNotification() {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, NotificationTrigger.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 17);
        cal.set(Calendar.MINUTE, 0);
        if (cal.getTimeInMillis() < System.currentTimeMillis()) cal.add(Calendar.DAY_OF_MONTH, 1);

        am.setRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }

    private void showRefreshHint(View anchor) {
        TextView tooltip = new TextView(this);
        tooltip.setText("Long click can refresh based on the ingredients from your fridge");
        tooltip.setTextColor(Color.BLACK);
        tooltip.setPadding(24, 16, 24, 16);
        tooltip.setBackgroundResource(R.drawable.bg_chat_bubble_user);

        PopupWindow popupWindow = new PopupWindow(
                tooltip,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );

        popupWindow.setElevation(10f);
        popupWindow.setOutsideTouchable(false);

        popupWindow.showAsDropDown(anchor, 20, -10);

        // After 2s → allow outside touch to dismiss
        new android.os.Handler().postDelayed(() -> {
            if (popupWindow.isShowing()) {
                popupWindow.setOutsideTouchable(true);
            }
        }, 2000);

        // auto dismiss after 3 seconds
        new android.os.Handler().postDelayed(() -> {
            if (popupWindow.isShowing()) {
                popupWindow.dismiss();
                refreshCounter = 0; // reset after showing
            }
        }, 3000);
    }
}