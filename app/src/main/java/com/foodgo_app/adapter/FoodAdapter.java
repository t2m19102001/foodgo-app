package com.foodgo_app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.foodgo_app.R;
import com.foodgo_app.model.Food;
import com.foodgo_app.repository.CartRepository;
import com.foodgo_app.util.CurrencyUtils;
import com.foodgo_app.util.ImageUrlHelper;

import java.util.ArrayList;
import java.util.List;

public class FoodAdapter extends RecyclerView.Adapter<FoodAdapter.FoodViewHolder> {

    public interface OnFoodClickListener {
        void onFoodClick(Food food);
    }

    // Goi moi khi gio hang thay doi (them/tang/giam ngay tren card) de man hinh
    // chu cap nhat badge gio hang
    public interface OnCartChangedListener {
        void onCartChanged();
    }

    private List<Food> foods = new ArrayList<>();
    private final OnFoodClickListener listener;
    private final OnCartChangedListener cartChangedListener;
    private final CartRepository cartRepository;

    public FoodAdapter(OnFoodClickListener listener, CartRepository cartRepository,
                        OnCartChangedListener cartChangedListener) {
        this.listener = listener;
        this.cartRepository = cartRepository;
        this.cartChangedListener = cartChangedListener;
    }

    public void setFoods(List<Food> newFoods) {
        this.foods = newFoods != null ? newFoods : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public FoodViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_food, parent, false);
        return new FoodViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull FoodViewHolder holder, int position) {
        Food food = foods.get(position);
        holder.bind(food, listener, cartRepository, cartChangedListener);
    }

    @Override
    public int getItemCount() {
        return foods.size();
    }

    static class FoodViewHolder extends RecyclerView.ViewHolder {
        private final ImageView image;
        private final TextView name;
        private final TextView price;
        private final TextView soldOut;
        private final View btnQuickAdd;
        private final View layoutStepper;
        private final TextView textQuantity;
        private final View btnDecrease;
        private final View btnIncrease;

        FoodViewHolder(@NonNull View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.image_food);
            name = itemView.findViewById(R.id.text_food_name);
            price = itemView.findViewById(R.id.text_food_price);
            soldOut = itemView.findViewById(R.id.text_sold_out);
            btnQuickAdd = itemView.findViewById(R.id.btn_quick_add);
            layoutStepper = itemView.findViewById(R.id.layout_stepper);
            textQuantity = itemView.findViewById(R.id.text_quantity);
            btnDecrease = itemView.findViewById(R.id.btn_decrease);
            btnIncrease = itemView.findViewById(R.id.btn_increase);
        }

        void bind(Food food, OnFoodClickListener listener, CartRepository cartRepository,
                  OnCartChangedListener cartChangedListener) {
            name.setText(food.getName());
            price.setText(CurrencyUtils.formatVnd(food.getPrice()));
            Glide.with(itemView.getContext())
                    .load(ImageUrlHelper.getImageUrl(food.getImage()))
                    .placeholder(R.drawable.placeholder_food)
                    .error(R.drawable.placeholder_food)
                    .centerCrop()
                    .into(image);

            // Mon het hang: anh mo di, hien nhan va an nut them/stepper
            boolean available = food.isAvailable();
            soldOut.setVisibility(available ? View.GONE : View.VISIBLE);
            image.setAlpha(available ? 1f : 0.45f);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onFoodClick(food);
                }
            });

            if (!available) {
                btnQuickAdd.setVisibility(View.GONE);
                layoutStepper.setVisibility(View.GONE);
                return;
            }

            refreshQuantityUi(food, cartRepository);

            btnQuickAdd.setOnClickListener(v -> {
                cartRepository.addToCart(food);
                refreshQuantityUi(food, cartRepository);
                if (cartChangedListener != null) {
                    cartChangedListener.onCartChanged();
                }
            });
            btnIncrease.setOnClickListener(v -> {
                cartRepository.addToCart(food);
                refreshQuantityUi(food, cartRepository);
                if (cartChangedListener != null) {
                    cartChangedListener.onCartChanged();
                }
            });
            btnDecrease.setOnClickListener(v -> {
                int quantity = cartRepository.getQuantity(food.getId()) - 1;
                cartRepository.updateQuantity(food.getId(), quantity);
                refreshQuantityUi(food, cartRepository);
                if (cartChangedListener != null) {
                    cartChangedListener.onCartChanged();
                }
            });
        }

        private void refreshQuantityUi(Food food, CartRepository cartRepository) {
            int quantity = cartRepository.getQuantity(food.getId());
            if (quantity > 0) {
                btnQuickAdd.setVisibility(View.GONE);
                layoutStepper.setVisibility(View.VISIBLE);
                textQuantity.setText(String.valueOf(quantity));
            } else {
                btnQuickAdd.setVisibility(View.VISIBLE);
                layoutStepper.setVisibility(View.GONE);
            }
        }
    }
}
