package com.foodgo_app.model.response;

import com.foodgo_app.model.CartItem;

import java.util.List;

public class ChatSendResponse {
    private boolean success;
    private String message;
    private String reply;
    // true khi Gemini loi/timeout - reply luc nay la thong bao xin loi chung,
    // khong phai cau tra loi thuc cua AI (xem chatController.js)
    private boolean degraded;
    // Mon khach vua dong y them; null khi server cu chua tra truong nay
    private List<CartItem> cartItems;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public String getReply() { return reply; }
    public boolean isDegraded() { return degraded; }
    public List<CartItem> getCartItems() { return cartItems; }
}
