package com.example.todayeatwhat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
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
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // ✅ 从 Firebase 登录中获取当前用户
        String userId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : null;

        if (userId == null) {
            Toast.makeText(context, context.getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            return;
        }

        DocumentReference planRef = db.collection("mealPlans").document(userId);

        db.collection("recipes")
                .whereEqualTo("userId", userId) // ✅ 只取当前用户的食谱
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<String> recipes = new ArrayList<>();

                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        Recipe recipe = doc.toObject(Recipe.class);
                        recipes.add(recipe.getName());
                    }

                    Map<String, String> newPlan = new HashMap<>();
                    String[] days = {
                            context.getString(R.string.Monday),
                            context.getString(R.string.Tuesday),
                            context.getString(R.string.Wednesday),
                            context.getString(R.string.Thursday),
                            context.getString(R.string.Friday),
                            context.getString(R.string.Saturday),
                            context.getString(R.string.Sunday)
                    };

                    Random random = new Random();
                    for (String day : days) {
                        if (!recipes.isEmpty()) {
                            String meal = recipes.get(random.nextInt(recipes.size()));
                            newPlan.put(day, meal);
                        } else {
                            newPlan.put(day, "-");
                        }
                    }

                    planRef.set(newPlan)
                            .addOnSuccessListener(aVoid -> Toast.makeText(context, context.getString(R.string.meal_plan_update_success), Toast.LENGTH_SHORT).show())
                            .addOnFailureListener(e -> Toast.makeText(context, context.getString(R.string.save_failed,  e.getMessage()), Toast.LENGTH_SHORT).show());
                })
                .addOnFailureListener(e ->
                        Toast.makeText(context, context.getString(R.string.meal_plan_update_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }
}
