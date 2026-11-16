package com.foodgo_app.model;

import com.google.gson.annotations.SerializedName;

public class LoyaltyTransaction {
    @SerializedName("_id")
    private String id;
    private String orderId;
    // "earn" | "redeem" | "refund" - xem backend/migrations/014_loyalty.sql
    private String type;
    // am voi "redeem", duong voi "earn"/"refund"
    private int points;
    private int balanceAfter;
    private String note;
    private String createdAt;

    public String getId() { return id; }
    public String getOrderId() { return orderId; }
    public String getType() { return type; }
    public int getPoints() { return points; }
    public int getBalanceAfter() { return balanceAfter; }
    public String getNote() { return note; }
    public String getCreatedAt() { return createdAt; }

    public boolean isEarn() { return "earn".equals(type); }
}
