package com.example.todayeatwhat;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.util.ArrayList;

public class ViewRecipeDetailActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_recipe_detail);

        // 1. Initialize Views
        TextView tvName = findViewById(R.id.tvName);
        TextView tvIngredients = findViewById(R.id.tvIngredients);
        TextView tvSteps = findViewById(R.id.tvSteps);
        ImageView imgRecipe = findViewById(R.id.imgRecipe);

        // 2. Get Data from Intent
        String id = getIntent().getStringExtra("id");
        String name = getIntent().getStringExtra("name");
        String steps = getIntent().getStringExtra("steps");
        String fileName = getIntent().getStringExtra("imageUrl"); // Filename string
        ArrayList<String> ingredients = getIntent().getStringArrayListExtra("ingredients");

        // 3. Set Text Data
        tvName.setText(name);
        tvIngredients.setText(getString(R.string.ingredients) + "\n" +
                (ingredients != null ? TextUtils.join(", ", ingredients) : "-"));
        tvSteps.setText(getString(R.string.recipe) + "\n" + steps);

        // 4. Load Image using Local Recovery Bridge
        Uri localUri = getLocalUriFromFilename(fileName);
        Glide.with(this)
                .load(localUri)
                .placeholder(R.drawable.ic_image)
                .error(R.drawable.ic_image)
                .into(imgRecipe);

        // 5. Buttons
        findViewById(R.id.btnBack).setOnClickListener(v -> {
            Intent intent = new Intent(ViewRecipeDetailActivity.this, ViewRecipeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        findViewById(R.id.btnEdit).setOnClickListener(v -> {
            Intent intent = new Intent(this, EditRecipeActivity.class);
            intent.putExtras(getIntent()); // Pass all existing extras to EditActivity at once
            startActivity(intent);
        });
    }

    /**
     * Bridge method: Queries the device MediaStore to find the physical file
     * matching the filename string stored in Firestore.
     */
    private Uri getLocalUriFromFilename(String filename) {
        if (TextUtils.isEmpty(filename)) return null;

        String[] projection = { MediaStore.Images.Media._ID };
        String selection = MediaStore.Images.Media.DISPLAY_NAME + " = ?";

        try (Cursor cursor = getContentResolver().query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection, selection, new String[]{filename}, null)) {

            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
            }
        } catch (Exception e) { e.printStackTrace(); }
        return null;
    }
}