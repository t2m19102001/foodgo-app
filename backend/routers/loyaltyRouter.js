import express from "express";
import {
  getMyLoyaltyAccount,
  getMyLoyaltyTransactions,
  previewRedeemPoints,
} from "../controllers/loyaltyController.js";
import { authMiddleware } from "../middleware/auth.js";

const loyaltyRouter = express.Router();

// Khong co admin CRUD: diem chi tu dong sinh/tru qua don hang (xem
// orderController.js), man hinh nay chi doc/preview cho chinh khach dang nhap.
loyaltyRouter.get("/me", authMiddleware, getMyLoyaltyAccount);
loyaltyRouter.get("/me/transactions", authMiddleware, getMyLoyaltyTransactions);
loyaltyRouter.post("/preview-redeem", authMiddleware, previewRedeemPoints);

export default loyaltyRouter;
