package com.example.todayeatwhat;

import static com.example.todayeatwhat.FridgeDialogHelper.IMAGE_PICK_CODE;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AddRecipeActivity extends BaseRecipeActivity {

    // 🌟 NEW: Reference to the Multi-Select Categories ChipGroup
    private ChipGroup cgCategories;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Assuming your layout setup happens in BaseRecipeActivity,
        // initialize the layout categories component here
        cgCategories = findViewById(R.id.cgCategories);
    }

    @Override
    protected void onStart() {
        super.onStart();
        btnSave.setText(getString(R.string.bt_save));
        setupIngredientChips(); // initialize chips behavior
    }

    @Override
    protected void onSaveClicked() {
        String name = edtName.getText().toString().trim();

        // 1️⃣ Quick Name Validation
        if (TextUtils.isEmpty(name)) {
            edtName.setError(getString(R.string.enter_recipe_name));
            return;
        }

        // 2️⃣ Multi-Category Selection & Validation
        List<String> selectedCategories = getSelectedCategoriesList();
        if (selectedCategories.isEmpty()) {
            Toast.makeText(this, "Please select at least one meal category", Toast.LENGTH_SHORT).show();
            return;
        }

        // 3️⃣ User Validation
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class).putExtra("fromPlsLogin", true));
            finish();
            return;
        }

        // 4️⃣ Gather Ingredients from Chips
        List<String> ingredients = getIngredientsFromChips();
        if (ingredients.isEmpty()) {
            Toast.makeText(this, "Please add at least 1 ingredient", Toast.LENGTH_SHORT).show();
            return;
        }

        // 5️⃣ Save Image & Get Filename
        String imageFileName = (imageUri != null) ? saveToInternalGallery(this, imageUri, name) : null;

        // 6️⃣ Build Recipe Object & Save to Firestore
        Map<String, Object> recipe = new HashMap<>();
        recipe.put("Name", name);
        recipe.put("Ingredients", ingredients);
        recipe.put("Steps", edtSteps.getText().toString().trim());
        recipe.put("ImageUrl", imageFileName);
        recipe.put("userId", user.getUid());

        // 🌟 UPDATED: Saves an array block of values instead of a single string text string
        recipe.put("categories", selectedCategories);

        db.collection("recipes").add(recipe)
                .addOnSuccessListener(ref -> {
                    Toast.makeText(this, getString(R.string.recipe_saved), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.save_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }

    /**
     * 🌟 NEW: Compiles lowercase strings based on all checked layout chips.
     */
    private List<String> getSelectedCategoriesList() {
        List<String> categories = new ArrayList<>();

        Chip chipBreakfast = findViewById(R.id.chipBreakfast);
        Chip chipLunch = findViewById(R.id.chipLunch);
        Chip chipDinner = findViewById(R.id.chipDinner);

        if (chipBreakfast != null && chipBreakfast.isChecked()) {
            categories.add("breakfast");
        }
        if (chipLunch != null && chipLunch.isChecked()) {
            categories.add("lunch");
        }
        if (chipDinner != null && chipDinner.isChecked()) {
            categories.add("dinner");
        }

        return categories;
    }

    /**
     * Normalize ingredient text
     */
    private String normalizeIngredient(String input) {
        if (input == null) return "";

        return input
                .trim()
                .toLowerCase()
                .replaceAll("[，;；]", ",") // unify separators
                .replaceAll("\\s+", " ");  // remove extra spaces
    }

    /**
     * Setup AutoCompleteTextView for ingredient input
     * Handles auto-creating chips on separators or Enter
     */
    private void setupIngredientChips() {
        AutoCompleteTextView edtIngredients = findViewById(R.id.edtIngredients);
        ChipGroup chipGroup = findViewById(R.id.chipGroup);

        // Listen for separators in real-time
        edtIngredients.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN &&
                    (keyCode == KeyEvent.KEYCODE_COMMA ||
                            keyCode == KeyEvent.KEYCODE_ENTER ||
                            keyCode == KeyEvent.KEYCODE_SPACE)) {

                String text = edtIngredients.getText().toString().trim();
                if (!text.isEmpty()) {
                    String[] parts = text.split("[,，;；\\s]+");
                    for (String part : parts) {
                        String normalized = normalizeIngredient(part);
                        if (!normalized.isEmpty()) addChip(chipGroup, normalized);
                    }
                    edtIngredients.setText("");
                }
                return true;
            }
            return false;
        });

        // Handle focus loss (user taps away without pressing enter)
        edtIngredients.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String text = edtIngredients.getText().toString().trim();
                if (!text.isEmpty()) {
                    String[] parts = text.split("[,，;；\\s]+");
                    for (String part : parts) {
                        String normalized = normalizeIngredient(part);
                        if (!normalized.isEmpty()) addChip(chipGroup, normalized);
                    }
                    edtIngredients.setText("");
                }
            }
        });
    }

    /**
     * Add a chip to ChipGroup with animation
     */
    private void addChip(ChipGroup chipGroup, String text) {
        // Avoid duplicates
        for (int i = 0; i < chipGroup.getChildCount(); i++) {
            Chip existing = (Chip) chipGroup.getChildAt(i);
            if (existing.getText().toString().equalsIgnoreCase(text)) return;
        }

        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setCloseIconVisible(true);
        chip.setChipBackgroundColorResource(R.color.purple_200);
        chip.setTextColor(getResources().getColor(android.R.color.white));
        chip.setClickable(false);
        chip.setCheckable(false);
        chip.setCloseIconResource(R.drawable.ic_close);
        chip.setOnCloseIconClickListener(v -> chipGroup.removeView(chip));

        chip.setAlpha(0f);
        chipGroup.addView(chip);
        chip.animate()
                .alpha(1f)
                .setDuration(250)
                .start();
    }

    /**
     * Get all ingredients from chips
     */
    private List<String> getIngredientsFromChips() {
        List<String> ingredients = new ArrayList<>();
        ChipGroup chipGroup = findViewById(R.id.chipGroup);

        for (int i = 0; i < chipGroup.getChildCount(); i++) {
            Chip chip = (Chip) chipGroup.getChildAt(i);
            ingredients.add(chip.getText().toString().trim().toLowerCase());
        }
        return ingredients;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        // Handle image picking
        if (requestCode == IMAGE_PICK_CODE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            imageUri = data.getData();
            imgPreview.setImageURI(imageUri);
        }
    }
}