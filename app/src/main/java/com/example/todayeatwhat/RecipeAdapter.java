package com.example.todayeatwhat;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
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

import java.util.ArrayList;
import java.util.List;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private Context context;
    private List<RecipeModel> recipeList;

    // ✅ 接口只保留一份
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
            context.startActivity(intent);
        });


        // ✅ 用 docId 来取图片
        String recipeId = recipe.getId();
        SharedPreferences prefs = context.getSharedPreferences("RecipePrefs", Context.MODE_PRIVATE);
        String localUri = prefs.getString("image_" + recipeId, null);

        if (localUri != null) {
            // ✅ 用 Glide 加载图片（更稳妥）
            Glide.with(context)
                    .load(Uri.parse(localUri))
                    .placeholder(R.drawable.ic_image) // 占位图
                    .error(R.drawable.ic_image)       // 错误时显示
                    .into(holder.imgRecipe);
        } else {
            holder.imgRecipe.setImageResource(R.drawable.ic_image);
        }

        // ✅ 「我要煮」按钮点击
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
                        deleteRecipe(recipe.getId(), position);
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

    /**
     * 🔴 Delete Firestore + SharedPreferences + Update RecyclerView
     */
    private void deleteRecipe(String docId, int position) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // 1. Delete Firestore data
        db.collection("recipes").document(docId)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    // 2. 删除 SharedPreferences 图片
                    SharedPreferences prefs = context.getSharedPreferences("RecipePrefs", Context.MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.remove("image_" + docId);
                    editor.apply();

                    // 3. 更新本地列表
                    recipeList.remove(position);
                    notifyItemRemoved(position);

                    Toast.makeText(context, context.getString(R.string.delete_success), Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(context, context.getString(R.string.delete_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }
}
