package com.foodgo_app.ui.order;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.foodgo_app.R;
import com.foodgo_app.model.EtaInfo;
import com.foodgo_app.model.Order;
import com.foodgo_app.ui.main.MainActivity;
import com.foodgo_app.ui.map.DeliveryMapActivity;
import com.foodgo_app.util.OrderStatusHelper;
import com.foodgo_app.util.PaymentStatusHelper;

public class OrderTrackingActivity extends AppCompatActivity {

    private static final long POLL_INTERVAL_MS = 5000;

    private OrderViewModel viewModel;
    private String orderId;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pollRunnable;

    private TextView textOrderCode;
    private TextView textCurrentStatus;
    private TextView textPaymentStatus;
    private TextView textCancelledNotice;
    private TextView stepPending;
    private TextView stepConfirmed;
    private TextView stepShipped;
    private TextView stepDelivered;
    private View dotPending;
    private View dotConfirmed;
    private View dotShipped;
    private View dotDelivered;
    private View line1;
    private View line2;
    private View line3;
    private View cardTimeline;
    private View cardEta;
    private TextView textEtaTotal;
    private TextView textEtaConfirm;
    private TextView textEtaPrep;
    private TextView textEtaDelivery;
    private TextView textEtaWarning;
    private View btnViewMap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_tracking);

        orderId = getIntent().getStringExtra("orderId");
        if (orderId == null) {
            Toast.makeText(this, "Không tìm thấy đơn hàng", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        textOrderCode = findViewById(R.id.text_order_code);
        textCurrentStatus = findViewById(R.id.text_current_status);
        textPaymentStatus = findViewById(R.id.text_payment_status);
        textCancelledNotice = findViewById(R.id.text_cancelled_notice);
        stepPending = findViewById(R.id.step_pending);
        stepConfirmed = findViewById(R.id.step_confirmed);
        stepShipped = findViewById(R.id.step_shipped);
        stepDelivered = findViewById(R.id.step_delivered);
        dotPending = findViewById(R.id.dot_pending);
        dotConfirmed = findViewById(R.id.dot_confirmed);
        dotShipped = findViewById(R.id.dot_shipped);
        dotDelivered = findViewById(R.id.dot_delivered);
        line1 = findViewById(R.id.line_1);
        line2 = findViewById(R.id.line_2);
        line3 = findViewById(R.id.line_3);
        cardTimeline = findViewById(R.id.card_timeline);
        cardEta = findViewById(R.id.card_eta);
        textEtaTotal = findViewById(R.id.text_eta_total);
        textEtaConfirm = findViewById(R.id.text_eta_confirm);
        textEtaPrep = findViewById(R.id.text_eta_prep);
        textEtaDelivery = findViewById(R.id.text_eta_delivery);
        textEtaWarning = findViewById(R.id.text_eta_warning);
        btnViewMap = findViewById(R.id.btn_view_map);
        btnViewMap.setOnClickListener(v -> {
            Intent intent = new Intent(this, DeliveryMapActivity.class);
            intent.putExtra("orderId", orderId);
            startActivity(intent);
        });

        String shortId = orderId.length() > 8 ? orderId.substring(orderId.length() - 8) : orderId;
        textOrderCode.setText("Đơn hàng #" + shortId);

        findViewById(R.id.btn_go_home).setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        viewModel = new ViewModelProvider(this).get(OrderViewModel.class);
        viewModel.getOrderDetail().observe(this, this::bindOrder);
        viewModel.getError().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });

        pollRunnable = () -> {
            viewModel.loadOrderDetail(orderId);
            handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
        };
    }

    @Override
    protected void onResume() {
        super.onResume();
        viewModel.loadOrderDetail(orderId);
        handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    private void bindOrder(Order order) {
        if (order == null) {
            return;
        }
        String status = order.getStatus();
        textCurrentStatus.setText(OrderStatusHelper.getDisplayName(status));
        textCurrentStatus.setTextColor(OrderStatusHelper.getColor(this, status));
        PaymentStatusHelper.applyChip(textPaymentStatus, order.getPaymentStatus());

        if ("cancelled".equals(status)) {
            textCancelledNotice.setVisibility(View.VISIBLE);
            cardTimeline.setVisibility(View.GONE);
            cardEta.setVisibility(View.GONE);
            btnViewMap.setVisibility(View.GONE);
            handler.removeCallbacksAndMessages(null);
            return;
        }

        textCancelledNotice.setVisibility(View.GONE);
        cardTimeline.setVisibility(View.VISIBLE);
        btnViewMap.setVisibility(order.hasShipCoordinates() ? View.VISIBLE : View.GONE);
        bindEta(order.getEta());

        int activeStep = stepIndex(status);
        highlightStep(stepPending, dotPending, 0, activeStep);
        highlightStep(stepConfirmed, dotConfirmed, 1, activeStep);
        highlightStep(stepShipped, dotShipped, 2, activeStep);
        highlightStep(stepDelivered, dotDelivered, 3, activeStep);
        // Doan noi sang mau khi CA HAI dau da hoan thanh (buoc truoc no xong)
        line1.setSelected(activeStep >= 1);
        line2.setSelected(activeStep >= 2);
        line3.setSelected(activeStep >= 3);

        if ("delivered".equals(status)) {
            handler.removeCallbacksAndMessages(null);
        }
    }

    // eta la null voi don dat truoc khi co Smart ETA (xem model/EtaInfo.java)
    private void bindEta(EtaInfo eta) {
        if (eta == null) {
            cardEta.setVisibility(View.GONE);
            return;
        }
        cardEta.setVisibility(View.VISIBLE);
        textEtaTotal.setText("Dự kiến giao trong khoảng " + eta.getTotalMinutes() + " phút");
        textEtaConfirm.setText("Xác nhận đơn: ~" + eta.getConfirmMinutes() + " phút");
        textEtaPrep.setText("Chuẩn bị món: ~" + eta.getPrepMinutes() + " phút");
        textEtaDelivery.setText("Giao hàng: ~" + eta.getDeliveryMinutes() + " phút");
        if (eta.isDelayed()) {
            textEtaWarning.setVisibility(View.VISIBLE);
            textEtaWarning.setText("Quán đang đông đơn, có thể trễ thêm khoảng "
                    + eta.getDelayMinutes() + " phút so với dự kiến ban đầu");
        } else {
            textEtaWarning.setVisibility(View.GONE);
        }
    }

    private int stepIndex(String status) {
        if (status == null) return -1;
        switch (status) {
            case "pending": return 0;
            case "confirmed": return 1;
            case "shipped": return 2;
            case "delivered": return 3;
            default: return -1;
        }
    }

    // Mau cham va nhan doi theo trang thai selected (xem drawable/bg_tracking_dot, color/step_text)
    private void highlightStep(TextView label, View dot, int index, int activeStep) {
        boolean done = index <= activeStep;
        label.setSelected(done);
        dot.setSelected(done);
        label.setTypeface(null, done ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }
}
