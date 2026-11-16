package com.foodgo_app.model.response;

public class PreviewRedeemPointsResponse {
    private boolean success;
    private String message;
    private double pointsDiscountAmount;
    private double finalAmount;
    private int pointsBalance;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public double getPointsDiscountAmount() { return pointsDiscountAmount; }
    public double getFinalAmount() { return finalAmount; }
    public int getPointsBalance() { return pointsBalance; }
}
