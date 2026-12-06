package com.foodgo_app.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.ListPopupWindow;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.textfield.TextInputEditText;
import com.foodgo_app.R;
import com.foodgo_app.adapter.CategoryAdapter;
import com.foodgo_app.adapter.FoodAdapter;
import com.foodgo_app.adapter.RecommendationAdapter;
import com.foodgo_app.model.Category;
import com.foodgo_app.model.Food;
import com.foodgo_app.repository.CartRepository;
import com.foodgo_app.ui.home.FoodDetailActivity;
import com.foodgo_app.ui.main.MainActivity;
import com.foodgo_app.util.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment {

    private HomeViewModel viewModel;
    private CartRepository cartRepository;
    private FoodAdapter foodAdapter;
    private CategoryAdapter categoryAdapter;
    private RecommendationAdapter forYouAdapter;
    private RecommendationAdapter topRatedAdapter;
    private String selectedCategory = null;

    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressBar;
    private TextView textEmpty;
    private View layoutForYou;
    private View layoutTopRated;
    private View layoutAiSearchBanner;
    private TextInputEditText editSearch;
    private ListPopupWindow searchSuggestionPopup;
    private ArrayAdapter<String> searchSuggestionAdapter;
    private List<Food> currentSuggestions = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        cartRepository = new CartRepository(requireContext());

        RecyclerView recyclerFood = view.findViewById(R.id.recycler_food);
        RecyclerView recyclerCategory = view.findViewById(R.id.recycler_category);
        RecyclerView recyclerForYou = view.findViewById(R.id.recycler_for_you);
        RecyclerView recyclerTopRated = view.findViewById(R.id.recycler_top_rated);
        editSearch = view.findViewById(R.id.edit_search);
        swipeRefresh = view.findViewById(R.id.swipe_refresh);
        swipeRefresh.setColorSchemeResources(R.color.colorPrimary);

        layoutForYou = view.findViewById(R.id.layout_for_you);
        layoutTopRated = view.findViewById(R.id.layout_top_rated);
        layoutAiSearchBanner = view.findViewById(R.id.layout_ai_search_banner);
        view.findViewById(R.id.btn_clear_ai_search).setOnClickListener(v -> editSearch.setText(""));

        String userName = new SessionManager(requireContext()).getUserName();
        TextView textGreeting = view.findViewById(R.id.text_greeting);
        if (userName != null && !userName.isEmpty()) {
            textGreeting.setText("Xin chào, " + userName + "!");
        }
        progressBar = view.findViewById(R.id.progress_bar);
        textEmpty = view.findViewById(R.id.text_empty);

        foodAdapter = new FoodAdapter(
                food -> {
                    Intent intent = new Intent(getActivity(), FoodDetailActivity.class);
                    intent.putExtra("foodId", food.getId());
                    startActivity(intent);
                },
                cartRepository,
                () -> {
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).updateCartBadge();
                    }
                }
        );
        recyclerFood.setLayoutManager(new GridLayoutManager(getContext(), 2));
        recyclerFood.setAdapter(foodAdapter);

        categoryAdapter = new CategoryAdapter(category -> {
            if (category.getName() != null && category.getName().equals(selectedCategory)) {
                selectedCategory = null;
            } else {
                selectedCategory = category.getName();
            }
            categoryAdapter.setSelected(selectedCategory);
            viewModel.filterByCategory(selectedCategory);
        });
        recyclerCategory.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        recyclerCategory.setAdapter(categoryAdapter);

        RecommendationAdapter.OnItemClickListener openFoodDetail = item -> {
            Intent intent = new Intent(getActivity(), FoodDetailActivity.class);
            intent.putExtra("foodId", item.getFood().getId());
            startActivity(intent);
        };
        forYouAdapter = new RecommendationAdapter(openFoodDetail);
        recyclerForYou.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        recyclerForYou.setAdapter(forYouAdapter);
        topRatedAdapter = new RecommendationAdapter(openFoodDetail);
        recyclerTopRated.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        recyclerTopRated.setAdapter(topRatedAdapter);

        setupSearchSuggestionPopup();

        editSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.search(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        // Bam nut tim kiem (IME action) tren ban phim = goi AI Search; go binh
        // thuong van loc client-side tuc thi nhu truoc (TextWatcher o tren)
        editSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                searchSuggestionPopup.dismiss();
                viewModel.aiSearch(editSearch.getText() != null ? editSearch.getText().toString() : "");
                return true;
            }
            return false;
        });
        editSearch.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                searchSuggestionPopup.dismiss();
            } else if (!currentSuggestions.isEmpty()) {
                searchSuggestionPopup.show();
            }
        });

        swipeRefresh.setOnRefreshListener(() -> {
            viewModel.loadFoods();
            viewModel.loadCategories();
        });

        observeViewModel();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Gio hang co the da doi o man khac (Gio hang, Chi tiet mon...): ve lai
        // Trang chu phai thay dung so luong moi tren stepper cua tung card
        if (foodAdapter != null) {
            foodAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (searchSuggestionPopup != null) {
            searchSuggestionPopup.dismiss();
        }
    }

    // Dropdown goi y ten mon xo xuong duoi o tim kiem khi dang go (xem review)
    private void setupSearchSuggestionPopup() {
        searchSuggestionAdapter = new ArrayAdapter<>(requireContext(),
                R.layout.item_search_suggestion, android.R.id.text1, new ArrayList<>());
        searchSuggestionPopup = new ListPopupWindow(requireContext());
        searchSuggestionPopup.setAdapter(searchSuggestionAdapter);
        searchSuggestionPopup.setAnchorView(editSearch);
        searchSuggestionPopup.setModal(false);
        searchSuggestionPopup.setOnItemClickListener((parent, view, position, id) -> {
            if (position < currentSuggestions.size()) {
                Food food = currentSuggestions.get(position);
                editSearch.setText(food.getName());
                editSearch.setSelection(editSearch.getText().length());
                searchSuggestionPopup.dismiss();
                Intent intent = new Intent(getActivity(), FoodDetailActivity.class);
                intent.putExtra("foodId", food.getId());
                startActivity(intent);
            }
        });
    }

    private void observeViewModel() {
        viewModel.getFoodList().observe(getViewLifecycleOwner(), foods -> {
            foodAdapter.setFoods(foods);
            textEmpty.setVisibility(foods == null || foods.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.getCategoryList().observe(getViewLifecycleOwner(), categories -> {
            categoryAdapter.setCategories(categories);
        });

        viewModel.getLoading().observe(getViewLifecycleOwner(), isLoading -> {
            if (Boolean.TRUE.equals(isLoading)) {
                if (!swipeRefresh.isRefreshing()) {
                    progressBar.setVisibility(View.VISIBLE);
                }
            } else {
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
            }
        });

        viewModel.getError().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty() && getContext() != null) {
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });

        viewModel.getForYou().observe(getViewLifecycleOwner(), items -> {
            forYouAdapter.setItems(items);
            layoutForYou.setVisibility(forYouAdapter.isEmpty() ? View.GONE : View.VISIBLE);
        });
        viewModel.getTopRated().observe(getViewLifecycleOwner(), items -> {
            topRatedAdapter.setItems(items);
            layoutTopRated.setVisibility(topRatedAdapter.isEmpty() ? View.GONE : View.VISIBLE);
        });
        viewModel.getAiSearchActive().observe(getViewLifecycleOwner(), active ->
                layoutAiSearchBanner.setVisibility(Boolean.TRUE.equals(active) ? View.VISIBLE : View.GONE));

        viewModel.getSearchSuggestions().observe(getViewLifecycleOwner(), suggestions -> {
            currentSuggestions = suggestions != null ? suggestions : new ArrayList<>();
            searchSuggestionAdapter.clear();
            for (Food food : currentSuggestions) {
                searchSuggestionAdapter.add(food.getName());
            }
            searchSuggestionAdapter.notifyDataSetChanged();
            if (currentSuggestions.isEmpty() || !editSearch.isFocused()) {
                searchSuggestionPopup.dismiss();
            } else {
                searchSuggestionPopup.show();
            }
        });
    }
}
