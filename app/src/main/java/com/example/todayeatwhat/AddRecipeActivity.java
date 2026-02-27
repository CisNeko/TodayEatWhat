package com.example.todayeatwhat;

import android.content.Intent;
import android.text.TextUtils;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.ArrayList;
import java.util.Arrays;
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

        // 1. Quick Validation
        if (TextUtils.isEmpty(name)) {
            edtName.setError(getString(R.string.enter_recipe_name));
            return;
        }

        // 2. User Validation
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class).putExtra("fromPlsLogin", true));
            finish();
            return;
        }

        // 3. Process Ingredients (Simplified using Arrays.asList)
        String rawIng = edtIngredients.getText().toString().trim();
        List<String> ingredients = new ArrayList<>();
        if (!rawIng.isEmpty()) {
            for (String s : rawIng.split(",")) {
                if (!s.trim().isEmpty()) ingredients.add(s.trim());
            }
        }

        // 4. Save Image & Get Filename
        String imageFileName = (imageUri != null) ? saveToInternalGallery(this, imageUri, name) : null;

        // 5. Build Object & Push to Firestore
        Map<String, Object> recipe = new HashMap<>();
        recipe.put("Name", name);
        recipe.put("Ingredients", ingredients);
        recipe.put("Steps", edtSteps.getText().toString().trim());
        recipe.put("ImageUrl", imageFileName);
        recipe.put("userId", user.getUid());

        db.collection("recipes").add(recipe)
                .addOnSuccessListener(ref -> {
                    Toast.makeText(this, getString(R.string.recipe_saved), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.save_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }
}