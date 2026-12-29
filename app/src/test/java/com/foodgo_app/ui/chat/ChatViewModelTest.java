package com.foodgo_app.ui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.foodgo_app.model.response.ChatHistoryResponse;
import com.foodgo_app.model.response.ChatSendResponse;
import com.foodgo_app.repository.CartRepository;
import com.foodgo_app.repository.ChatRepository;
import com.foodgo_app.testutil.FakeCall;
import com.foodgo_app.util.SessionManager;
import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import retrofit2.Call;
import retrofit2.Response;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ChatViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private Application application;

    @Before
    public void setUp() {
        application = RuntimeEnvironment.getApplication();
        new SessionManager(application).saveSession("tok", "user1", "Nguyen Van A", false, false);
    }

    private void sendAndReceive(String json) {
        ChatRepository repository = new ChatRepository(application) {
            @Override
            public Call<ChatHistoryResponse> getHistory() {
                return new FakeCall<>(Response.success(
                        new Gson().fromJson("{\"success\":true,\"messages\":[]}", ChatHistoryResponse.class)));
            }

            @Override
            public Call<ChatSendResponse> sendMessage(String message) {
                return new FakeCall<>(Response.success(new Gson().fromJson(json, ChatSendResponse.class)));
            }
        };
        new ChatViewModel(application, repository).sendMessage("Có");
    }

    @Test
    public void confirmedFoodGoesIntoTheCart() {
        sendAndReceive("{\"success\":true,\"reply\":\"Đã thêm\",\"cartItems\":"
                + "[{\"food\":{\"_id\":\"f1\",\"name\":\"Bún bò Huế\",\"price\":60000},\"quantity\":2}]}");

        CartRepository cart = new CartRepository(application);
        assertEquals(2, cart.getQuantity("f1"));
        assertEquals(120000, cart.getTotalAmount(), 0.001);
    }

    @Test
    public void replyWithoutCartItemsLeavesTheCartAlone() {
        sendAndReceive("{\"success\":true,\"reply\":\"Chào bạn\"}");

        assertTrue(new CartRepository(application).getCartItems().isEmpty());
    }
}
