package com.example.todayeatwhat;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Html;
import android.text.TextUtils;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ViewRecipeActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private RecipeAdapter adapter;
    private List<RecipeModel> recipeList;
    private List<RecipeModel> filteredList;
    private FirebaseFirestore db;
    private SearchView searchView;
    private TextView tvEmpty; // ✅ TextView for "No Recipe Found"

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_recipe);

        recyclerView = findViewById(R.id.recyclerViewRecipes);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        searchView = findViewById(R.id.searchView);
        tvEmpty = findViewById(R.id.tvEmpty); // Make sure you add this TextView in your XML

        recipeList = new ArrayList<>();
        filteredList = new ArrayList<>();
        adapter = new RecipeAdapter(this, filteredList);
        recyclerView.setAdapter(adapter);

        db = FirebaseFirestore.getInstance();

        SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);
        boolean isGuest = prefs.getBoolean("isGuest", false);

        if (isGuest) {
            // ✅ Guest mode — skip Firebase
            showEmptyMessage();
        } else {
            // ✅ Logged-in user — load recipes from Firebase
            loadRecipes();
        }

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(ViewRecipeActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        adapter.setOnCookClickListener(recipe -> {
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
                    .setTitle(getString(R.string.tv_choose_a_day))
                    .setItems(days, (dialog, which) -> {
                        String selectedDay = days[which];
                        addToMealPlan(recipe, selectedDay);
                    })
                    .show();
        });

        // 🔍 Search functionality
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

        // ✅ If user clicks “No Recipe Found” → go add recipe
        tvEmpty.setOnClickListener(v -> {
            startActivity(new Intent(ViewRecipeActivity.this, AddRecipeActivity.class));
        });
    }

    /** Load user recipes from Firebase */
    private void loadRecipes() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            showEmptyMessage();
            return;
        }

        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        db.collection("recipes")
                .whereEqualTo("userId", currentUserId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    recipeList.clear();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        String id = doc.getId();
                        String name = doc.getString("Name");
                        List<String> ingredients = (List<String>) doc.get("Ingredients");
                        String steps = doc.getString("Steps");
                        String imageUrl = doc.getString("ImageUrl");

                        recipeList.add(new RecipeModel(id, name, ingredients, steps, imageUrl));
                    }

                    Collections.sort(recipeList, (r1, r2) -> {
                        String n1 = r1.getName() != null ? r1.getName() : "";
                        String n2 = r2.getName() != null ? r2.getName() : "";
                        return n1.compareToIgnoreCase(n2);
                    });

                    filteredList.clear();
                    filteredList.addAll(recipeList);
                    adapter.notifyDataSetChanged();

                    if (filteredList.isEmpty()) {
                        showEmptyMessage();
                    } else {
                        tvEmpty.setVisibility(TextView.GONE);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("ViewRecipeActivity", getString(R.string.load_failed, e.getMessage()), e);
                    showEmptyMessage();
                });
    }

    /** Filter recipes locally */
    private void filter(String text) {
        if (text == null) text = "";

        List<RecipeModel> temp = new ArrayList<>();
        for (RecipeModel recipe : recipeList) {
            String name = recipe.getName() != null ? recipe.getName() : "";
            String ingredientsText = recipe.getIngredients() != null
                    ? TextUtils.join(",", recipe.getIngredients())
                    : "";
            String steps = recipe.getSteps() != null ? recipe.getSteps() : "";

            if (name.toLowerCase().contains(text.toLowerCase()) ||
                    ingredientsText.toLowerCase().contains(text.toLowerCase()) ||
                    steps.toLowerCase().contains(text.toLowerCase())) {
                temp.add(recipe);
            }
        }
        filteredList.clear();
        filteredList.addAll(temp);
        adapter.notifyDataSetChanged();

        // ✅ If no match after filtering, show message
        if (filteredList.isEmpty()) {
            showEmptyMessage();
        } else {
            tvEmpty.setVisibility(TextView.GONE);
        }
    }

    /** Add recipe to meal plan */
    private void addToMealPlan(RecipeModel recipe, String day) {
        Map<String, Object> mealItem = new HashMap<>();
        mealItem.put("id", recipe.getId());
        mealItem.put("name", recipe.getName());

        db.collection("mealPlans").document("weeklyPlan")
                .set(new HashMap<String, Object>() {{
                    put(day, mealItem);
                }}, SetOptions.merge())
                .addOnSuccessListener(aVoid -> checkIngredients(recipe))
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.save_failed, e.getMessage()),
                                Toast.LENGTH_SHORT).show());
    }

    /** Check ingredients */
    private void checkIngredients(RecipeModel recipe) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;

        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        if (recipe.getIngredients() == null || recipe.getIngredients().isEmpty()) return;

        for (String ingredient : recipe.getIngredients()) {
            db.collection("fridgeItems")
                    .whereEqualTo("name", ingredient)
                    .whereEqualTo("userId", currentUserId)
                    .whereIn("section", Arrays.asList("fridge", "frozen", "dry"))
                    .get()
                    .addOnSuccessListener(query -> {
                        if (query.isEmpty()) {
                            String message = getString(R.string.no_ingredient_in_fridge,
                                    "<font color='red'>" + ingredient + "</font>");

                            new AlertDialog.Builder(this)
                                    .setTitle(getString(R.string.item_not_found))
                                    .setMessage(Html.fromHtml(message, Html.FROM_HTML_MODE_LEGACY))
                                    .setPositiveButton(getString(R.string.bt_yes), (dialog, which) -> {
                                        // Ask user which section to store
                                        showSectionSelectionDialog(ingredient, currentUserId);
                                    })
                                    .setNegativeButton(getString(R.string.bt_no), null)
                                    .show();
                        }

                    })
                    .addOnFailureListener(e ->
                            Toast.makeText(this, getString(R.string.load_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                    );
        }
    }

    /** Ask user which section to store the missing ingredient */
    private void showSectionSelectionDialog(String ingredient, String userId) {
        // Display names (localized)
        String[] sectionLabels = {
                getString(R.string.item_frozen),
                getString(R.string.item_refrigerated),
                getString(R.string.item_dry)
        };

        // Actual Firestore section keys
        String[] sectionValues = {"frozen", "fridge", "dry"};

        final int[] selectedIndex = {0};

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.item_section))
                .setSingleChoiceItems(sectionLabels, 0, (dialog, which) -> selectedIndex[0] = which)
                .setPositiveButton(getString(R.string.bt_next), (dialog, which) -> {
                    String selectedSection = sectionValues[selectedIndex[0]];

                    // Pass useTime = 0 for newly added missing ingredients
                    FridgeDialogHelper.showAddDialog(
                            this,
                            selectedSection,
                            userId,
                            db,
                            ingredient,
                            0, // useTime = 0
                            () -> Toast.makeText(this, ingredient + " " + getString(R.string.save_success), Toast.LENGTH_SHORT).show()
                    );
                })
                .setNegativeButton(getString(R.string.bt_cancel), null)
                .show();
    }

    /** ✅ Show empty message */
    private void showEmptyMessage() {
        recyclerView.setVisibility(RecyclerView.GONE);
        tvEmpty.setVisibility(TextView.VISIBLE);
        tvEmpty.setText("No Recipe Found\nClick here to add");
    }
}
