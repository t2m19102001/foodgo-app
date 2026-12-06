package com.foodgo_app.model;

import com.google.gson.annotations.SerializedName;

public class Notification {
    public static final String TYPE_ORDER = "order";
    public static final String TYPE_ADMIN = "admin";

    @SerializedName("_id")
    private String id;
    private String title;
    private String message;
    private boolean isRead;
    private String createdAt;
    private String type;
    private String orderId;

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return isRead; }
    public String getCreatedAt() { return createdAt; }
    public String getType() { return type; }
    public String getOrderId() { return orderId; }
    public boolean isOrderNotification() {
        return TYPE_ORDER.equals(type) && orderId != null && !orderId.isEmpty();
    }
}
