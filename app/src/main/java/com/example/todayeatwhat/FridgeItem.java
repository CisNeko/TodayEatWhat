package com.example.todayeatwhat;

import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class FridgeItem {

    private String id;
    private String name;
    private double price;
    private long bestBeforeDate;
    private long purchaseDate;
    private String section;
    private String userId;
    private int useTime;

    private String imageUri;

    public FridgeItem() {
    }

    public FridgeItem(String id, String name, double price, long bestBeforeDate,
                      long purchaseDate, String section, String userId) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.bestBeforeDate = bestBeforeDate;
        this.purchaseDate = purchaseDate;
        this.section = section;
        this.userId = userId;
        this.useTime = 1; // default 1
    }

    // --- Getter / Setter ---
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public long getBestBeforeDate() { return bestBeforeDate; }
    public void setBestBeforeDate(long bestBeforeDate) { this.bestBeforeDate = bestBeforeDate; }

    public long getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(long purchaseDate) { this.purchaseDate = purchaseDate; }

    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public int getUseTime() { return useTime; }
    public void setUseTime(int useTime) { this.useTime = useTime; }

    public String getImageUri() {
        return imageUri;
    }

    public void setImageUri(String imageUri) {
        this.imageUri = imageUri;
    }

    @Override
    public String toString() {
        return "FridgeItem{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", price=" + price +
                ", bestBeforeDate=" + bestBeforeDate +
                ", purchaseDate=" + purchaseDate +
                ", section='" + section + '\'' +
                ", userId='" + userId + '\'' +
                ", useTime=" + useTime +
                '}';
    }


}
