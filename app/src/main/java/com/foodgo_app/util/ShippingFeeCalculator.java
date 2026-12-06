package com.foodgo_app.util;

/**
 * Ban sao PHIA CLIENT cua cong thuc tinh phi ship, chi de XEM TRUOC (preview)
 * truoc khi dat hang - gia tri CHINH THUC luon do server tinh lai tu toa do
 * gui len (xem backend/util/shipping.js, orderController.placeOrder).
 * Hang so o day PHAI khop voi backend de preview khong lech voi so tien
 * thuc te hien sau khi dat hang.
 */
public class ShippingFeeCalculator {

    private static final double EARTH_RADIUS_KM = 6371;
    private static final long BASE_FEE = 15000;
    private static final double BASE_FEE_KM = 3;
    private static final long PER_KM_FEE = 5000;
    private static final long MAX_FEE = 50000;

    public static class Result {
        public final long shippingFee;
        public final Double distanceKm;

        public Result(long shippingFee, Double distanceKm) {
            this.shippingFee = shippingFee;
            this.distanceKm = distanceKm;
        }
    }

    public static double haversineDistanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    // Khong co toa do (dia chi nhap tay, khong chon tren ban do/Places) -> khong
    // tinh phi ship o day, giong mac dinh phia server (SHIPPING_FLAT_FEE=0)
    public static Result calc(Double distanceKm) {
        if (distanceKm == null) {
            return new Result(0, null);
        }
        long extraKm = (long) Math.max(0, Math.ceil(distanceKm - BASE_FEE_KM));
        long fee = Math.min(BASE_FEE + extraKm * PER_KM_FEE, MAX_FEE);
        double rounded = Math.round(distanceKm * 100) / 100.0;
        return new Result(fee, rounded);
    }
}
