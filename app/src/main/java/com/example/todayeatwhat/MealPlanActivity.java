package com.example.todayeatwhat;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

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
        btnRefresh.setOnClickListener(v -> generateRandomMealPlan(false));
        btnRefresh.setOnLongClickListener(v -> {
            generateRandomMealPlan(true);
            return true;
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
                    Set<String> fridgeItems = new HashSet<>();
                    snapshot.forEach(doc -> {
                        if (doc.getLong("useTime") != null && doc.getLong("useTime") > 0) {
                            fridgeItems.add(doc.getString("name").trim().toLowerCase());
                        }
                    });

                    List<RecipeModel> validRecipes = new ArrayList<>();
                    for (RecipeModel r : recipes) {
                        if (r.getIngredients() == null || fridgeItems.containsAll(cleanList(r.getIngredients()))) {
                            validRecipes.add(r);
                        }
                    }
                    processRandomization(validRecipes);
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
}