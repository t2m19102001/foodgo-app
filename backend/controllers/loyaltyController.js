// Diem thuong - tu phuc vu cho khach hang (xem migration 014). Khong co admin
// CRUD: diem chi sinh ra tu don giao thanh cong, tru ra tu don dat hang co
// doi diem - ca hai deu nam trong orderController.js (transaction dat hang/
// doi trang thai), KHONG o day.
import { findLoyaltyAccount, listLoyaltyTransactions } from "../db/loyalty.js";
import { mapLoyaltyAccount, mapLoyaltyTransaction } from "../db/mappers.js";
import { calcPointsDiscount, capPointsToRedeem, invalidPointsToRedeem } from "../util/loyalty.js";
import { invalidInt, firstProblem } from "../util/validate.js";
import { parseOptionalPagination, resolveLimits, buildMeta } from "../util/pagination.js";
import logger from "../util/logger.js";

export const getMyLoyaltyAccount = async (req, res) => {
  try {
    const row = await findLoyaltyAccount(req.userId);
    res.json({ success: true, account: mapLoyaltyAccount(row) || { pointsBalance: 0 } });
  } catch (error) {
    logger.error("Get loyalty account error:", error);
    res.status(500).json({ success: false, message: "Lỗi khi lấy thông tin điểm thưởng" });
  }
};

export const getMyLoyaltyTransactions = async (req, res) => {
  try {
    const pagination = parseOptionalPagination(req.query);
    if (pagination.invalid) {
      return res.status(400).json({ success: false, message: "Tham số phân trang không hợp lệ" });
    }
    const { limit, skip } = resolveLimits(pagination);
    const { rows, total } = await listLoyaltyTransactions(req.userId, { limit, skip });

    res.json({
      success: true,
      transactions: rows.map(mapLoyaltyTransaction),
      pagination: buildMeta(total, pagination, limit),
    });
  } catch (error) {
    logger.error("List loyalty transactions error:", error);
    res.status(500).json({ success: false, message: "Lỗi khi lấy lịch sử điểm thưởng" });
  }
};

// Preview UX o man Checkout (giong validateVoucher) - KHONG lock/KHONG ghi gi,
// chi tra ve xem doi X diem thi giam bao nhieu. Kiem that (atomic, chong doi
// qua so du) nam trong orderController.placeOrder.
export const previewRedeemPoints = async (req, res) => {
  try {
    const orderAmount = Number(req.body?.orderAmount);
    const points = req.body?.points;
    const problem = firstProblem(
      invalidInt(orderAmount, { label: "Tổng tiền", min: 0, max: 100_000_000 }),
      invalidPointsToRedeem(points),
    );
    if (problem) return res.status(400).json({ success: false, message: problem });

    const account = await findLoyaltyAccount(req.userId);
    const balance = account?.points_balance || 0;
    const pointsNum = points ? Number(points) : 0;
    if (pointsNum > balance) {
      return res.status(400).json({ success: false, message: "Bạn không có đủ điểm thưởng để đổi" });
    }

    const pointsToRedeem = capPointsToRedeem(pointsNum, orderAmount);
    const pointsDiscountAmount = calcPointsDiscount(pointsToRedeem, orderAmount);
    res.json({
      success: true,
      pointsToRedeem,
      pointsDiscountAmount,
      finalAmount: orderAmount - pointsDiscountAmount,
      pointsBalance: balance,
    });
  } catch (error) {
    logger.error("Preview redeem points error:", error);
    res.status(500).json({ success: false, message: "Lỗi khi kiểm tra điểm thưởng" });
  }
};
