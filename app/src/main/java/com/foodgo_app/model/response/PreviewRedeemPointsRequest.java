package com.foodgo_app.model.response;

public class PreviewRedeemPointsRequest {
    private final double orderAmount;
    private final int points;

    public PreviewRedeemPointsRequest(double orderAmount, int points) {
        this.orderAmount = orderAmount;
        this.points = points;
    }
}
