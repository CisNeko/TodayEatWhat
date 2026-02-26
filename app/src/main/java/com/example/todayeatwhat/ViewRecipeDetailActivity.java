package com.example.todayeatwhat;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

public class ViewRecipeDetailActivity extends AppCompatActivity {

    private TextView tvName, tvIngredients, tvSteps;
    private ImageView imgRecipe;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_recipe_detail);

        tvName = findViewById(R.id.tvName);
        tvIngredients = findViewById(R.id.tvIngredients);
        tvSteps = findViewById(R.id.tvSteps);
        imgRecipe = findViewById(R.id.imgRecipe);

        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(ViewRecipeDetailActivity.this, ViewRecipeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        Button btnEdit = findViewById(R.id.btnEdit);
        btnEdit.setOnClickListener(v -> {
            Intent intent = new Intent(ViewRecipeDetailActivity.this, EditRecipeActivity.class);
            intent.putExtra("id", getIntent().getStringExtra("id"));
            intent.putExtra("name", getIntent().getStringExtra("name"));
            intent.putExtra("ingredients", getIntent().getStringArrayListExtra("ingredients"));
            intent.putExtra("steps", getIntent().getStringExtra("steps"));
            intent.putExtra("imageUrl", getIntent().getStringExtra("imageUrl")); // pass image URL
            startActivity(intent);
        });

        // 获取传递过来的数据
        String id = getIntent().getStringExtra("id");
        String name = getIntent().getStringExtra("name");
        List<String> ingredients = getIntent().getStringArrayListExtra("ingredients");
        String steps = getIntent().getStringExtra("steps");
        String imageUrl = getIntent().getStringExtra("imageUrl"); // get image URL

        // 设置数据
        tvName.setText(name);
        tvIngredients.setText(getString(R.string.recipe) + " \n" + (ingredients != null ? String.join(", ", ingredients) : "-"));
        tvSteps.setText(getString(R.string.ingredients) + " \n" + steps);

        // 🔹 Load image from Firebase URL
        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(this)
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_image)
                    .error(R.drawable.ic_image)
                    .into(imgRecipe);
        } else {
            imgRecipe.setImageResource(R.drawable.ic_image);
        }

    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish(); // return to prev page
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

}
