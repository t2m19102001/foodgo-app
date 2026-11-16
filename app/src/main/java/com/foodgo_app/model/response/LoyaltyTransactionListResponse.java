package com.foodgo_app.model.response;

import com.foodgo_app.model.LoyaltyTransaction;

import java.util.List;

public class LoyaltyTransactionListResponse {
    private boolean success;
    private String message;
    private List<LoyaltyTransaction> transactions;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public List<LoyaltyTransaction> getTransactions() { return transactions; }
}
