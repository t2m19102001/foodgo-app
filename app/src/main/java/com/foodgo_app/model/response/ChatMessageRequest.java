package com.foodgo_app.model.response;

public class ChatMessageRequest {
    private final String message;
    // Bao cho server biet ban app nay tu them duoc cartItems vao gio
    private final boolean canAddToCart = true;

    public ChatMessageRequest(String message) {
        this.message = message;
    }
}
