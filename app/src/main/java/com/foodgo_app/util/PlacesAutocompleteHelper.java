package com.foodgo_app.util;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;

import androidx.appcompat.widget.ListPopupWindow;

import com.foodgo_app.R;
import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.AutocompletePrediction;
import com.google.android.libraries.places.api.model.AutocompleteSessionToken;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.net.FetchPlaceRequest;
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest;
import com.google.android.libraries.places.api.net.PlacesClient;

import java.util.ArrayList;
import java.util.List;

/**
 * Gan goi y dia chi (Google Places Autocomplete) vao mot EditText: xo xuong
 * danh sach dia chi gan dung khi khach go, bam vao 1 ket qua se tra ve dia chi
 * day du kem toa do (lat/lng) qua listener.
 *
 * Can ban:
 * - MAPS_API_KEY (xem AndroidManifest meta-data com.google.android.geo.API_KEY)
 *   phai duoc bat quyen "Places API" tren Google Cloud Console - cung mot key
 *   voi Maps SDK nhung la API rieng, phai bat rieng.
 * - Neu key rong hoac chua bat Places, isAvailable() tra ve false va man goi
 *   (EditProfileActivity/AddEditAddressActivity) tu rot ve nhap tay nhu truoc,
 *   KHONG crash app.
 */
public class PlacesAutocompleteHelper {

    public interface OnPlaceSelectedListener {
        void onPlaceSelected(String address, double lat, double lng);
    }

    private static boolean initAttempted = false;
    private static boolean available = false;

    private final PlacesClient placesClient;
    private final ListPopupWindow popupWindow;
    private final ArrayAdapter<String> adapter;
    private final Handler debounceHandler = new Handler(Looper.getMainLooper());
    private List<AutocompletePrediction> currentPredictions = new ArrayList<>();
    private AutocompleteSessionToken sessionToken = AutocompleteSessionToken.newInstance();
    private Runnable pendingFetch;

    public static boolean isAvailable(Context context) {
        ensureInitialized(context);
        return available;
    }

    private static synchronized void ensureInitialized(Context context) {
        if (initAttempted) return;
        initAttempted = true;
        String apiKey = readApiKey(context);
        if (apiKey == null || apiKey.trim().isEmpty()) {
            available = false;
            return;
        }
        try {
            if (!Places.isInitialized()) {
                Places.initialize(context.getApplicationContext(), apiKey);
            }
            available = true;
        } catch (Exception e) {
            available = false;
        }
    }

    private static String readApiKey(Context context) {
        try {
            ApplicationInfo info = context.getPackageManager().getApplicationInfo(
                    context.getPackageName(), PackageManager.GET_META_DATA);
            Bundle metaData = info.metaData;
            return metaData != null ? metaData.getString("com.google.android.geo.API_KEY") : null;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    public PlacesAutocompleteHelper(Context context, EditText editText, OnPlaceSelectedListener listener) {
        ensureInitialized(context);
        placesClient = Places.createClient(context);
        adapter = new ArrayAdapter<>(context, R.layout.item_dropdown_category, new ArrayList<>());
        popupWindow = new ListPopupWindow(context);
        popupWindow.setAdapter(adapter);
        popupWindow.setAnchorView(editText);
        popupWindow.setModal(false);
        popupWindow.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= currentPredictions.size()) return;
            AutocompletePrediction prediction = currentPredictions.get(position);
            String fullText = prediction.getFullText(null).toString();
            editText.setText(fullText);
            editText.setSelection(fullText.length());
            popupWindow.dismiss();
            resolvePlace(prediction, listener);
        });

        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                scheduleFetch(s.toString(), editText);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        editText.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) popupWindow.dismiss();
        });
    }

    // Debounce 350ms de khong goi API Places lien tuc tren tung ky tu
    private void scheduleFetch(String query, EditText anchor) {
        if (pendingFetch != null) debounceHandler.removeCallbacks(pendingFetch);
        if (query == null || query.trim().length() < 3) {
            popupWindow.dismiss();
            return;
        }
        pendingFetch = () -> fetchPredictions(query, anchor);
        debounceHandler.postDelayed(pendingFetch, 350);
    }

    private void fetchPredictions(String query, EditText anchor) {
        FindAutocompletePredictionsRequest request = FindAutocompletePredictionsRequest.builder()
                .setSessionToken(sessionToken)
                .setCountries("VN")
                .setQuery(query)
                .build();
        placesClient.findAutocompletePredictions(request).addOnSuccessListener(response -> {
            currentPredictions = response.getAutocompletePredictions();
            adapter.clear();
            for (AutocompletePrediction prediction : currentPredictions) {
                adapter.add(prediction.getFullText(null).toString());
            }
            adapter.notifyDataSetChanged();
            if (currentPredictions.isEmpty() || !anchor.isFocused()) {
                popupWindow.dismiss();
            } else {
                popupWindow.show();
            }
        }).addOnFailureListener(e -> popupWindow.dismiss());
    }

    private void resolvePlace(AutocompletePrediction prediction, OnPlaceSelectedListener listener) {
        List<Place.Field> fields = List.of(Place.Field.ADDRESS, Place.Field.LAT_LNG);
        FetchPlaceRequest request = FetchPlaceRequest.builder(prediction.getPlaceId(), fields)
                .setSessionToken(sessionToken)
                .build();
        placesClient.fetchPlace(request).addOnSuccessListener(response -> {
            Place place = response.getPlace();
            if (listener != null && place.getLatLng() != null) {
                String address = place.getAddress() != null
                        ? place.getAddress() : prediction.getFullText(null).toString();
                listener.onPlaceSelected(address, place.getLatLng().latitude, place.getLatLng().longitude);
            }
            // Session token chi dung mot lan (tu luc go toi luc chon xong), tao moi cho lan sau
            sessionToken = AutocompleteSessionToken.newInstance();
        }).addOnFailureListener(e -> {
            sessionToken = AutocompleteSessionToken.newInstance();
        });
    }

    public void dismiss() {
        if (pendingFetch != null) debounceHandler.removeCallbacks(pendingFetch);
        popupWindow.dismiss();
    }
}
