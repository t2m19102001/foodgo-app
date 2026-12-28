package com.foodgo_app;

import static org.junit.Assert.assertEquals;

import com.foodgo_app.util.PaymentStatusHelper;

import org.junit.Test;

public class PaymentStatusHelperTest {

    @Test
    public void mapsEveryPaymentStatusToVietnameseLabel() {
        assertEquals("Đã thanh toán", PaymentStatusHelper.getDisplayName(PaymentStatusHelper.PAID));
        assertEquals("Thanh toán thất bại", PaymentStatusHelper.getDisplayName(PaymentStatusHelper.FAILED));
        assertEquals("Chưa thanh toán", PaymentStatusHelper.getDisplayName(PaymentStatusHelper.UNPAID));
    }

    @Test
    public void onlineOrdersAreNeverLabelledAsCod() {
        assertEquals("Thanh toán online qua VNPay", PaymentStatusHelper.methodLabel("vnpay"));
        assertEquals("Thanh toán online qua ZaloPay", PaymentStatusHelper.methodLabel("zalopay"));
        assertEquals("Thanh toán khi nhận hàng (COD)", PaymentStatusHelper.methodLabel("cod"));
    }

    @Test
    public void unknownStatusFallsBackToUnpaidAndNullIsHandled() {
        assertEquals("Chưa thanh toán", PaymentStatusHelper.getDisplayName("refunded"));
        assertEquals("Không xác định", PaymentStatusHelper.getDisplayName(null));
    }
}
