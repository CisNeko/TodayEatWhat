package com.example.todayeatwhat;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EditRecipeActivity extends BaseRecipeActivity {

    private String oldFileName;
    private ArrayList<String> oldCategories;
    private ChipGroup cgCategories;

    @Override
    protected void onStart() {
        super.onStart();
        tvTitle.setText(getString(R.string.edit_recipe));
        btnSave.setText(getString(R.string.bt_renew));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        cgCategories = findViewById(R.id.cgCategories);
        recipeId = getIntent().getStringExtra("id");

        if (TextUtils.isEmpty(recipeId)) {
            Toast.makeText(this, "Invalid recipe data", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        oldFileName = getIntent().getStringExtra("imageUrl");
        oldCategories = getIntent().getStringArrayListExtra("categories");

        String name = getIntent().getStringExtra("name");
        String steps = getIntent().getStringExtra("steps");

        if (name != null) edtName.setText(name);
        if (steps != null) edtSteps.setText(steps);

        if (oldCategories != null && !oldCategories.isEmpty()) {
            restoreCategoriesUI(oldCategories);
        }

        List<String> ingList = getIntent().getStringArrayListExtra("ingredients");
        setupIngredientChips(ingList);
        edtIngredients.setText("");

        Uri uri = BaseRecipeActivity.getLocalUriFromFilename(this, oldFileName);
        if (uri != null) {
            Glide.with(this)
                    .load(uri)
                    .placeholder(R.drawable.ic_image)
                    .error(R.drawable.ic_image)
                    .into(imgPreview);
        } else {
            imgPreview.setImageResource(R.drawable.ic_image);
        }
    }

    @Override
    protected void onSaveClicked() {
        String name = edtName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            edtName.setError(getString(R.string.enter_recipe_name));
            return;
        }

        List<String> ingredients = getIngredientsFromChips();
        if (ingredients.isEmpty()) {
            Toast.makeText(this, "Please add at least 1 ingredient", Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> currentCategories = getSelectedCategoriesList();
        if (currentCategories.isEmpty()) {
            Toast.makeText(this, "Please select at least one meal category", Toast.LENGTH_SHORT).show();
            return;
        }

        String finalFileName = (imageUri != null)
                ? saveToInternalGallery(this, imageUri, name)
                : oldFileName;

        Map<String, Object> update = new HashMap<>();
        update.put("Name", name);
        update.put("Ingredients", ingredients);
        update.put("Steps", edtSteps.getText().toString().trim());
        update.put("ImageUrl", finalFileName);
        update.put("categories", currentCategories);
        update.put("userId", FirebaseAuth.getInstance().getUid());

        db.collection("recipes").document(recipeId)
                .update(update)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, R.string.recipe_saved, Toast.LENGTH_SHORT).show();

                    // 🌟 CRITICAL: Put updated fields directly into the return intent
                    Intent resultIntent = new Intent();
                    resultIntent.putExtra("name", name);
                    resultIntent.putExtra("steps", edtSteps.getText().toString().trim());
                    resultIntent.putExtra("imageUrl", finalFileName);
                    resultIntent.putStringArrayListExtra("ingredients", new ArrayList<>(ingredients));
                    resultIntent.putStringArrayListExtra("categories", new ArrayList<>(currentCategories));

                    setResult(RESULT_OK, resultIntent);
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private List<String> getSelectedCategoriesList() {
        List<String> categories = new ArrayList<>();
        Chip chipBreakfast = findViewById(R.id.chipBreakfast);
        Chip chipLunch = findViewById(R.id.chipLunch);
        Chip chipDinner = findViewById(R.id.chipDinner);

        if (chipBreakfast != null && chipBreakfast.isChecked()) categories.add("breakfast");
        if (chipLunch != null && chipLunch.isChecked()) categories.add("lunch");
        if (chipDinner != null && chipDinner.isChecked()) categories.add("dinner");

        return categories;
    }

    private void restoreCategoriesUI(List<String> categories) {
        Chip chipBreakfast = findViewById(R.id.chipBreakfast);
        Chip chipLunch = findViewById(R.id.chipLunch);
        Chip chipDinner = findViewById(R.id.chipDinner);

        for (String cat : categories) {
            String sanitized = cat.toLowerCase().trim();
            if ("breakfast".equals(sanitized) && chipBreakfast != null) {
                chipBreakfast.setChecked(true);
            } else if ("lunch".equals(sanitized) && chipLunch != null) {
                chipLunch.setChecked(true);
            } else if ("dinner".equals(sanitized) && chipDinner != null) {
                chipDinner.setChecked(true);
            }
        }
    }

    private void setupIngredientChips(List<String> existingIngredients) {
        AutoCompleteTextView edtIngredients = findViewById(R.id.edtIngredients);
        ChipGroup chipGroup = findViewById(R.id.chipGroup);

        if (existingIngredients != null) {
            for (String ing : existingIngredients) addChip(chipGroup, normalizeIngredient(ing));
        }

        edtIngredients.setOnKeyListener((v, keyCode, event) -> {
            String text = edtIngredients.getText().toString().trim();
            if (text.contains(",") || text.contains("，") || text.contains(";") || text.contains("；")) {
                String[] parts = text.split("[,，;；]+");
                for (String part : parts) {
                    String normalized = normalizeIngredient(part);
                    if (!normalized.isEmpty()) addChip(chipGroup, normalized);
                }
                edtIngredients.setText("");
            }
            return false;
        });
    }

    private void addChip(ChipGroup chipGroup, String text) {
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
        chipGroup.addView(chip);
    }

    private List<String> getIngredientsFromChips() {
        List<String> ingredients = new ArrayList<>();
        ChipGroup chipGroup = findViewById(R.id.chipGroup);
        for (int i = 0; i < chipGroup.getChildCount(); i++) {
            Chip chip = (Chip) chipGroup.getChildAt(i);
            ingredients.add(chip.getText().toString().trim().toLowerCase());
        }
        return ingredients;
    }

    private String normalizeIngredient(String input) {
        if (input == null) return "";
        return input.trim().toLowerCase().replaceAll("[，;；]", ",").replaceAll("\\s+", " ");
    }

    private Uri getLocalUriFromFilename(String filename) {
        if (TextUtils.isEmpty(filename)) return null;

        String[] projection = { MediaStore.Images.Media._ID };
        String selection = MediaStore.Images.Media.DISPLAY_NAME + " = ?";

        try (Cursor cursor = getContentResolver().query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                new String[]{filename},
                null)) {

            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                return ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                );
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return null;
    }
}