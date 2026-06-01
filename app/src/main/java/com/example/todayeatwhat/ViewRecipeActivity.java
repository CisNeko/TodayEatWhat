package com.example.todayeatwhat;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Html;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ViewRecipeActivity extends AppCompatActivity {

    private boolean selectMode = false;
    private RecyclerView recyclerView;
    private RecipeAdapter adapter;
    private List<RecipeModel> recipeList, filteredList;
    private FirebaseFirestore db;
    private TextView tvEmpty;
    private ActivityResultLauncher<Intent> detailLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_recipe);

        selectMode = getIntent().getBooleanExtra("mode_select", false);

        // 1️⃣ Views
        recyclerView = findViewById(R.id.recyclerViewRecipes);
        tvEmpty = findViewById(R.id.tvEmpty);
        SearchView searchView = findViewById(R.id.searchView);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // 2️⃣ Data init
        recipeList = new ArrayList<>();
        filteredList = new ArrayList<>();

        // 3️⃣ Adapter FIRST
        adapter = new RecipeAdapter(this, filteredList);
        recyclerView.setAdapter(adapter);

        db = FirebaseFirestore.getInstance();

        // 4️⃣ Activity Result Launcher
        detailLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        loadRecipes(); // 🔥 refresh after delete/updates
                    }
                }
        );

        // 5️⃣ Open detail from adapter
        adapter.setOnItemClickListener(recipe -> {
            Intent intent = new Intent(this, ViewRecipeDetailActivity.class);
            intent.putExtra("id", recipe.getId());
            intent.putExtra("name", recipe.getName());
            intent.putExtra("steps", recipe.getSteps());
            intent.putExtra("imageUrl", recipe.getImageUrl());

            intent.putStringArrayListExtra(
                    "categories",
                    new ArrayList<>(recipe.getCategories())
            );

            intent.putStringArrayListExtra(
                    "ingredients",
                    new ArrayList<>(recipe.getIngredients())
            );

            detailLauncher.launch(intent);
        });

        // 6️⃣ Guest check
        SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);
        if (prefs.getBoolean("isGuest", false)) {
            showEmptyMessage();
        } else {
            loadRecipes(); // Runs full pipeline: fetch -> calculate cooks -> display
        }

        // 7️⃣ UI listeners
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        tvEmpty.setOnClickListener(v ->
                startActivity(new Intent(this, AddRecipeActivity.class))
        );

        adapter.setShowCookButton(selectMode);
        adapter.setOnCookClickListener(recipe -> {
            if (selectMode) {
                saveToTodayMeal(recipe);

                Intent result = new Intent();
                result.putExtra("selected_recipe_name", recipe.getName());
                setResult(RESULT_OK, result);
                finish();
            } else {
                showDayPickerDialog(recipe);
            }
        });

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                filter(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filter(newText);
                return true;
            }
        });
    }

    // ================= LOAD DATA & INTEGRATED COUNTS =================

    @SuppressWarnings("unchecked")
    private void loadRecipes() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            showEmptyMessage();
            return;
        }

        db.collection("recipes")
                .whereEqualTo("userId", uid)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<RecipeModel> freshRecipes = new ArrayList<>();

                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        RecipeModel recipe = new RecipeModel(
                                doc.getId(),
                                doc.getString("Name"),
                                (List<String>) doc.get("Ingredients"),
                                doc.getString("Steps"),
                                doc.getString("ImageUrl")
                        );

                        List<String> cats = (List<String>) doc.get("categories");
                        recipe.setCategories(cats != null ? cats : new ArrayList<>());

                        // Explicitly reset cook counts on reload to prevent accidental doubling
                        recipe.setCookCount(0);

                        freshRecipes.add(recipe);
                    }

                    // Calculate cooking statistics directly before finalizing UI updates 📈
                    calculateCookCounts(uid, freshRecipes);
                })
                .addOnFailureListener(e -> showEmptyMessage());
    }

    private void calculateCookCounts(String uid, List<RecipeModel> recipeListFromDB) {
        db.collection("mealPlans")
                .document(uid)
                .collection("dates")
                .get()
                .addOnSuccessListener(dateSnapshots -> {
                    for (DocumentSnapshot dateDoc : dateSnapshots.getDocuments()) {
                        checkSlotForCount(dateDoc.get("breakfast"), recipeListFromDB);
                        checkSlotForCount(dateDoc.get("lunch"), recipeListFromDB);
                        checkSlotForCount(dateDoc.get("dinner"), recipeListFromDB);
                    }

                    // Alphabetize collection for presentation consistency
                    Collections.sort(recipeListFromDB,
                            (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

                    // Transfer to Master reference datasets safely
                    recipeList.clear();
                    recipeList.addAll(recipeListFromDB);

                    updateList(recipeList);
                })
                .addOnFailureListener(e -> {
                    // Fallback baseline: present alphabetized list even if frequencies fail to load
                    Collections.sort(recipeListFromDB,
                            (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                    recipeList.clear();
                    recipeList.addAll(recipeListFromDB);
                    updateList(recipeList);
                });
    }

    @SuppressWarnings("unchecked")
    private void checkSlotForCount(Object slotObj, List<RecipeModel> targetRecipes) {
        if (slotObj instanceof Map) {
            Map<String, Object> mealMap = (Map<String, Object>) slotObj;

            // Checking both potential database formats ("id" vs "recipeId") for robustness
            String recipeId = (String) mealMap.get("id");
            if (recipeId == null || recipeId.isEmpty()) {
                recipeId = (String) mealMap.get("recipeId");
            }

            if (recipeId != null && !recipeId.isEmpty()) {
                for (RecipeModel recipe : targetRecipes) {
                    if (recipe.getId().equals(recipeId)) {
                        recipe.setCookCount(recipe.getCookCount() + 1);
                        break;
                    }
                }
            }
        }
    }

    // ================= FILTER =================

    private void filter(String text) {
        List<RecipeModel> temp = new ArrayList<>();
        for (RecipeModel r : recipeList) {
            String name = r.getName() != null ? r.getName() : "";
            String steps = r.getSteps() != null ? r.getSteps() : "";
            String ingredients = r.getIngredients() != null ? r.getIngredients().toString() : "";
            String categories = r.getCategories() != null ? r.getCategories().toString() : "";

            String content = (name + steps + ingredients + categories).toLowerCase();

            if (content.contains(text.toLowerCase())) {
                temp.add(r);
            }
        }
        updateList(temp);
    }

    // ================= UPDATE UI =================

    private void updateList(List<RecipeModel> list) {
        filteredList.clear();
        filteredList.addAll(list);
        adapter.notifyDataSetChanged();

        boolean empty = filteredList.isEmpty();
        recyclerView.setVisibility(empty ? View.GONE : View.VISIBLE);
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void showEmptyMessage() {
        recyclerView.setVisibility(View.GONE);
        tvEmpty.setVisibility(View.VISIBLE);
        tvEmpty.setText(R.string.tv_no_recipe);
    }

    // ================= MEAL PLAN =================

    private void showDayPickerDialog(RecipeModel recipe) {
        String[] days = {
                getString(R.string.Monday),
                getString(R.string.Tuesday),
                getString(R.string.Wednesday),
                getString(R.string.Thursday),
                getString(R.string.Friday),
                getString(R.string.Saturday),
                getString(R.string.Sunday)
        };

        new AlertDialog.Builder(this)
                .setTitle(R.string.tv_choose_a_day)
                .setItems(days, (d, which) ->
                        addToMealPlan(recipe, days[which]))
                .show();
    }

    private void addToMealPlan(RecipeModel recipe, String day) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        Map<String, Object> meal = new HashMap<>();
        meal.put(day, new HashMap<String, String>() {{
            put("id", recipe.getId());
            put("name", recipe.getName());
            put("imageUrl", recipe.getImageUrl());
        }});

        db.collection("mealPlans")
                .document(uid)
                .set(meal, SetOptions.merge())
                .addOnSuccessListener(v -> {
                    Toast.makeText(this, "Added to " + day, Toast.LENGTH_SHORT).show();
                    checkIngredients(recipe, uid);
                });
    }

    // ================= FRIDGE CHECK =================

    private void checkIngredients(RecipeModel recipe, String uid) {
        if (recipe.getIngredients() == null) return;

        for (String ing : recipe.getIngredients()) {
            db.collection("fridgeItems")
                    .whereEqualTo("userId", uid)
                    .whereEqualTo("name", ing)
                    .get()
                    .addOnSuccessListener(q -> {
                        if (q.isEmpty()) {
                            showMissingIngredientDialog(ing, uid);
                        } else {
                            for (DocumentSnapshot doc : q.getDocuments()) {
                                Long useTime = doc.getLong("useTime");
                                if (useTime == null || useTime == 0) {
                                    showMissingIngredientDialog(ing, uid);
                                }
                            }
                        }
                    });
        }
    }

    private void showMissingIngredientDialog(String ing, String uid) {
        String msg = getString(R.string.no_ingredient_add_to_list,
                "<font color='red'>" + ing + "</font>");

        new AlertDialog.Builder(this)
                .setTitle(R.string.item_not_found)
                .setMessage(Html.fromHtml(msg, Html.FROM_HTML_MODE_LEGACY))
                .setPositiveButton(R.string.bt_yes, (d, w) ->
                        addToGroceryList(ing, uid))
                .setNegativeButton(R.string.bt_no, null)
                .show();
    }

    @SuppressWarnings("unchecked")
    private void addToGroceryList(String ing, String uid) {
        DocumentReference docRef = db.collection("groceryLists").document(uid);

        docRef.get().addOnSuccessListener(doc -> {
            List<Map<String, Object>> items;

            if (doc.exists() && doc.contains("items")) {
                items = (List<Map<String, Object>>) doc.get("items");
            } else {
                items = new ArrayList<>();
            }

            for (Map<String, Object> item : items) {
                Object name = item.get("name");
                if (name != null && ing.equalsIgnoreCase(name.toString())) {
                    return; // Prevent adding duplicates
                }
            }

            Map<String, Object> newItem = new HashMap<>();
            newItem.put("name", ing);
            newItem.put("checked", false);
            items.add(newItem);

            Map<String, Object> update = new HashMap<>();
            update.put("items", items);

            docRef.set(update, SetOptions.merge());
        });
    }

    // ================= SAVE TO TODAY MEAL PLAN =================

    private void saveToTodayMeal(RecipeModel recipe) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        java.text.SimpleDateFormat sdf =
                new java.text.SimpleDateFormat("yyyy-M-d", java.util.Locale.getDefault());
        String todayKey = sdf.format(new java.util.Date());

        Map<String, Object> recipePayload = new HashMap<>();
        recipePayload.put("id", recipe.getId()); // Match standard sub-object key parameters
        recipePayload.put("recipeId", recipe.getId());
        recipePayload.put("name", recipe.getName());
        if (recipe.getImageUrl() != null) {
            recipePayload.put("imageUrl", recipe.getImageUrl());
        }

        List<String> categories = recipe.getCategories();

        if (categories != null && !categories.isEmpty()) {
            for (String cat : categories) {
                String sanitizedSlot = cat.toLowerCase().trim();

                if ("breakfast".equals(sanitizedSlot) || "lunch".equals(sanitizedSlot) || "dinner".equals(sanitizedSlot)) {
                    Map<String, Object> finalPayload = new HashMap<>();
                    finalPayload.put(sanitizedSlot, recipePayload);

                    db.collection("mealPlans")
                            .document(uid)
                            .collection("dates")
                            .document(todayKey)
                            .set(finalPayload, SetOptions.merge());
                }
            }
        } else {
            Map<String, Object> finalPayload = new HashMap<>();
            finalPayload.put("lunch", recipePayload);

            db.collection("mealPlans")
                    .document(uid)
                    .collection("dates")
                    .document(todayKey)
                    .set(finalPayload, SetOptions.merge());
        }
    }
}