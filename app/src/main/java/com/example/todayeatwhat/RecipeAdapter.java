package com.example.todayeatwhat;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;

import java.util.ArrayList;
import java.util.List;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private Context context;
    private List<RecipeModel> recipeList;

    public interface OnCookClickListener {
        void onCookClick(RecipeModel recipe);
    }

    private OnCookClickListener cookClickListener;

    public void setOnCookClickListener(OnCookClickListener listener) {
        this.cookClickListener = listener;
    }

    public RecipeAdapter(Context context, List<RecipeModel> recipeList) {
        this.context = context;
        this.recipeList = recipeList;
    }

    @NonNull
    @Override
    public RecipeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_recipe, parent, false);
        return new RecipeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecipeViewHolder holder, int position) {
        RecipeModel recipe = recipeList.get(position);

        holder.tvName.setText(recipe.getName());
        if (recipe.getIngredients() != null) {
            holder.tvIngredients.setText(TextUtils.join(", ", recipe.getIngredients()));
        } else {
            holder.tvIngredients.setText(context.getString(R.string.tv_no_ingredients));
        }

        // 点击 → 进详情
        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(context, ViewRecipeDetailActivity.class);
            intent.putExtra("id", recipe.getId());
            intent.putExtra("name", recipe.getName());

            ArrayList<String> ingredientsList = recipe.getIngredients() != null
                    ? new ArrayList<>(recipe.getIngredients())
                    : new ArrayList<>();
            intent.putExtra("ingredients", ingredientsList);
            intent.putExtra("steps", recipe.getSteps());
            intent.putExtra("imageUrl", recipe.getImageUrl());
            context.startActivity(intent);
        });

        // 🔹 Load image directly from Firebase URL
        if (recipe.getImageUrl() != null && !recipe.getImageUrl().isEmpty()) {
            Glide.with(context)
                    .load(recipe.getImageUrl())
                    .placeholder(R.drawable.ic_image)
                    .error(R.drawable.ic_image)
                    .into(holder.imgRecipe);
        } else {
            holder.imgRecipe.setImageResource(R.drawable.ic_image);
        }

        // 「我要煮」按钮点击
        holder.btnCook.setOnClickListener(v -> {
            if (cookClickListener != null) {
                cookClickListener.onCookClick(recipe);
            }
        });

        // 长按删除
        holder.itemView.setOnLongClickListener(v -> {
            new androidx.appcompat.app.AlertDialog.Builder(context)
                    .setTitle(context.getString(R.string.tv_delete_recipe))
                    .setMessage(context.getString(R.string.cfm_delete_recipe) + recipe.getName() + "？")
                    .setPositiveButton(context.getString(R.string.bt_confirm), (dialog, which) -> {
                        deleteRecipe(recipe.getId(), position, recipe.getImageUrl());
                    })
                    .setNegativeButton(context.getString(R.string.bt_cancel), (dialog, which) -> dialog.dismiss())
                    .show();
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return recipeList.size();
    }

    public static class RecipeViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvIngredients, tvSteps;
        ImageView imgRecipe;
        Button btnCook;

        public RecipeViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvIngredients = itemView.findViewById(R.id.tvIngredients);
            tvSteps = itemView.findViewById(R.id.tvSteps);
            imgRecipe = itemView.findViewById(R.id.imgRecipe);
            btnCook = itemView.findViewById(R.id.btnCook);
        }
    }

    /* Delete recipe from Firestore and optionally delete image from Storage */
    private void deleteRecipe(String docId, int position, String imageUrl) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("recipes").document(docId)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    // Remove from local list
                    recipeList.remove(position);
                    notifyItemRemoved(position);
                    Toast.makeText(context, context.getString(R.string.delete_success), Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(context, context.getString(R.string.delete_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }
}