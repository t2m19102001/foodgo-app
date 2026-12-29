import { listCategoryNames } from "../db/foodSearch.js";
import { getOrCreateConversation, insertMessage, listMessages } from "../db/chat.js";
import { callOpenAi, extractToolCalls, extractText, OpenAiError } from "../util/openai.js";
import { addToCartDeclaration, chatToolDeclarations, executeChatTool } from "../util/chatTools.js";
import { badRequest } from "../util/httpError.js";
import { availablePaymentMethods } from "../util/paymentMethods.js";
import logger from "../util/logger.js";

const MAX_MESSAGE_LENGTH = 1000;
const HISTORY_LIMIT = 10;
// Chan vong lap vo han neu model cu goi tool lien tuc khong tra text
const MAX_TOOL_ROUNDS = 3;

const PAYMENT_LABELS = {
  cod: "tiền mặt khi nhận hàng (COD)", vnpay: "VNPay", zalopay: "ZaloPay",
};

const CART_INSTRUCTION = `Sau khi giới thiệu món khách hỏi, LUÔN hỏi khách có muốn thêm món đó vào giỏ hàng không.
Khi khách đồng ý (có, ok, thêm đi...) hoặc yêu cầu thêm món, gọi NGAY tool add_to_cart với đúng tên món, KHÔNG bảo
khách tự đi tìm món. Nếu vừa giới thiệu nhiều món mà chưa rõ khách chọn món nào thì hỏi lại. KHÔNG nói đã thêm
món khi chưa gọi tool, và không thêm lại món đã thêm trừ khi khách yêu cầu.`;

// Ham chu khong phai hang so: phuong thuc thanh toan doi theo cau hinh .env
const systemInstruction = (categoryNames, canAddToCart) => `Bạn là trợ lý ảo của FoodGo, một ứng dụng đặt đồ ăn trực tuyến.
FoodGo hiện CHỈ có MỘT cửa hàng duy nhất - không có nhiều nhà hàng hay chi nhánh để so sánh,
và KHÔNG được nhắc tới chi nhánh khác.
FoodGo có mã giảm giá và điểm thưởng, nhưng bạn KHÔNG tra cứu được chúng: hãy hướng dẫn khách nhập mã
hoặc đổi điểm ở màn hình Thanh toán, KHÔNG tự nghĩ ra mã, mức giảm hay số điểm của khách.
Phương thức thanh toán đang dùng được: ${availablePaymentMethods().map((m) => PAYMENT_LABELS[m.id]).join(", ")}.
Bạn không đặt, sửa hay hủy đơn thay khách được, và không được hứa hoàn tiền. Khách tự hủy đơn bằng nút
Hủy ở màn hình Chi tiết đơn hàng khi đơn đang chờ hoặc vừa được xác nhận.
Chỉ nhắc tới các màn hình: Trang chủ, Giỏ hàng, Thanh toán, Đơn hàng, Thông báo, Hồ sơ. KHÔNG tự nghĩ ra
mục, trang, số điện thoại, giờ mở cửa hay bộ phận hỗ trợ nào khác.
${canAddToCart ? CART_INSTRUCTION : "Bạn KHÔNG thêm món vào giỏ hàng được, đừng đề nghị làm việc đó."}
Danh mục món đang có: ${categoryNames.join(", ")}.
Khi khách hỏi một món cụ thể, dùng tool với tên món làm keyword và để trống categoryName.
Khi khách hỏi về món ăn, giá, danh mục, hoặc đơn hàng của họ, BẮT BUỘC dùng tool được cung cấp để lấy
dữ liệu thật rồi mới trả lời - KHÔNG được tự bịa ra tên món, giá, khuyến mãi, hoặc trạng thái đơn hàng.
Nếu tool không trả về kết quả phù hợp, hãy nói rõ là không tìm thấy, đừng đoán bừa.
Trả lời ngắn gọn, thân thiện, bằng tiếng Việt. Khung chat chỉ hiện được **chữ đậm** và gạch đầu dòng:
KHÔNG dùng bảng, tiêu đề, link hay định dạng markdown khác.`;

// Tool declaration dung chung (util/chatTools.js) duoc boc theo dung khung
// OpenAI {type:"function", function:{...}} - Gemini dung khung khac nen
// cho boc o day, khong boc san trong chatTools.js, de file do khong gan voi
// 1 provider cu the.
const toTool = (decl) => ({ type: "function", function: decl });
const TOOLS = chatToolDeclarations.map(toTool);
const TOOLS_WITH_CART = [...TOOLS, toTool(addToCartDeclaration)];

const mapChatMessage = (row) => ({
  role: row.role,
  content: row.content,
  createdAt: row.created_at,
});

const historyToMessages = (messages) => messages.map((m) => ({ role: m.role, content: m.content }));

export const sendMessage = async (req, res) => {
  try {
    const { message } = req.body || {};
    if (typeof message !== "string" || !message.trim()) {
      return badRequest(res, "Nội dung tin nhắn không được để trống");
    }
    if (message.length > MAX_MESSAGE_LENGTH) {
      return badRequest(res, `Tin nhắn quá dài, tối đa ${MAX_MESSAGE_LENGTH} ký tự`);
    }
    const text = message.trim();
    // APK cu khong biet doc cartItems: khong dua tool, tranh bao "da them" ma gio van trong
    const canAddToCart = req.body.canAddToCart === true;

    const conversationId = await getOrCreateConversation(req.userId);
    const history = await listMessages(conversationId, HISTORY_LIMIT);
    await insertMessage(conversationId, "user", text);

    let messages = [
      { role: "system", content: systemInstruction(await listCategoryNames(), canAddToCart) },
      ...historyToMessages(history),
      { role: "user", content: text },
    ];

    let reply;
    const cartItems = [];
    try {
      for (let round = 0; round < MAX_TOOL_ROUNDS; round += 1) {
        const response = await callOpenAi({ messages, tools: canAddToCart ? TOOLS_WITH_CART : TOOLS, feature: "chat" });
        const toolCalls = extractToolCalls(response);
        if (toolCalls.length === 0) {
          reply = extractText(response) || "Xin lỗi, mình chưa có câu trả lời phù hợp.";
          break;
        }

        // OpenAI co the goi NHIEU tool cung luc - phai tra loi DU het truoc
        // khi goi luot tiep theo, moi tool_call_id ung voi 1 message rieng.
        messages = [...messages, { role: "assistant", tool_calls: toolCalls, content: null }];
        const cartProblems = [];
        for (const toolCall of toolCalls) {
          let args = {};
          try {
            args = JSON.parse(toolCall.function.arguments || "{}");
          } catch (error) {
            logger.error("Khong doc duoc arguments cua tool call:", error.message);
          }
          const toolResult = await executeChatTool(toolCall.function.name, args, { userId: req.userId });
          messages.push({ role: "tool", tool_call_id: toolCall.id, content: JSON.stringify(toolResult) });
          if (canAddToCart && toolCall.function.name === "add_to_cart") {
            if (toolResult.cartItem) cartItems.push(toolResult.cartItem);
            else cartProblems.push(toolResult.message);
          }
        }
        // Tu viet cau xac nhan, khong hoi lai model: loi luot sau se lam gio hang va
        // cau tra loi lech nhau
        if (cartItems.length > 0) {
          reply = [
            `Mình đã thêm ${cartItems.map((item) => `${item.quantity} x **${item.food.name}**`).join(", ")} vào giỏ hàng.`,
            ...cartProblems.map((problem) => `${problem}.`),
            "Bạn muốn gọi thêm món nào nữa không?",
          ].join(" ");
          break;
        }
      }
    } catch (error) {
      if (error instanceof OpenAiError) {
        logger.error("OpenAI chat error:", error.message);
        return res.json({
          success: true,
          reply: "Trợ lý AI hiện đang bận hoặc gặp sự cố, vui lòng thử lại sau ít phút.",
          degraded: true,
        });
      }
      throw error;
    }

    if (!reply) {
      reply = "Mình cần hỏi quá nhiều bước cho câu này, bạn thử hỏi cụ thể hơn giúp mình nhé.";
    }

    await insertMessage(conversationId, "assistant", reply);
    res.json({ success: true, reply, cartItems });
  } catch (error) {
    logger.error("Send chat message error:", error);
    res.status(500).json({ success: false, message: "Lỗi khi gửi tin nhắn" });
  }
};

export const getHistory = async (req, res) => {
  try {
    const conversationId = await getOrCreateConversation(req.userId);
    const messages = await listMessages(conversationId, 50);
    res.json({ success: true, messages: messages.map(mapChatMessage) });
  } catch (error) {
    logger.error("Get chat history error:", error);
    res.status(500).json({ success: false, message: "Lỗi khi lấy lịch sử hội thoại" });
  }
};
