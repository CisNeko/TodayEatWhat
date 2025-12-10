package com.example.todayeatwhat;

import android.content.Intent;
import android.text.TextUtils;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AddRecipeActivity extends BaseRecipeActivity {

    @Override
    protected void onStart() {
        super.onStart();
        btnSave.setText(getString(R.string.bt_save));
    }

    @Override
    protected void onSaveClicked() {
        String name = edtName.getText().toString().trim();
        String ingredientsStr = edtIngredients.getText().toString().trim();
        String steps = edtSteps.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            edtName.setError(getString(R.string.enter_recipe_name));
            return;
        }

        // ✅ get current user
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(AddRecipeActivity.this, LoginActivity.class);
            intent.putExtra("fromPlsLogin", true); // prevent auto redirect
            startActivity(intent);
            finish();
            return;
        }
        String uid = currentUser.getUid();

        // filter the ingredient enter by user
        List<String> ingredients = new ArrayList<>();
        if (!TextUtils.isEmpty(ingredientsStr)) {
            for (String ing : ingredientsStr.split(",")) {
                String cleaned = ing.trim();
                if (!cleaned.isEmpty()) {
                    ingredients.add(cleaned);
                }
            }
        }

        Map<String, Object> recipe = new HashMap<>();
        recipe.put("Name", name);
        recipe.put("Ingredients", ingredients);
        recipe.put("Steps", steps);
        recipe.put("userId", uid);

        db.collection("recipes")
                .add(recipe)
                .addOnSuccessListener(documentReference -> {
                    recipeId = documentReference.getId();
                    saveImageToPrefs(recipeId);
                    Toast.makeText(this, getString(R.string.recipe_saved), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.save_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }
}
