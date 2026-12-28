package com.foodgo_app.ui.cart;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.foodgo_app.R;
import com.foodgo_app.adapter.CartSummaryAdapter;
import com.foodgo_app.model.SavedAddress;
import com.foodgo_app.model.response.PaymentMethodsResponse;
import com.foodgo_app.ui.address.AddEditAddressActivity;
import com.foodgo_app.ui.address.AddressListActivity;
import com.foodgo_app.ui.order.OrderTrackingActivity;
import com.foodgo_app.ui.payment.PaymentQrActivity;
import com.foodgo_app.util.CurrencyUtils;

import java.util.List;

public class CheckoutActivity extends AppCompatActivity {

    private static final int REQUEST_PICK_ADDRESS = 2001;
    private static final int REQUEST_ADD_ADDRESS = 2002;

    private CheckoutViewModel viewModel;
    private CartSummaryAdapter summaryAdapter;

    private TextView textTotal;
    private TextView textError;
    private MaterialButton btnPlaceOrder;
    private android.widget.ProgressBar progressBar;
    private View cardPaymentCod;
    private View cardPaymentVnpay;
    private View cardPaymentZalopay;
    private RadioButton radioPaymentCod;
    private RadioButton radioPaymentVnpay;
    private RadioButton radioPaymentZalopay;

    private TextInputEditText editVoucherCode;
    private MaterialButton btnApplyVoucher;
    private TextView textVoucherResult;
    private View layoutDiscount;
    private TextView textDiscount;
    private double currentTotalAmount;
    private double currentDiscountAmount;
    private double currentShippingFee;
    private View layoutShippingFee;
    private TextView textShippingFee;

    private TextView textPointsBalance;
    private TextInputEditText editPointsToRedeem;
    private MaterialButton btnApplyPoints;
    private TextView textPointsResult;
    private View layoutPointsDiscount;
    private TextView textPointsDiscount;
    private double currentPointsDiscountAmount;

    private MaterialButton btnChangeAddress;
    private MaterialButton btnAddAddress;
    private View layoutAddressFilled;
    private View layoutAddressEmpty;
    private TextView textAddressName;
    private TextView textAddressDetail;
    private TextView textAddressNote;
    private TextView textPendingStatus;
    private View layoutPendingActions;
    private MaterialButton btnResumePayment;
    private boolean isLoading;
    private boolean hasSelectedAddress;
    private boolean hasPending;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        textTotal = findViewById(R.id.text_total);
        textError = findViewById(R.id.text_error);
        btnPlaceOrder = findViewById(R.id.btn_place_order);
        progressBar = findViewById(R.id.progress_bar);
        RecyclerView recyclerSummary = findViewById(R.id.recycler_summary);

        btnChangeAddress = findViewById(R.id.btn_change_address);
        btnAddAddress = findViewById(R.id.btn_add_address);
        layoutAddressFilled = findViewById(R.id.layout_address_filled);
        layoutAddressEmpty = findViewById(R.id.layout_address_empty);
        textAddressName = findViewById(R.id.text_address_name);
        textAddressDetail = findViewById(R.id.text_address_detail);
        textAddressNote = findViewById(R.id.text_address_note);

        btnChangeAddress.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddressListActivity.class);
            intent.putExtra("pickMode", true);
            startActivityForResult(intent, REQUEST_PICK_ADDRESS);
        });
        btnAddAddress.setOnClickListener(v ->
                startActivityForResult(new Intent(this, AddEditAddressActivity.class), REQUEST_ADD_ADDRESS));

        layoutShippingFee = findViewById(R.id.layout_shipping_fee);
        textShippingFee = findViewById(R.id.text_shipping_fee);

        editVoucherCode = findViewById(R.id.edit_voucher_code);
        btnApplyVoucher = findViewById(R.id.btn_apply_voucher);
        textVoucherResult = findViewById(R.id.text_voucher_result);
        layoutDiscount = findViewById(R.id.layout_discount);
        textDiscount = findViewById(R.id.text_discount);
        btnApplyVoucher.setOnClickListener(v -> {
            String code = editVoucherCode.getText() != null ? editVoucherCode.getText().toString().trim() : "";
            viewModel.applyVoucherCode(code);
        });

        textPointsBalance = findViewById(R.id.text_points_balance);
        editPointsToRedeem = findViewById(R.id.edit_points_to_redeem);
        btnApplyPoints = findViewById(R.id.btn_apply_points);
        textPointsResult = findViewById(R.id.text_points_result);
        layoutPointsDiscount = findViewById(R.id.layout_points_discount);
        textPointsDiscount = findViewById(R.id.text_points_discount);
        btnApplyPoints.setOnClickListener(v -> {
            String raw = editPointsToRedeem.getText() != null ? editPointsToRedeem.getText().toString().trim() : "";
            int points;
            try {
                points = raw.isEmpty() ? 0 : Integer.parseInt(raw);
            } catch (NumberFormatException exception) {
                points = Integer.MAX_VALUE; // qua lon - server/ViewModel se tu choi voi thong bao ro
            }
            viewModel.applyPointsToRedeem(points);
        });

        cardPaymentCod = findViewById(R.id.card_payment_cod);
        cardPaymentVnpay = findViewById(R.id.card_payment_vnpay);
        cardPaymentZalopay = findViewById(R.id.card_payment_zalopay);
        radioPaymentCod = findViewById(R.id.radio_payment_cod);
        radioPaymentVnpay = findViewById(R.id.radio_payment_vnpay);
        radioPaymentZalopay = findViewById(R.id.radio_payment_zalopay);
        cardPaymentCod.setOnClickListener(v -> selectPaymentMethod("cod"));
        cardPaymentVnpay.setOnClickListener(v -> selectPaymentMethod("vnpay"));
        cardPaymentZalopay.setOnClickListener(v -> selectPaymentMethod("zalopay"));

        summaryAdapter = new CartSummaryAdapter();
        recyclerSummary.setLayoutManager(new LinearLayoutManager(this));
        recyclerSummary.setAdapter(summaryAdapter);

        viewModel = new ViewModelProvider(this).get(CheckoutViewModel.class);

        btnPlaceOrder.setOnClickListener(v -> viewModel.placeOrder(selectedPaymentMethod()));

        textPendingStatus = findViewById(R.id.text_pending_status);
        layoutPendingActions = findViewById(R.id.layout_pending_actions);
        btnResumePayment = findViewById(R.id.btn_resume_payment);
        btnResumePayment.setOnClickListener(v -> {
            String url = viewModel.getResumePayUrl().getValue();
            if (url != null && !url.isEmpty()) openPayment(url);
        });
        findViewById(R.id.btn_cancel_pending).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Hủy thanh toán?")
                        .setMessage("Đơn đang chờ thanh toán sẽ bị hủy, giỏ hàng vẫn được giữ nguyên để bạn chọn phương thức khác. "
                                + "Nếu bạn đã thanh toán, hãy bấm \"Kiểm tra / thanh toán lại\" trước.")
                        .setNegativeButton("Không", null)
                        .setPositiveButton("Hủy thanh toán", (dialog, which) -> viewModel.abandonPendingOrder())
                        .show());

        observeViewModel();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) return;
        if (requestCode == REQUEST_PICK_ADDRESS && data != null) {
            String addressId = data.getStringExtra("addressId");
            if (addressId != null) viewModel.selectAddress(addressId);
        } else if (requestCode == REQUEST_ADD_ADDRESS) {
            viewModel.loadAddresses();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Quay lai tu trinh duyet VNPay (hoac mo lai man hinh): cap nhat trang
        // thai don dang cho, khong tu gui lai don
        viewModel.refreshPendingStatus();
    }

    private void openPayment(String payUrl) {
        startActivity(PaymentQrActivity.newIntent(this, payUrl, currentFinalAmount()));
    }

    private void selectPaymentMethod(String method) {
        if (hasPending) return;
        radioPaymentCod.setChecked("cod".equals(method));
        radioPaymentVnpay.setChecked("vnpay".equals(method));
        radioPaymentZalopay.setChecked("zalopay".equals(method));
    }

    private String selectedPaymentMethod() {
        if (radioPaymentVnpay.isChecked()) return "vnpay";
        if (radioPaymentZalopay.isChecked()) return "zalopay";
        return "cod";
    }

    // Hien card neu server cho dung cong nay; cong thu nghiem phai noi ro voi khach
    private void bindOnlineMethod(List<PaymentMethodsResponse.Method> methods, String id,
                                  View card, RadioButton radio, TextView caption) {
        PaymentMethodsResponse.Method found = null;
        for (PaymentMethodsResponse.Method method : methods) {
            if (id.equals(method.getId())) found = method;
        }
        card.setVisibility(found != null ? View.VISIBLE : View.GONE);
        if (found == null && radio.isChecked()) selectPaymentMethod("cod");
        if (found != null && found.isSandbox()) {
            caption.setText("Môi trường thử nghiệm, không trừ tiền thật");
        }
    }

    private void observeViewModel() {
        viewModel.getPaymentMethods().observe(this, methods -> {
            bindOnlineMethod(methods, "vnpay", cardPaymentVnpay, radioPaymentVnpay,
                    findViewById(R.id.text_payment_vnpay_caption));
            bindOnlineMethod(methods, "zalopay", cardPaymentZalopay, radioPaymentZalopay,
                    findViewById(R.id.text_payment_zalopay_caption));
        });

        viewModel.getCartItems().observe(this, summaryAdapter::setItems);

        viewModel.getTotalAmount().observe(this, total -> {
            currentTotalAmount = total != null ? total : 0;
            updateTotalDisplay();
        });

        viewModel.getShippingFee().observe(this, fee -> {
            currentShippingFee = fee != null ? fee : 0;
            layoutShippingFee.setVisibility(currentShippingFee > 0 ? View.VISIBLE : View.GONE);
            textShippingFee.setText(CurrencyUtils.formatVnd(currentShippingFee));
            updateTotalDisplay();
        });
        viewModel.getShipDistanceKm().observe(this, distanceKm -> {
            if (distanceKm != null) {
                textShippingFee.setText(CurrencyUtils.formatVnd(currentShippingFee)
                        + String.format(" (~%.1fkm)", distanceKm));
            }
        });

        viewModel.getDiscountAmount().observe(this, discount -> {
            currentDiscountAmount = discount != null ? discount : 0;
            boolean hasDiscount = currentDiscountAmount > 0;
            layoutDiscount.setVisibility(hasDiscount ? View.VISIBLE : View.GONE);
            textDiscount.setText("-" + CurrencyUtils.formatVnd(currentDiscountAmount));
            updateTotalDisplay();
        });

        viewModel.getAppliedVoucherCode().observe(this, code -> {
            boolean applied = code != null && !code.isEmpty();
            if (applied) {
                textVoucherResult.setText("Áp dụng mã \"" + code + "\" thành công");
                textVoucherResult.setTextColor(getColor(R.color.colorPrimary));
                textVoucherResult.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getVoucherError().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                textVoucherResult.setText(message);
                textVoucherResult.setTextColor(getColor(R.color.error));
                textVoucherResult.setVisibility(View.VISIBLE);
                viewModel.clearVoucherError();
            }
        });

        viewModel.getLoyaltyPointsBalance().observe(this, balance ->
                textPointsBalance.setText("Điểm thưởng (Bạn có " + (balance != null ? balance : 0) + " điểm)"));

        viewModel.getPointsDiscountAmount().observe(this, discount -> {
            currentPointsDiscountAmount = discount != null ? discount : 0;
            boolean hasDiscount = currentPointsDiscountAmount > 0;
            layoutPointsDiscount.setVisibility(hasDiscount ? View.VISIBLE : View.GONE);
            textPointsDiscount.setText("-" + CurrencyUtils.formatVnd(currentPointsDiscountAmount));
            updateTotalDisplay();
        });

        viewModel.getPointsToRedeem().observe(this, points -> {
            if (points != null && points > 0) {
                textPointsResult.setText("Áp dụng " + points + " điểm thành công");
                textPointsResult.setTextColor(getColor(R.color.colorPrimary));
                textPointsResult.setVisibility(View.VISIBLE);
            } else {
                textPointsResult.setVisibility(View.GONE);
            }
        });

        viewModel.getPointsError().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                textPointsResult.setText(message);
                textPointsResult.setTextColor(getColor(R.color.error));
                textPointsResult.setVisibility(View.VISIBLE);
                viewModel.clearPointsError();
            }
        });

        viewModel.getLoading().observe(this, loadingValue -> {
            isLoading = Boolean.TRUE.equals(loadingValue);
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            updatePlaceOrderButtonState();
        });

        viewModel.getHasPendingOrder().observe(this, pending -> {
            hasPending = Boolean.TRUE.equals(pending);
            btnPlaceOrder.setText(hasPending ? "Kiểm tra / thanh toán lại" : "Đặt hàng");
            layoutPendingActions.setVisibility(hasPending ? View.VISIBLE : View.GONE);
            // Dang cho thanh toan thi khong doi phuong thuc/ma giam gia tai cho: phai huy truoc
            float alpha = hasPending ? 0.5f : 1f;
            cardPaymentCod.setAlpha(alpha);
            cardPaymentVnpay.setAlpha(alpha);
            cardPaymentZalopay.setAlpha(alpha);
            editVoucherCode.setEnabled(!hasPending);
            btnApplyVoucher.setEnabled(!hasPending);
            editPointsToRedeem.setEnabled(!hasPending);
            btnApplyPoints.setEnabled(!hasPending);
            updatePlaceOrderButtonState();
        });

        viewModel.getPendingStatus().observe(this, status -> {
            boolean show = status != null && !status.isEmpty();
            textPendingStatus.setText(status);
            textPendingStatus.setVisibility(show ? View.VISIBLE : View.GONE);
        });

        viewModel.getResumePayUrl().observe(this, url ->
                btnResumePayment.setVisibility(url != null && !url.isEmpty() ? View.VISIBLE : View.GONE));

        viewModel.getInfo().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                textError.setVisibility(View.GONE);
                viewModel.clearInfo();
            }
        });

        viewModel.getSelectedAddress().observe(this, this::bindAddress);

        viewModel.getError().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                textError.setText(message);
                textError.setVisibility(View.VISIBLE);
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });

        // VNPay/ZaloPay: don chua "ton tai" voi khach cho den khi thanh toan xong,
        // nen o day KHONG dieu huong, KHONG bao thanh cong - chi mo trinh duyet.
        // Khi khach quay lai, onResume tu kiem tra trang thai (refreshPendingStatus).
        viewModel.getPendingPayUrl().observe(this, payUrl -> {
            if (payUrl != null && !payUrl.isEmpty()) {
                Toast.makeText(this, "Đang chuyển đến trang thanh toán…", Toast.LENGTH_SHORT).show();
                openPayment(payUrl);
                viewModel.clearPendingPayUrl();
            }
        });

        // placedOrderId chi duoc set khi don THAT SU ton tai: COD ngay luc dat,
        // hoac VNPay sau khi da thanh toan thanh cong. Ca hai truong hop deu dung
        // noi "Dat hang thanh cong" vi luc nay no moi la su that.
        viewModel.getPlacedOrderId().observe(this, orderId -> {
            if (orderId != null && !orderId.isEmpty()) {
                Toast.makeText(this, "Đặt hàng thành công", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(this, OrderTrackingActivity.class);
                intent.putExtra("orderId", orderId);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
    }

    private void updateTotalDisplay() {
        textTotal.setText(CurrencyUtils.formatVnd(currentFinalAmount()));
    }

    private double currentFinalAmount() {
        return Math.max(0, currentTotalAmount - currentDiscountAmount
                - currentPointsDiscountAmount + currentShippingFee);
    }

    private void bindAddress(SavedAddress address) {
        hasSelectedAddress = address != null;
        layoutAddressFilled.setVisibility(hasSelectedAddress ? View.VISIBLE : View.GONE);
        layoutAddressEmpty.setVisibility(hasSelectedAddress ? View.GONE : View.VISIBLE);
        btnChangeAddress.setVisibility(hasSelectedAddress ? View.VISIBLE : View.GONE);
        updatePlaceOrderButtonState();

        if (!hasSelectedAddress) return;
        textAddressName.setText(address.getFullName() + " - " + address.getPhone());
        textAddressDetail.setText(address.getAddress());
        boolean hasNote = !TextUtils.isEmpty(address.getNote());
        textAddressNote.setText(address.getNote());
        textAddressNote.setVisibility(hasNote ? View.VISIBLE : View.GONE);
    }

    private void updatePlaceOrderButtonState() {
        // Don dang cho thi dung yeu cau da luu, khong can dia chi dang chon
        btnPlaceOrder.setEnabled(!isLoading && (hasSelectedAddress || hasPending));
        findViewById(R.id.btn_cancel_pending).setEnabled(!isLoading);
        btnResumePayment.setEnabled(!isLoading);
    }
}
