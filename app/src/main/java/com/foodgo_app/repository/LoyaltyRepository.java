package com.foodgo_app.repository;

import android.content.Context;

import com.foodgo_app.api.ApiClient;
import com.foodgo_app.api.ApiService;
import com.foodgo_app.model.response.LoyaltyAccountResponse;
import com.foodgo_app.model.response.LoyaltyTransactionListResponse;
import com.foodgo_app.model.response.PreviewRedeemPointsRequest;
import com.foodgo_app.model.response.PreviewRedeemPointsResponse;

import retrofit2.Call;

public class LoyaltyRepository {

    private final ApiService apiService;

    public LoyaltyRepository(Context context) {
        apiService = ApiClient.getApiService(context);
    }

    public Call<LoyaltyAccountResponse> getMyLoyaltyAccount() {
        return apiService.getMyLoyaltyAccount();
    }

    public Call<LoyaltyTransactionListResponse> getMyLoyaltyTransactions() {
        return apiService.getMyLoyaltyTransactions();
    }

    public Call<PreviewRedeemPointsResponse> previewRedeemPoints(double orderAmount, int points) {
        return apiService.previewRedeemPoints(new PreviewRedeemPointsRequest(orderAmount, points));
    }
}
