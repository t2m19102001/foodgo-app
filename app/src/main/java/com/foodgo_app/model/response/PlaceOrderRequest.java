package com.foodgo_app.model.response;

import com.foodgo_app.model.Address;
import com.foodgo_app.model.OrderItem;

import java.util.List;

public class PlaceOrderRequest {
    private final List<OrderItem> items;
    private final double amount;
    private final Address address;
    private final String clientRequestId;
    private final String paymentMethod;
    // null/rong = khong dung ma giam gia
    private final String voucherCode;
    // null/0 = khong doi diem thuong
    private final Integer pointsToRedeem;

    public PlaceOrderRequest(List<OrderItem> items, double amount, Address address, String clientRequestId,
                              String paymentMethod, String voucherCode, Integer pointsToRedeem) {
        this.items = items;
        this.amount = amount;
        this.address = address;
        this.clientRequestId = clientRequestId;
        this.paymentMethod = paymentMethod;
        this.voucherCode = voucherCode;
        this.pointsToRedeem = pointsToRedeem;
    }

    public String getClientRequestId() { return clientRequestId; }
    public List<OrderItem> getItems() { return items; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getVoucherCode() { return voucherCode; }
    public Integer getPointsToRedeem() { return pointsToRedeem; }
}
