package com.example.todayeatwhat;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Html;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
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
    private List<RecipeModel> recipeList, filteredList;
    private FirebaseFirestore db;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_recipe);

        // 1. Initialize Views
        recyclerView = findViewById(R.id.recyclerViewRecipes);
        tvEmpty = findViewById(R.id.tvEmpty);
        SearchView searchView = findViewById(R.id.searchView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // 2. Setup Adapter
        recipeList = new ArrayList<>();
        filteredList = new ArrayList<>();
        adapter = new RecipeAdapter(this, filteredList);
        recyclerView.setAdapter(adapter);

        db = FirebaseFirestore.getInstance();

        // 3. Logic for Guest vs User
        SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);
        if (prefs.getBoolean("isGuest", false)) {
            showEmptyMessage();
        } else {
            loadRecipes();
        }

        // 4. Click Listeners
        setupListeners(searchView);
    }

    private void setupListeners(SearchView searchView) {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        tvEmpty.setOnClickListener(v ->
                startActivity(new Intent(this, AddRecipeActivity.class)));

        adapter.setOnCookClickListener(recipe -> showDayPickerDialog(recipe));

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) { filter(query); return true; }
            @Override
            public boolean onQueryTextChange(String newText) { filter(newText); return true; }
        });
    }

    private void loadRecipes() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) { showEmptyMessage(); return; }

        db.collection("recipes").whereEqualTo("userId", uid).get()
                .addOnSuccessListener(querySnapshot -> {
                    recipeList.clear();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        recipeList.add(new RecipeModel(
                                doc.getId(),
                                doc.getString("Name"),
                                (List<String>) doc.get("Ingredients"),
                                doc.getString("Steps"),
                                doc.getString("ImageUrl") // Local filename
                        ));
                    }

                    Collections.sort(recipeList, (r1, r2) ->
                            r1.getName().compareToIgnoreCase(r2.getName()));

                    updateList(recipeList);
                })
                .addOnFailureListener(e -> showEmptyMessage());
    }

    private void filter(String text) {
        List<RecipeModel> temp = new ArrayList<>();
        for (RecipeModel r : recipeList) {
            String content = (r.getName() + r.getSteps() + r.getIngredients()).toLowerCase();
            if (content.contains(text.toLowerCase())) temp.add(r);
        }
        updateList(temp);
    }

    private void updateList(List<RecipeModel> newList) {
        filteredList.clear();
        filteredList.addAll(newList);
        adapter.notifyDataSetChanged();

        boolean isEmpty = filteredList.isEmpty();
        recyclerView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        tvEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    private void showEmptyMessage() {
        recyclerView.setVisibility(View.GONE);
        tvEmpty.setVisibility(View.VISIBLE);
        tvEmpty.setText(R.string.tv_no_recipe); // Use string resource
    }

    // --- Meal Plan Logic ---

    private void showDayPickerDialog(RecipeModel recipe) {
        String[] days = { getString(R.string.Monday), getString(R.string.Tuesday),
                getString(R.string.Wednesday), getString(R.string.Thursday),
                getString(R.string.Friday), getString(R.string.Saturday),
                getString(R.string.Sunday) };

        new AlertDialog.Builder(this)
                .setTitle(R.string.tv_choose_a_day)
                .setItems(days, (d, which) -> addToMealPlan(recipe, days[which]))
                .show();
    }

    private void addToMealPlan(RecipeModel recipe, String day) {
        Map<String, Object> meal = new HashMap<>();
        meal.put(day, new HashMap<String, String>() {{
            put("id", recipe.getId());
            put("name", recipe.getName());
        }});

        db.collection("mealPlans").document("weeklyPlan")
                .set(meal, SetOptions.merge())
                .addOnSuccessListener(v -> checkIngredients(recipe));
    }

    private void checkIngredients(RecipeModel recipe) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (recipe.getIngredients() == null) return;

        for (String ing : recipe.getIngredients()) {
            db.collection("fridgeItems")
                    .whereEqualTo("userId", uid)
                    .whereEqualTo("name", ing)
                    .get()
                    .addOnSuccessListener(q -> {
                        if (q.isEmpty()) showMissingIngredientDialog(ing, uid);
                    });
        }
    }

    private void showMissingIngredientDialog(String ing, String uid) {
        String msg = getString(R.string.no_ingredient_in_fridge, "<font color='red'>" + ing + "</font>");
        new AlertDialog.Builder(this)
                .setTitle(R.string.item_not_found)
                .setMessage(Html.fromHtml(msg, Html.FROM_HTML_MODE_LEGACY))
                .setPositiveButton(R.string.bt_yes, (d, w) -> showSectionDialog(ing, uid))
                .setNegativeButton(R.string.bt_no, null)
                .show();
    }

    private void showSectionDialog(String ing, String uid) {
        String[] labels = { getString(R.string.item_frozen), getString(R.string.item_refrigerated), getString(R.string.item_dry) };
        String[] values = { "frozen", "fridge", "dry" };

        new AlertDialog.Builder(this)
                .setTitle(R.string.item_section)
                .setItems(labels, (d, which) -> FridgeDialogHelper.showAddDialog(
                        this, values[which], uid, db, ing, 0, () -> {}))
                .show();
    }
}