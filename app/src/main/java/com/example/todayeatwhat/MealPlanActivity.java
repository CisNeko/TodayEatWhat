package com.example.todayeatwhat;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.*;

public class MealPlanActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private DocumentReference planRef;
    private FirebaseUser currentUser;

    private Map<String, Map<String, String>> mealPlan = new HashMap<>();
    private List<RecipeModel> recipes = new ArrayList<>();
    private final List<String> days = Arrays.asList(
            "Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"
    );

    // UI mappings
    private final Map<String, TextView> dayTextViews = new HashMap<>();
    private final Map<String, ImageView> dayImageViews = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meal_plan);
        scheduleDailyNotification();

        // Back button
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        ImageButton btnRefresh = findViewById(R.id.btnRefreshPlan);
        btnRefresh.setOnClickListener(v -> generateRandomMealPlan());
        btnRefresh.setOnLongClickListener(v -> {
            Toast.makeText(this, "Let Clear the Fridge", Toast.LENGTH_SHORT).show();
            generateRandomMealPlanFromFridge();
            return true;
        });

        // Bind UI
        bindViews();

        // Firestore
        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // every user got unique mealPlan
        planRef = db.collection("mealPlans").document(currentUser.getUid());

        loadRecipes();
    }

    private void bindViews() {
        // Food Name
        dayTextViews.put("Monday", findViewById(R.id.mealMonday));
        dayTextViews.put("Tuesday", findViewById(R.id.mealTuesday));
        dayTextViews.put("Wednesday", findViewById(R.id.mealWednesday));
        dayTextViews.put("Thursday", findViewById(R.id.mealThursday));
        dayTextViews.put("Friday", findViewById(R.id.mealFriday));
        dayTextViews.put("Saturday", findViewById(R.id.mealSaturday));
        dayTextViews.put("Sunday", findViewById(R.id.mealSunday));

        // Food Image
        dayImageViews.put("Monday", findViewById(R.id.imgMealMonday));
        dayImageViews.put("Tuesday", findViewById(R.id.imgMealTuesday));
        dayImageViews.put("Wednesday", findViewById(R.id.imgMealWednesday));
        dayImageViews.put("Thursday", findViewById(R.id.imgMealThursday));
        dayImageViews.put("Friday", findViewById(R.id.imgMealFriday));
        dayImageViews.put("Saturday", findViewById(R.id.imgMealSaturday));
        dayImageViews.put("Sunday", findViewById(R.id.imgMealSunday));

        for (String day : days) {
            TextView tv = dayTextViews.get(day);
            if (tv != null) {
                tv.setOnClickListener(v -> showEditDialog(day));
            }
        }
    }

    /** Load user's recipes */
    private void loadRecipes() {
        db.collection("recipes")
                .whereEqualTo("userId", currentUser.getUid())
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    recipes.clear();

                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        String id = doc.getId();
                        String name = doc.getString("Name");
                        List<String> ingredients = (List<String>) doc.get("Ingredients");
                        String imageUrl = doc.getString("ImageUrl");

                        if (name != null) {
                            recipes.add(new RecipeModel(id, name, ingredients, null, imageUrl));
                        }
                    }

                    // After loading recipes, load the user's meal plan
                    loadMealPlan();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.load_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }

    /** Load saved meal plan */
    private void loadMealPlan() {
        planRef.get().addOnSuccessListener(documentSnapshot -> {
            boolean needUpdate = false;

            if (!documentSnapshot.exists()) {
                generateRandomMealPlan();
                return;
            }

            mealPlan.clear();
            for (String day : days) {
                Object obj = documentSnapshot.get(day);
                if (obj instanceof Map) {
                    Map<String, Object> map = (Map<String, Object>) obj;
                    mealPlan.put(day, toSaveMap(
                            (String) map.get("id"),
                            (String) map.get("name"),
                            (String) map.getOrDefault("imageUrl", "")
                    ));
                } else if (obj instanceof String) {
                    // old data
                    mealPlan.put(day, toSaveMap("", (String) obj, ""));
                    needUpdate = true;
                } else {
                    // not set
                    mealPlan.put(day, toSaveMap("", " - ", ""));
                    needUpdate = true;
                }
            }

            refreshUI();

            if (needUpdate) saveMealPlan();

        }).addOnFailureListener(e ->
                Toast.makeText(this, getString(R.string.load_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
        );
    }

    /** Generate random meal plan */
    private void generateRandomMealPlan() {
        mealPlan.clear();
        Random random = new Random();
        for (String day : days) {
            if (!recipes.isEmpty()) {
                RecipeModel r = recipes.get(random.nextInt(recipes.size()));
                mealPlan.put(day, toSaveMap(r.getId(), r.getName(), r.getImageUrl()));
            } else {
                mealPlan.put(day, toSaveMap("", " - ", ""));
            }
        }
        saveMealPlan();
        refreshUI();
    }

    /** Generate random meal plan based on ingredients in Fridge **/
    private void generateRandomMealPlanFromFridge() {

        // Step 1: Load fridge items from Firebase
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("fridgeItems")
            .whereEqualTo("userId", currentUser.getUid())
            .get()
            .addOnSuccessListener(querySnapshot -> {
                Set<String> fridgeSet = new HashSet<>();
                for (DocumentSnapshot doc : querySnapshot) {
                    String itemName = doc.getString("name");
                    Object useTimeObj = doc.get("useTime"); // get as Object
                    int useTime = 0;

                    if (useTimeObj instanceof Number) {
                        useTime = ((Number) useTimeObj).intValue(); // safely convert to int
                    }

                    if (itemName != null && useTime > 0) {
                        fridgeSet.add(itemName.trim().toLowerCase());
                    }
                }

                // android.util.Log.d("MealPlanDebug", "Fridge items: " + fridgeSet);

                // Step 2: Filter recipes whose all ingredients exist in fridge
                List<RecipeModel> validRecipes = new ArrayList<>();
                for (RecipeModel recipe : recipes) {
                    if (recipe.getIngredients() == null || recipe.getIngredients().isEmpty()) {
                        validRecipes.add(recipe);
                        continue;
                    }

                    boolean allInFridge = true;
                    for (String ing : recipe.getIngredients()) {
                        if (!fridgeSet.contains(ing.trim().toLowerCase())) {
                            allInFridge = false;
                            break;
                        }
                    }

                    if (allInFridge) validRecipes.add(recipe);

                }

                // Step 3: Generate meal plan only from valid recipes
                mealPlan.clear();
                Random random = new Random();
                for (String day : days) {
                    if (!validRecipes.isEmpty()) {
                        RecipeModel r = validRecipes.get(random.nextInt(validRecipes.size()));
                        mealPlan.put(day, toSaveMap(r.getId(), r.getName(), r.getImageUrl()));
                    } else {
                        mealPlan.put(day, toSaveMap("", " - ", ""));
                    }
                }

                saveMealPlan();
                refreshUI();
            })
            .addOnFailureListener(e ->
                    Toast.makeText(this, "Failed to load fridge items: " + e.getMessage(), Toast.LENGTH_SHORT).show()
            );
    }

    /** Show selection dialog for a day */
    private void showEditDialog(String day) {
        if (recipes.isEmpty()) {
            Toast.makeText(this, getString(R.string.tv_no_recipe), Toast.LENGTH_SHORT).show();
            return;
        }

        String[] recipeNames = recipes.stream().map(RecipeModel::getName).toArray(String[]::new);

        new AlertDialog.Builder(this)
                .setTitle(day)
                .setItems(recipeNames, (dialog, which) -> {
                    RecipeModel selected = recipes.get(which);
                    mealPlan.put(day, toSaveMap(selected.getId(), selected.getName(), selected.getImageUrl()));
                    saveMealPlan();
                    refreshUI();
                })
                .setNegativeButton(getString(R.string.manual_input), (d, w) -> showManualInputDialog(day))
                .setNeutralButton(getString(R.string.bt_cancel), (d, w) -> d.dismiss())
                .show();
    }

    /** Manually input recipe for a day */
    private void showManualInputDialog(String day) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint(getString(R.string.enter_recipe_name));

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.manual_plan))
                .setView(input)
                .setPositiveButton(getString(R.string.bt_save), (d, w) -> {
                    String food = input.getText().toString().trim();
                    if (!food.isEmpty()) {
                        mealPlan.put(day, toSaveMap("", food, "")); // no image for manual input
                        saveMealPlan();
                        refreshUI();
                    }
                })
                .setNegativeButton(getString(R.string.bt_cancel), (d, w) -> d.dismiss())
                .show();
    }

    /** Save meal plan to Firestore */
    private void saveMealPlan() {
        planRef.set(mealPlan)
                .addOnSuccessListener(unused ->
                        Toast.makeText(this, getString(R.string.save_success), Toast.LENGTH_SHORT).show()
                )
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.save_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }

    /** Refresh UI */
    private void refreshUI() {
        for (String day : days) {
            Map<String, String> map = mealPlan.get(day);
            if (map == null) continue;

            String name = map.get("name");
            String imageUrl = map.get("imageUrl");

            // android.util.Log.d("MealPlanDebug", "Day: " + day + ", Name: " + name + ", imageUrl: " + imageUrl);

            TextView tv = dayTextViews.get(day);
            ImageView iv = dayImageViews.get(day);

            if (tv != null) tv.setText(name != null ? name : "-");
            if (iv != null) setMealImage(iv, imageUrl);
        }
    }

    /** Load image */
    /*
    private void setMealImage(ImageView imageView, String recipeId) {
        if (recipeId == null || recipeId.isEmpty()) {
            imageView.setImageResource(R.drawable.ic_image);
            return;
        }

        SharedPreferences prefs = getSharedPreferences("RecipePrefs", MODE_PRIVATE);
        String uriStr = prefs.getString("image_" + recipeId, null);
        if (uriStr != null) {
            imageView.setImageURI(Uri.parse(uriStr));
        } else {
            imageView.setImageResource(R.drawable.ic_image);
        }
    }
    */
    private void setMealImage(ImageView imageView, String imageUrl) {
        if (imageUrl != null && !imageUrl.isEmpty()) {

            Uri uri = Uri.parse(imageUrl);

            Glide.with(this)
                    .load(uri)   // ✅ use Uri, not String
                    .placeholder(R.drawable.ic_image)
                    .error(R.drawable.ic_image)
                    .into(imageView);

        } else {
            imageView.setImageResource(R.drawable.ic_image);
        }
    }

    /** Utility to create a map for Firestore */
    private Map<String, String> toSaveMap(String id, String name, String imageUrl) {
        Map<String, String> m = new HashMap<>();
        m.put("id", id == null ? "" : id);
        m.put("name", name == null ? "-" : name);
        m.put("imageUrl", imageUrl == null ? "" : imageUrl);
        return m;
    }

    /** Schedule daily notification at 5 PM */
    private void scheduleDailyNotification() {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, NotificationTrigger.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 17);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);

        if (calendar.getTimeInMillis() < System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }

        // Set repeating alarm (every 24 hours)
        alarmManager.setRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY,
                pendingIntent
        );
    }

    /* Test Notification (send every 1 minute) */
    /*
    private void scheduleDailyNotification() {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, NotificationTrigger.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Start 10 seconds from now (for immediate test)
        long triggerTime = System.currentTimeMillis() + 10 * 1000;

        // Repeat every 1 minute (60,000 milliseconds)
        long interval = 60 * 1000;

        alarmManager.setRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                interval,
                pendingIntent
        );

        Toast.makeText(this, "🔔 Test notification scheduled every 1 minute", Toast.LENGTH_SHORT).show();
    }
    */

}
