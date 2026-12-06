package com.foodgo_app.ui.notification;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.foodgo_app.R;
import com.foodgo_app.adapter.NotificationAdapter;
import com.foodgo_app.model.Notification;
import com.foodgo_app.ui.order.OrderTrackingActivity;

import java.util.ArrayList;
import java.util.List;

public class NotificationActivity extends AppCompatActivity {

    private NotificationViewModel viewModel;
    private NotificationAdapter adapter;
    private TextView textEmpty;
    private android.widget.ProgressBar progressBar;
    private MaterialButton btnTabOrder;
    private MaterialButton btnTabAdmin;
    private List<Notification> allNotifications = new ArrayList<>();
    // true = tab "Don hang", false = tab "Thong bao chung"
    private boolean showingOrderTab = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification);

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        RecyclerView recyclerNotifications = findViewById(R.id.recycler_notifications);
        textEmpty = findViewById(R.id.text_empty);
        progressBar = findViewById(R.id.progress_bar);
        btnTabOrder = findViewById(R.id.btn_tab_order);
        btnTabAdmin = findViewById(R.id.btn_tab_admin);

        viewModel = new ViewModelProvider(this).get(NotificationViewModel.class);

        adapter = new NotificationAdapter(notification -> {
            if (!notification.isRead()) {
                viewModel.markAsRead(notification.getId());
            }
            if (notification.isOrderNotification()) {
                Intent intent = new Intent(this, OrderTrackingActivity.class);
                intent.putExtra("orderId", notification.getOrderId());
                startActivity(intent);
            }
        });
        recyclerNotifications.setLayoutManager(new LinearLayoutManager(this));
        recyclerNotifications.setAdapter(adapter);

        findViewById(R.id.btn_mark_all_read).setOnClickListener(v -> viewModel.markAllAsRead());

        btnTabOrder.setOnClickListener(v -> selectTab(true));
        btnTabAdmin.setOnClickListener(v -> selectTab(false));
        applyTabStyle();

        observeViewModel();
        viewModel.loadNotifications();
    }

    private void selectTab(boolean orderTab) {
        showingOrderTab = orderTab;
        applyTabStyle();
        applyFilter();
    }

    private void applyTabStyle() {
        int selectedColor = ContextCompat.getColor(this, R.color.colorPrimary);
        int unselectedColor = ContextCompat.getColor(this, R.color.text_secondary);
        btnTabOrder.setTextColor(showingOrderTab ? selectedColor : unselectedColor);
        btnTabAdmin.setTextColor(showingOrderTab ? unselectedColor : selectedColor);
    }

    private void applyFilter() {
        List<Notification> filtered = new ArrayList<>();
        for (Notification notification : allNotifications) {
            boolean isOrder = Notification.TYPE_ORDER.equals(notification.getType());
            if (isOrder == showingOrderTab) {
                filtered.add(notification);
            }
        }
        adapter.setNotifications(filtered);
        textEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void observeViewModel() {
        viewModel.getNotifications().observe(this, notifications -> {
            allNotifications = notifications != null ? notifications : new ArrayList<>();
            applyFilter();
        });

        viewModel.getLoading().observe(this, isLoading ->
                progressBar.setVisibility(Boolean.TRUE.equals(isLoading) ? View.VISIBLE : View.GONE));

        viewModel.getError().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });
    }
}
