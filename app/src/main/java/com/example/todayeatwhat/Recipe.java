package com.example.todayeatwhat;

public class Recipe {
    private String name;
    private String ingredients;
    private String steps;
    private String userId;

    public Recipe() {
        // Firestore 需要空构造函数
    }

    public Recipe(String name, String ingredients, String steps, String userId) {
        this.name = name;
        this.ingredients = ingredients;
        this.steps = steps;
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public String getIngredients() {
        return ingredients;
    }

    public String getSteps() {
        return steps;
    }
    public String getUserId() {return userId;}
}
