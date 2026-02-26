package com.example.todayeatwhat;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Locale;

public abstract class BaseRecipeActivity extends AppCompatActivity {

    protected EditText edtName, edtIngredients, edtSteps;
    protected Button btnSave, btnChooseImage;
    protected ImageView imgPreview;
    protected FirebaseFirestore db;
    protected Uri imageUri;

    protected static final int PICK_IMAGE_REQUEST = 1;
    protected static final String PREFS_NAME = "RecipePrefs";

    protected String recipeId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_recipe);

        edtName = findViewById(R.id.edtName);
        edtIngredients = findViewById(R.id.edtIngredients);
        edtSteps = findViewById(R.id.edtSteps);
        btnSave = findViewById(R.id.btnSave);
        btnChooseImage = findViewById(R.id.btnChooseImage);
        imgPreview = findViewById(R.id.imgPreview);

        db = FirebaseFirestore.getInstance();

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        btnChooseImage.setOnClickListener(v -> openFileChooser());
        btnSave.setOnClickListener(v -> onSaveClicked());
    }

    /**
     * 打开文件选择器（持久化 URI 权限）
     */
    protected void openFileChooser() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        //intent.addCategory(Intent.CATEGORY_OPENABLE);
        //intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        //intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, PICK_IMAGE_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null && data.getData() != null) {
            imageUri = data.getData();
            imgPreview.setImageURI(imageUri);

            // 保存长期权限
            final int takeFlags = data.getFlags()
                    & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            try {
                getContentResolver().takePersistableUriPermission(imageUri, takeFlags);
                Log.d("BaseRecipe", "已获取持久化权限, uri=" + imageUri.toString());
            } catch (SecurityException e) {
                Log.e("BaseRecipe", "持久化权限失败: " + e.getMessage());
            }
        }
    }

    /**
     * 从 SharedPreferences 加载图片
     */
    /*
    protected void loadImageFromPrefs(String recipeId) {
        String localUri = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString("image_" + recipeId, null);

        if (localUri != null) {
            Glide.with(this).load(Uri.parse(localUri)).into(imgPreview);
            imageUri = Uri.parse(localUri);
        }
    }
    */

    /**
     * 保存/更新时存储图片到 SharedPreferences
     */
    /*
    protected void saveImageToPrefs(String recipeId) {
        if (imageUri != null) {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            SharedPreferences.Editor editor = prefs.edit();
            String key = "image_" + recipeId;
            editor.putString(key, imageUri.toString());
            editor.apply();
            //Log.d("BaseRecipe", "保存图片到 SharedPreferences: key=" + key + ", uri=" + imageUri.toString());
        }
    }
     */

    /**
     * Load image from cloud URL (used in EditRecipeActivity)
     */
    protected void loadImageFromUrl(String imageUrl) {
        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(this)
                    .load(imageUrl)
                    .into(imgPreview);
        }
    }

    /**
     * 由子类实现：保存逻辑（新增/更新）
     */
    protected abstract void onSaveClicked();

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences("UserPrefs", MODE_PRIVATE);
        String lang = prefs.getString("language", "en");
        Context context = setLocale(newBase, lang);
        super.attachBaseContext(context);
    }

    public static Context setLocale(Context context, String langCode) {
        Locale locale = new Locale(langCode);
        Locale.setDefault(locale);
        Configuration config = context.getResources().getConfiguration();
        config.setLocale(locale);
        return context.createConfigurationContext(config);
    }

    public String getRealPathFromURI(Uri uri) {
        String result = null;
        String[] proj = { android.provider.MediaStore.Images.Media.DATA };

        android.database.Cursor cursor = getContentResolver().query(uri, proj, null, null, null);

        if (cursor != null) {
            if (cursor.moveToFirst()) {
                int columnIndex = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Images.Media.DATA);
                result = cursor.getString(columnIndex);
            }
            cursor.close();
        }
        return result;
    }

}
