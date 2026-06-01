package com.example.todayeatwhat;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MealLogActivity extends AppCompatActivity {

    private TextView tvDate;
    private ImageView imgBreakfast, imgLunch, imgDinner;
    private EditText etBreakfast, etLunch, etDinner;
    private Button btnSave;
    private FrameLayout loadingOverlay;

    private FirebaseFirestore db;
    private FirebaseUser user;

    private String date;
    private String mealType;

    // IDs for Firestore mapping
    private String breakfastId = "", lunchId = "", dinnerId = "";
    private String breakfastImage = "", lunchImage = "", dinnerImage = "";

    private List<RecipeModel> recipes = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meal_log);

        // Initialize Views
        tvDate = findViewById(R.id.tvDate);
        imgBreakfast = findViewById(R.id.imgBreakfast);
        imgLunch = findViewById(R.id.imgLunch);
        imgDinner = findViewById(R.id.imgDinner);
        etBreakfast = findViewById(R.id.etBreakfast);
        etLunch = findViewById(R.id.etLunch);
        etDinner = findViewById(R.id.etDinner);
        btnSave = findViewById(R.id.btnSave);
        loadingOverlay = findViewById(R.id.loadingOverlay);

        db = FirebaseFirestore.getInstance();
        user = FirebaseAuth.getInstance().getCurrentUser();

        date = getIntent().getStringExtra("date");
        tvDate.setText(date);

        // Load existing data
        loadMeal();
        loadRecipes();

        // Click Listeners
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> saveMeal());

        findViewById(R.id.btnBreakfast).setOnClickListener(v -> openRecipePicker("breakfast"));
        findViewById(R.id.btnLunch).setOnClickListener(v -> openRecipePicker("lunch"));
        findViewById(R.id.btnDinner).setOnClickListener(v -> openRecipePicker("dinner"));
    }

    private void loadRecipes() {
        if (user == null) return;

        loadingOverlay.setVisibility(View.VISIBLE);

        db.collection("recipes")
                .whereEqualTo("userId", user.getUid())
                .get()
                .addOnSuccessListener(snap -> {
                    recipes.clear();
                    for (QueryDocumentSnapshot doc : snap) {
                        recipes.add(new RecipeModel(
                                doc.getId(),
                                doc.getString("Name"),
                                (List<String>) doc.get("Ingredients"),
                                doc.getString("Steps"),
                                doc.getString("ImageUrl")
                        ));
                    }
                    loadingOverlay.setVisibility(View.GONE);
                })
                .addOnFailureListener(e -> {
                    loadingOverlay.setVisibility(View.GONE);
                    Toast.makeText(this, "Error loading recipes", Toast.LENGTH_SHORT).show();
                });
    }

    private void openRecipePicker(String type) {

        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.sheet_recipe_picker, null);
        sheet.setContentView(view);

        // Forces the bottom sheet to fully expand so the search bar is visible
        sheet.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);

        RecyclerView rv = view.findViewById(R.id.recyclerRecipes);
        rv.setLayoutManager(new LinearLayoutManager(this));

        // 1️⃣ Create a separate, mutable list for filtering inside the picker
        List<RecipeModel> filteredRecipes = new ArrayList<>(recipes);

        // 2️⃣ Pass the filtered tracking list to the adapter
        RecipeAdapter adapter = new RecipeAdapter(this, filteredRecipes);
        rv.setAdapter(adapter);

        // 3️⃣ Bind and listen to your layout's SearchView
        androidx.appcompat.widget.SearchView searchView = view.findViewById(R.id.searchView);
        if (searchView != null) {
            searchView.setOnQueryTextListener(new androidx.appcompat.widget.SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextSubmit(String query) {
                    return false;
                }

                @Override
                public boolean onQueryTextChange(String newText) {
                    // 4️⃣ Mirror the exact filter matching logic from ViewRecipeActivity
                    filteredRecipes.clear();

                    for (RecipeModel r : recipes) {
                        // Safety check to avoid NullPointerExceptions if some fields are empty
                        String name = r.getName() != null ? r.getName() : "";
                        String steps = r.getSteps() != null ? r.getSteps() : "";
                        String ingredients = r.getIngredients() != null ? r.getIngredients().toString() : "";
                        String categories = r.getCategories() != null ? r.getCategories().toString() : "";

                        String content = (name + steps + ingredients + categories).toLowerCase();

                        if (content.contains(newText.toLowerCase())) {
                            filteredRecipes.add(r);
                        }
                    }

                    // 5️⃣ Notify the adapter that the visible collection has changed
                    adapter.notifyDataSetChanged();
                    return true;
                }
            });
        }

        adapter.setOnItemClickListener(recipe -> {
            mealType = type;
            applyRecipe(recipe);
            sheet.dismiss();
        });

        sheet.show();
    }

    private void applyRecipe(RecipeModel r) {
        switch (mealType) {
            case "breakfast":
                breakfastId = r.getId();
                breakfastImage = r.getImageUrl();
                etBreakfast.setText(r.getName());
                loadImage(r.getImageUrl(), imgBreakfast);
                break;
            case "lunch":
                lunchId = r.getId();
                lunchImage = r.getImageUrl();
                etLunch.setText(r.getName());
                loadImage(r.getImageUrl(), imgLunch);
                break;
            case "dinner":
                dinnerId = r.getId();
                dinnerImage = r.getImageUrl();
                etDinner.setText(r.getName());
                loadImage(r.getImageUrl(), imgDinner);
                break;
        }
    }

    private void loadImage(String url, ImageView iv) {
        iv.setPadding(0, 0, 0, 0); // Remove placeholder padding
        Glide.with(this)
                .load(BaseRecipeActivity.getLocalUriFromFilename(this, url))
                .placeholder(R.drawable.ic_image)
                .into(iv);
    }

    private void loadMeal() {
        if (user == null) return;

        db.collection("mealPlans")
                .document(user.getUid())
                .collection("dates")
                .document(date)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) return;
                    parseMealType(doc, "breakfast", etBreakfast, imgBreakfast);
                    parseMealType(doc, "lunch", etLunch, imgLunch);
                    parseMealType(doc, "dinner", etDinner, imgDinner);
                });
    }

    private void parseMealType(com.google.firebase.firestore.DocumentSnapshot doc, String key, EditText et, ImageView iv) {
        Object obj = doc.get(key);
        if (obj == null) return;

        String id = "", name = "", image = "";

        if (obj instanceof Map) {
            Map<String, Object> data = (Map<String, Object>) obj;
            id = (String) data.get("id");
            name = (String) data.get("name");
            image = (String) data.get("imageUrl");
        } else if (obj instanceof String) {
            name = (String) obj;
        }

        et.setText(name);
        if (image != null && !image.isEmpty()) {
            loadImage(image, iv);
        }

        if (key.equals("breakfast")) { breakfastId = id; breakfastImage = image; }
        else if (key.equals("lunch")) { lunchId = id; lunchImage = image; }
        else { dinnerId = id; dinnerImage = image; }
    }

    private void saveMeal() {
        if (user == null) return;
        loadingOverlay.setVisibility(View.VISIBLE);

        Map<String, Object> meal = new HashMap<>();
        meal.put("breakfast", toMealMap(breakfastId, etBreakfast.getText().toString(), breakfastImage));
        meal.put("lunch", toMealMap(lunchId, etLunch.getText().toString(), lunchImage));
        meal.put("dinner", toMealMap(dinnerId, etDinner.getText().toString(), dinnerImage));

        db.collection("mealPlans")
                .document(user.getUid())
                .collection("dates")
                .document(date)
                .set(meal)
                .addOnSuccessListener(v -> {
                    loadingOverlay.setVisibility(View.GONE);
                    Toast.makeText(this, "Plan Saved!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    loadingOverlay.setVisibility(View.GONE);
                    Toast.makeText(this, "Save Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private Map<String, String> toMealMap(String id, String name, String imageUrl) {
        Map<String, String> map = new HashMap<>();
        map.put("id", id == null ? "" : id);
        map.put("name", name == null ? "" : name);
        map.put("imageUrl", imageUrl == null ? "" : imageUrl);
        return map;
    }
}