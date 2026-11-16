package com.foodgo_app.ui.loyalty;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodgo_app.model.LoyaltyTransaction;
import com.foodgo_app.model.response.LoyaltyAccountResponse;
import com.foodgo_app.model.response.LoyaltyTransactionListResponse;
import com.foodgo_app.repository.LoyaltyRepository;
import com.foodgo_app.util.ApiErrorUtils;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoyaltyViewModel extends AndroidViewModel {

    private final LoyaltyRepository loyaltyRepository;

    private final MutableLiveData<Integer> pointsBalance = new MutableLiveData<>(0);
    private final MutableLiveData<List<LoyaltyTransaction>> transactions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();

    public LoyaltyViewModel(@NonNull Application application) {
        super(application);
        loyaltyRepository = new LoyaltyRepository(application);
    }

    public LiveData<Integer> getPointsBalance() { return pointsBalance; }
    public LiveData<List<LoyaltyTransaction>> getTransactions() { return transactions; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<String> getError() { return error; }
    public void clearError() { error.setValue(null); }

    public void refresh() {
        loading.setValue(true);
        loyaltyRepository.getMyLoyaltyAccount().enqueue(new Callback<LoyaltyAccountResponse>() {
            @Override
            public void onResponse(@NonNull Call<LoyaltyAccountResponse> call, @NonNull Response<LoyaltyAccountResponse> response) {
                LoyaltyAccountResponse body = response.body();
                if (response.isSuccessful() && body != null && body.isSuccess() && body.getAccount() != null) {
                    pointsBalance.setValue(body.getAccount().getPointsBalance());
                }
            }

            @Override
            public void onFailure(@NonNull Call<LoyaltyAccountResponse> call, @NonNull Throwable t) {
                // Khong chan UI vi loi tai so du - danh sach giao dich ben duoi
                // van bao loi day du neu mang thuc su co van de.
            }
        });

        loyaltyRepository.getMyLoyaltyTransactions().enqueue(new Callback<LoyaltyTransactionListResponse>() {
            @Override
            public void onResponse(@NonNull Call<LoyaltyTransactionListResponse> call, @NonNull Response<LoyaltyTransactionListResponse> response) {
                loading.setValue(false);
                LoyaltyTransactionListResponse body = response.body();
                if (response.isSuccessful() && body != null && body.isSuccess()) {
                    transactions.setValue(body.getTransactions() != null ? body.getTransactions() : new ArrayList<>());
                } else {
                    error.setValue(body != null ? body.getMessage()
                            : ApiErrorUtils.getMessage(response, "Không thể tải lịch sử điểm thưởng"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<LoyaltyTransactionListResponse> call, @NonNull Throwable t) {
                loading.setValue(false);
                error.setValue("Không thể kết nối tới server: " + t.getMessage());
            }
        });
    }
}
