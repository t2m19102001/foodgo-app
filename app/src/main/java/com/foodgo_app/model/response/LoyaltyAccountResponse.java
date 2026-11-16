package com.foodgo_app.model.response;

import com.foodgo_app.model.LoyaltyAccount;

public class LoyaltyAccountResponse {
    private boolean success;
    private String message;
    private LoyaltyAccount account;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public LoyaltyAccount getAccount() { return account; }
}
