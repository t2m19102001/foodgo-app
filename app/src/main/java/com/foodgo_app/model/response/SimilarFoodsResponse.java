package com.foodgo_app.model.response;

import com.foodgo_app.model.RecommendedFood;

import java.util.List;

public class SimilarFoodsResponse {
    private boolean success;
    private String message;
    private List<RecommendedFood> foods;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public List<RecommendedFood> getFoods() { return foods; }
}
