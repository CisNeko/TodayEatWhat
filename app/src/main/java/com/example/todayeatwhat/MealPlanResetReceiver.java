package com.example.todayeatwhat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class MealPlanResetReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Log.d("MealReset", "No user logged in, skipping reset.");
            return;
        }

        String userId = currentUser.getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference planRef = db.collection("mealPlans").document(userId);

        // 1. Fetch current user's recipes
        db.collection("recipes")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<RecipeModel> recipeList = new ArrayList<>();

                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        // Using your RecipeModel to ensure we have ID and ImageUrl
                        recipeList.add(new RecipeModel(
                                doc.getId(),
                                doc.getString("Name"),
                                null, // Ingredients not needed for reset
                                null, // Steps not needed
                                doc.getString("ImageUrl")
                        ));
                    }

                    // 2. Build the new plan structure
                    Map<String, Object> newPlan = new HashMap<>();
                    String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};

                    Random random = new Random();
                    for (String day : days) {
                        if (!recipeList.isEmpty()) {
                            RecipeModel r = recipeList.get(random.nextInt(recipeList.size()));
                            newPlan.put(day, createMealMap(r.getId(), r.getName(), r.getImageUrl()));
                        } else {
                            newPlan.put(day, createMealMap("", "-", ""));
                        }
                    }

                    // 3. Save to Firestore
                    planRef.set(newPlan)
                            .addOnSuccessListener(aVoid -> Log.d("MealReset", "Weekly plan auto-reset success."))
                            .addOnFailureListener(e -> Log.e("MealReset", "Reset failed: " + e.getMessage()));
                });
    }

    /**
     * Helper to match the Map structure expected by MealPlanActivity
     */
    private Map<String, String> createMealMap(String id, String name, String imageUrl) {
        Map<String, String> mealMap = new HashMap<>();
        mealMap.put("id", id != null ? id : "");
        mealMap.put("name", name != null ? name : "-");
        mealMap.put("imageUrl", imageUrl != null ? imageUrl : "");
        return mealMap;
    }
}