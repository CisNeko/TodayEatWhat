package com.example.todayeatwhat;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EditRecipeActivity extends BaseRecipeActivity {

    private String oldFileName;

    @Override
    protected void onStart() {
        super.onStart();
        btnSave.setText(getString(R.string.bt_renew));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Get data from Intent
        recipeId = getIntent().getStringExtra("id");
        oldFileName = getIntent().getStringExtra("imageUrl"); // Current filename in Firestore

        // 2. Populate UI
        edtName.setText(getIntent().getStringExtra("name"));
        edtSteps.setText(getIntent().getStringExtra("steps"));

        List<String> ingList = getIntent().getStringArrayListExtra("ingredients");
        edtIngredients.setText(ingList != null ? TextUtils.join(", ", ingList) : "");

        // 3. Load the current image using our local recovery method
        if (!TextUtils.isEmpty(oldFileName)) {
            // BaseRecipeActivity should have a method to load from filename
            // If not, we use the Uri helper we created for the Detail view
            loadImageFromUrl(oldFileName);
        }
    }

    @Override
    protected void onSaveClicked() {
        String name = edtName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            edtName.setError(getString(R.string.enter_recipe_name));
            return;
        }

        // 1. Process Ingredients
        List<String> ingredients = new ArrayList<>();
        for (String s : edtIngredients.getText().toString().split(",")) {
            if (!s.trim().isEmpty()) ingredients.add(s.trim());
        }

        // 2. Determine which filename to save
        // If imageUri is NOT null, it means the user picked a NEW photo
        String finalFileName = (imageUri != null)
                ? saveToInternalGallery(this, imageUri, name)
                : oldFileName;

        // 3. Update Firestore
        Map<String, Object> update = new HashMap<>();
        update.put("Name", name);
        update.put("Ingredients", ingredients);
        update.put("Steps", edtSteps.getText().toString().trim());
        update.put("ImageUrl", finalFileName);
        update.put("userId", FirebaseAuth.getInstance().getUid());

        db.collection("recipes").document(recipeId)
                .update(update) // Use update() instead of set() to be safer
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, R.string.recipe_saved, Toast.LENGTH_SHORT).show();
                    // Go back to the main list
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}