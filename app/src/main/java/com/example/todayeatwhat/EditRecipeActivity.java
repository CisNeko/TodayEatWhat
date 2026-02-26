package com.example.todayeatwhat;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EditRecipeActivity extends BaseRecipeActivity {

    @Override
    protected void onStart() {
        super.onStart();
        btnSave.setText(getString(R.string.bt_renew));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        recipeId = getIntent().getStringExtra("id");
        String name = getIntent().getStringExtra("name");
        List<String> ingredients = getIntent().getStringArrayListExtra("ingredients");
        String steps = getIntent().getStringExtra("steps");
        String imageUrl = getIntent().getStringExtra("imageUrl");

        edtName.setText(name);
        edtIngredients.setText(ingredients != null ? String.join(",", ingredients) : "");
        edtSteps.setText(steps);

        loadImageFromUrl(imageUrl);
    }

    @Override
    protected void onSaveClicked() {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        String name = edtName.getText().toString().trim();
        String ingredientsStr = edtIngredients.getText().toString().trim();
        String steps = edtSteps.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            edtName.setError(getString(R.string.enter_recipe_name));
            return;
        }

        List<String> ingredients = Arrays.asList(ingredientsStr.split(","));

        String imagePath = null;

        if (imageUri != null) {
            // Persist URI permission
            final int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
            try {
                getContentResolver().takePersistableUriPermission(imageUri, takeFlags);
                imagePath = imageUri.toString();
                Log.d("AddRecipeActivity", "Saved imageUri: " + imagePath);
            } catch (Exception e) {
                Log.e("AddRecipeActivity", "Failed to persist URI permission: " + e.getMessage());
            }
        }

        Map<String, Object> updatedRecipe = new HashMap<>();
        updatedRecipe.put("Name", name);
        updatedRecipe.put("Ingredients", ingredients);
        updatedRecipe.put("Steps", steps);
        updatedRecipe.put("ImageUrl", imagePath);
        updatedRecipe.put("userId", currentUserId);

        db.collection("recipes").document(recipeId)
                .set(updatedRecipe)
                .addOnSuccessListener(aVoid -> {
                    //saveImageToPrefs(recipeId);
                    Toast.makeText(this, getString(R.string.recipe_saved), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.save_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }
}
