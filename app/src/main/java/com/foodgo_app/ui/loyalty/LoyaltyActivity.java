package com.foodgo_app.ui.loyalty;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.foodgo_app.R;
import com.foodgo_app.adapter.LoyaltyTransactionAdapter;

public class LoyaltyActivity extends AppCompatActivity {

    private LoyaltyViewModel viewModel;
    private LoyaltyTransactionAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressBar;
    private TextView textEmpty;
    private TextView textBalance;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_loyalty);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        textBalance = findViewById(R.id.text_points_balance);
        swipeRefresh = findViewById(R.id.swipe_refresh);
        swipeRefresh.setColorSchemeResources(R.color.colorPrimary);
        progressBar = findViewById(R.id.progress_bar);
        textEmpty = findViewById(R.id.text_empty);
        RecyclerView recyclerTransactions = findViewById(R.id.recycler_transactions);

        viewModel = new ViewModelProvider(this).get(LoyaltyViewModel.class);

        adapter = new LoyaltyTransactionAdapter();
        recyclerTransactions.setLayoutManager(new LinearLayoutManager(this));
        recyclerTransactions.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(() -> viewModel.refresh());

        observeViewModel();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refresh();
        }
    }

    private void observeViewModel() {
        viewModel.getPointsBalance().observe(this, balance ->
                textBalance.setText(String.valueOf(balance != null ? balance : 0)));

        viewModel.getTransactions().observe(this, transactions -> {
            adapter.setTransactions(transactions);
            textEmpty.setVisibility(transactions == null || transactions.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.getLoading().observe(this, isLoading -> {
            if (Boolean.TRUE.equals(isLoading)) {
                if (!swipeRefresh.isRefreshing()) {
                    progressBar.setVisibility(View.VISIBLE);
                }
            } else {
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
            }
        });

        viewModel.getError().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });
    }
}
