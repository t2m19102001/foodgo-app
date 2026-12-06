package com.foodgo_app.ui.payment;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.foodgo_app.R;
import com.foodgo_app.util.CurrencyUtils;
import com.foodgo_app.util.QrCodeGenerator;

/**
 * Hien mi QR cua trang thanh toan VNPay/ZaloPay (payUrl) kem so tien can tra,
 * thay vi nhay thang ra trinh duyet ngoai (xem review: "khi thanh toan bang
 * zlpay hoac vnpay thi phai hien len ma QR, phia duoi hien gia tien").
 *
 * Day la QR cua chinh trang thanh toan (de quet bang thiet bi khac hoan tat
 * giup, vi du may tinh bang/dien thoai khac), khong phai chuan VietQR ngan
 * hang - FoodGo khong co tich hop rieng de sinh VietQR that.
 */
public class PaymentQrActivity extends AppCompatActivity {

    private static final String EXTRA_PAY_URL = "extra_pay_url";
    private static final String EXTRA_AMOUNT = "extra_amount";

    public static Intent newIntent(Context context, String payUrl, double amount) {
        Intent intent = new Intent(context, PaymentQrActivity.class);
        intent.putExtra(EXTRA_PAY_URL, payUrl);
        intent.putExtra(EXTRA_AMOUNT, amount);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment_qr);

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        String payUrl = getIntent().getStringExtra(EXTRA_PAY_URL);
        double amount = getIntent().getDoubleExtra(EXTRA_AMOUNT, 0);

        ImageView imageQr = findViewById(R.id.image_qr);
        TextView textAmount = findViewById(R.id.text_amount);
        textAmount.setText(CurrencyUtils.formatVnd(amount));

        if (payUrl != null) {
            try {
                int sizePx = (int) (240 * getResources().getDisplayMetrics().density);
                imageQr.setImageBitmap(QrCodeGenerator.generate(payUrl, sizePx));
            } catch (Exception e) {
                // QR chi la tien ich hien thi them - loi o day khong chan thanh toan,
                // khach van bam duoc nut "Thanh toan tren may nay"
            }
        }

        findViewById(R.id.btn_pay_on_this_device).setOnClickListener(v -> {
            if (payUrl != null && !payUrl.isEmpty()) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(payUrl)));
            }
        });

        findViewById(R.id.btn_check_status).setOnClickListener(v -> finish());
    }
}
