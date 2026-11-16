package com.foodgo_app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.foodgo_app.R;
import com.foodgo_app.model.LoyaltyTransaction;
import com.foodgo_app.util.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class LoyaltyTransactionAdapter extends RecyclerView.Adapter<LoyaltyTransactionAdapter.ViewHolder> {

    private List<LoyaltyTransaction> transactions = new ArrayList<>();

    public void setTransactions(List<LoyaltyTransaction> newTransactions) {
        this.transactions = newTransactions != null ? newTransactions : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_loyalty_transaction, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(transactions.get(position));
    }

    @Override
    public int getItemCount() {
        return transactions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView note;
        private final TextView time;
        private final TextView points;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            note = itemView.findViewById(R.id.text_note);
            time = itemView.findViewById(R.id.text_time);
            points = itemView.findViewById(R.id.text_points);
        }

        void bind(LoyaltyTransaction transaction) {
            note.setText(transaction.getNote());
            time.setText(DateUtils.format(transaction.getCreatedAt()));

            boolean positive = transaction.getPoints() >= 0;
            String sign = positive ? "+" : "";
            points.setText(sign + transaction.getPoints() + " điểm");
            points.setTextColor(ContextCompat.getColor(itemView.getContext(),
                    positive ? R.color.colorPrimary : R.color.error));
        }
    }
}
