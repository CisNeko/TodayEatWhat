package com.example.todayeatwhat;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private final Context context;
    private final List<RecipeModel> recipeList;
    private OnCookClickListener cookClickListener;
    private OnItemClickListener itemClickListener;

    private boolean showCookButton = false;

    public void setShowCookButton(boolean showCookButton) {
        this.showCookButton = showCookButton;
    }

    public interface OnCookClickListener { void onCookClick(RecipeModel recipe); }
    public void setOnCookClickListener(OnCookClickListener listener) { this.cookClickListener = listener; }

    public interface OnItemClickListener { void onItemClick(RecipeModel recipe); }
    public void setOnItemClickListener(OnItemClickListener listener) { this.itemClickListener = listener; }

    public RecipeAdapter(Context context, List<RecipeModel> recipeList) {
        this.context = context;
        this.recipeList = recipeList;
    }

    @NonNull
    @Override
    public RecipeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RecipeViewHolder(LayoutInflater.from(context).inflate(R.layout.item_recipe, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecipeViewHolder holder, int position) {
        RecipeModel recipe = recipeList.get(position);

        // 1. Set Basic Texts
        holder.tvName.setText(recipe.getName());
        holder.tvIngredients.setText(recipe.getIngredients() != null ?
                TextUtils.join(", ", recipe.getIngredients()) : context.getString(R.string.tv_no_ingredients));

        // 2. Set Cook Count (The New Logic)
        holder.tvCookCount.setText(context.getString(R.string.totalCooked, recipe.getCookCount()));

        // 3. Load Image
        Uri localUri = getLocalUriFromFilename(recipe.getImageUrl());
        Glide.with(context)
                .load(localUri)
                .placeholder(R.drawable.ic_image)
                .error(R.drawable.ic_image)
                .into(holder.imgRecipe);

        // 4. Interaction Logic
        holder.itemView.setOnClickListener(v -> {
            if (itemClickListener != null) itemClickListener.onItemClick(recipe);
        });

        // Use the whole item or a specific area for the "Cook" action if in select mode
        // Since the button was removed, we use a click on the count or image as a fallback
        // OR simply rely on the Detail activity to trigger the 'Cook' action.
        holder.itemView.setOnLongClickListener(v -> {
            new AlertDialog.Builder(context)
                    .setTitle(R.string.tv_delete_recipe)
                    .setMessage(context.getString(R.string.cfm_delete_recipe) + " " + recipe.getName() + "?")
                    .setPositiveButton(R.string.bt_confirm, (d, w) -> deleteRecipe(recipe.getId(), position))
                    .setNegativeButton(R.string.bt_cancel, null)
                    .show();
            return true;
        });
    }

    @Override
    public int getItemCount() { return recipeList.size(); }

    private void deleteRecipe(String docId, int position) {
        FirebaseFirestore.getInstance().collection("recipes").document(docId).delete()
                .addOnSuccessListener(aVoid -> {
                    recipeList.remove(position);
                    notifyItemRemoved(position);
                    Toast.makeText(context, R.string.delete_success, Toast.LENGTH_SHORT).show();
                });
    }

    private Uri getLocalUriFromFilename(String filename) {
        if (TextUtils.isEmpty(filename)) return null;
        String[] projection = { MediaStore.Images.Media._ID };
        String selection = MediaStore.Images.Media.DISPLAY_NAME + " = ?";
        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, new String[]{filename}, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)));
            }
        } catch (Exception e) { e.printStackTrace(); }
        return null;
    }

    public static class RecipeViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvIngredients, tvCookCount;
        ImageView imgRecipe;

        public RecipeViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvIngredients = itemView.findViewById(R.id.tvIngredients);
            imgRecipe = itemView.findViewById(R.id.imgRecipe);
            tvCookCount = itemView.findViewById(R.id.tvCookCount); // Matches item_recipe.xml
        }
    }
}