package com.example.todayeatwhat;

import java.util.ArrayList;
import java.util.List;

public class RecipeModel {
    private String id;
    private String name;
    private List<String> ingredients;
    private String steps;
    private String imageUrl;

    // 🌟 UPDATED: Changed from a single String to a List to handle multiple categories
    private List<String> categories;

    private int cookCount = 0;

    // Empty constructor required for Firestore automatic data mapping
    public RecipeModel() {
        this.categories = new ArrayList<>();
        this.ingredients = new ArrayList<>();
    }

    public RecipeModel(String id, String name, List<String> ingredients, String steps, String imageUrl) {
        this.id = id;
        this.name = name;
        this.ingredients = ingredients;
        this.steps = steps;
        this.imageUrl = imageUrl;
        this.categories = new ArrayList<>(); // Safe layout initialization
    }

    // ================= GETTERS & SETTERS =================

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<String> getIngredients() { return ingredients; }
    public void setIngredients(List<String> ingredients) { this.ingredients = ingredients; }

    public String getSteps() { return steps; }
    public void setSteps(String steps) { this.steps = steps; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    // 🌟 UPDATED: List-based accessors for multi-category structure mapping
    public List<String> getCategories() {
        return categories != null ? categories : new ArrayList<>();
    }
    public void setCategories(List<String> categories) {
        this.categories = categories;
    }
    public int getCookCount() { return cookCount; }
    public void setCookCount(int cookCount) { this.cookCount = cookCount; }
}