package com.foodgo_app.model.response;

import java.util.List;

// GET /api/order/payment-methods: server quyet dinh cong nao dang dung duoc
public class PaymentMethodsResponse {
    private boolean success;
    private List<Method> methods;

    public boolean isSuccess() { return success; }
    public List<Method> getMethods() { return methods; }

    public static class Method {
        private String id;
        private boolean sandbox;

        public Method() { }

        public Method(String id, boolean sandbox) {
            this.id = id;
            this.sandbox = sandbox;
        }

        public String getId() { return id; }
        // true = cong thu nghiem, khong tru tien that
        public boolean isSandbox() { return sandbox; }
    }
}
