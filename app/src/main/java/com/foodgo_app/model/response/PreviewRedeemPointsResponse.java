package com.foodgo_app.model.response;

public class PreviewRedeemPointsResponse {
    private boolean success;
    private String message;
    private int pointsToRedeem;
    private double pointsDiscountAmount;
    private double finalAmount;
    private int pointsBalance;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    // So diem server THUC SU tru, co the it hon so khach nhap neu don re hon
    public int getPointsToRedeem() { return pointsToRedeem; }
    public double getPointsDiscountAmount() { return pointsDiscountAmount; }
    public double getFinalAmount() { return finalAmount; }
    public int getPointsBalance() { return pointsBalance; }
}
