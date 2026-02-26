package com.example.todayeatwhat;

import java.util.List;

public class RecipeModel {
    private String id;
    private String name;
    private List<String> ingredients;
    private String steps;
    private String imageUrl;

    public RecipeModel() {}

    public RecipeModel(String id, String name, List<String> ingredients, String steps, String imageUrl) {
        this.id = id;
        this.name = name;
        this.ingredients = ingredients;
        this.steps = steps;
        this.imageUrl = imageUrl; // default
    }

    // Getter & Setter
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
}
