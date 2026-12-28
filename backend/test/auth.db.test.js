import test, { before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";
import bcrypt from "bcryptjs";
import jwt from "jsonwebtoken";
import {
  hasDb, dbMissingReason, getDb, migrate, resetDb, closeDb, makeResponse,
} from "./helpers/db.mjs";

process.env.JWT_SECRET = process.env.JWT_SECRET || "secret-chi-dung-trong-test-0123456789";

const skip = hasDb ? false : dbMissingReason;
let auth;
let db;

before(async () => {
  if (!hasDb) return;
  db = await getDb();
  await migrate();
  auth = await import("../controllers/authController.js");
});
beforeEach(async () => { if (hasDb) await resetDb(); });
after(async () => { if (hasDb) await closeDb(); });

test("register rejects a bad email and a short password before touching the database", { skip }, async () => {
  const badEmail = makeResponse();
  await auth.registerUser(
    { body: { name: "Man", email: "khong-phai-email", password: "matkhau123" } }, badEmail);
  assert.equal(badEmail.statusCode, 400);

  const shortPassword = makeResponse();
  await auth.registerUser(
    { body: { name: "Man", email: "man@example.com", password: "12345" } }, shortPassword);
  assert.equal(shortPassword.statusCode, 400);

  // Khong co ban ghi nao duoc tao: validate phai chay truoc khi vao DB
  const { rows } = await db.query("SELECT count(*)::int AS n FROM users");
  assert.equal(rows[0].n, 0);
});

test("register stores only a bcrypt hash and returns a token carrying the role", { skip }, async () => {
  const response = makeResponse();
  await auth.registerUser(
    { body: { name: " Man ", email: "Man@Example.COM", password: "matkhau123" } }, response);

  assert.equal(response.statusCode, 201);
  assert.ok(response.body.token);
  assert.equal(response.body.isAdmin, false);

  const { rows } = await db.query("SELECT name, email, password FROM users");
  assert.equal(rows.length, 1);
  assert.equal(rows[0].name, "Man", "ten phai duoc trim");
  assert.equal(rows[0].email, "man@example.com", "email phai ha chu thuong");
  assert.notEqual(rows[0].password, "matkhau123", "khong duoc luu mat khau tho");
  assert.ok(rows[0].password.startsWith("$2"), "phai la bcrypt hash");
  assert.ok(await bcrypt.compare("matkhau123", rows[0].password));

  const decoded = jwt.verify(response.body.token, process.env.JWT_SECRET);
  assert.equal(decoded.isAdmin, false);
  assert.equal(decoded.tokenVersion, 0);
});

test("email trung bi chan boi rang buoc UNIQUE, khong phai boi mot cau SELECT co the bi race", { skip }, async () => {
  const first = makeResponse();
  await auth.registerUser(
    { body: { name: "A", email: "trung@test.local", password: "matkhau123" } }, first);
  assert.equal(first.statusCode, 201);

  // citext nen khac hoa thuong van la trung
  const second = makeResponse();
  await auth.registerUser(
    { body: { name: "B", email: "TRUNG@test.local", password: "matkhau123" } }, second);
  assert.equal(second.statusCode, 400);
  assert.equal(await (async () => (await db.query("SELECT count(*)::int AS n FROM users")).rows[0].n)(), 1);
});

test("login refuses a locked account even when the password is correct", { skip }, async () => {
  const hash = await bcrypt.hash("matkhau123", 10);
  await db.query(
    `INSERT INTO users (name, email, password, is_active)
     VALUES ('Khoa', 'khoa@test.local', $1, false)`, [hash]);

  const response = makeResponse();
  await auth.loginUser({ body: { email: "khoa@test.local", password: "matkhau123" } }, response);
  assert.equal(response.statusCode, 403);
  assert.equal(response.body.token, undefined);
});

test("login khong tiet lo email co ton tai hay khong", { skip }, async () => {
  const hash = await bcrypt.hash("matkhau123", 10);
  await db.query(
    "INSERT INTO users (name, email, password) VALUES ('A', 'co@test.local', $1)", [hash]);

  const wrongPassword = makeResponse();
  await auth.loginUser({ body: { email: "co@test.local", password: "sai-roi" } }, wrongPassword);

  const noSuchEmail = makeResponse();
  await auth.loginUser({ body: { email: "khong-co@test.local", password: "sai-roi" } }, noSuchEmail);

  // Ban Mongo tra "Email khong ton tai" va "Mat khau khong dung" rieng biet,
  // nen liet ke duoc tai khoan nao co that.
  assert.equal(wrongPassword.statusCode, 401);
  assert.equal(noSuchEmail.statusCode, 401);
  assert.equal(wrongPassword.body.message, noSuchEmail.body.message);
  assert.equal(wrongPassword.body.token, undefined);
});

test("changing the password bumps tokenVersion so tokens issued earlier stop working", { skip }, async () => {
  const hash = await bcrypt.hash("matkhaucu", 10);
  const { rows } = await db.query(
    `INSERT INTO users (name, email, password, token_version)
     VALUES ('A', 'doi@test.local', $1, 3) RETURNING id`, [hash]);
  const userId = rows[0].id;

  const response = makeResponse();
  await auth.changePassword(
    { userId, body: { oldPassword: "matkhaucu", newPassword: "matkhaumoi" } }, response);
  assert.equal(response.statusCode, 200);

  const after = await db.query("SELECT password, token_version FROM users WHERE id = $1", [userId]);
  assert.equal(after.rows[0].token_version, 4, "token_version phai tang len 1");
  assert.ok(await bcrypt.compare("matkhaumoi", after.rows[0].password));
});

test("a wrong old password leaves the stored password and tokenVersion untouched", { skip }, async () => {
  const hash = await bcrypt.hash("matkhaucu", 10);
  const { rows } = await db.query(
    `INSERT INTO users (name, email, password, token_version)
     VALUES ('A', 'sai@test.local', $1, 3) RETURNING id`, [hash]);
  const userId = rows[0].id;

  const response = makeResponse();
  await auth.changePassword(
    { userId, body: { oldPassword: "doan-sai", newPassword: "matkhaumoi" } }, response);
  assert.equal(response.statusCode, 400);

  const after = await db.query("SELECT password, token_version FROM users WHERE id = $1", [userId]);
  assert.equal(after.rows[0].password, hash, "mat khau khong duoc doi");
  assert.equal(after.rows[0].token_version, 3, "token_version khong duoc tang");
});

// ---------------------------------------------------------------------------
// Xoa tai khoan (an danh hoa)

const makeAccount = async (email = "xoa@test.local") => {
  const hash = await bcrypt.hash("matkhau123", 10);
  const { rows } = await db.query(
    `INSERT INTO users (name, email, password, phone, address, token_version)
     VALUES ('Nguyen Van A', $1, $2, '0901234567', '1 Le Loi', 0) RETURNING id`, [email, hash]);
  return rows[0].id;
};

const makeOrderFor = async (userId, { status, paymentMethod = "cod", paymentStatus = "unpaid" }) => {
  const { rows } = await db.query(
    `INSERT INTO orders (user_id, amount, ship_full_name, ship_phone, ship_address,
                         payment_method, payment_status, status)
     VALUES ($1, 65000, 'Nguyen Van A', '0901234567', '1 Le Loi', $2, $3, $4) RETURNING id`,
    [userId, paymentMethod, paymentStatus, status]);
  return rows[0].id;
};

test("xoa tai khoan: an danh hoa user + don cu, xoa dia chi/thong bao, email dang ky lai duoc", { skip }, async () => {
  const userId = await makeAccount();
  const orderId = await makeOrderFor(userId, { status: "delivered" });
  await db.query(
    "INSERT INTO addresses (user_id, full_name, phone, address, is_default) VALUES ($1, 'A', '09', 'HN', true)",
    [userId]);
  await db.query("INSERT INTO notifications (user_id, title, message) VALUES ($1, 't', 'm')", [userId]);
  await db.query("UPDATE orders SET ship_lat = 10.8, ship_lng = 106.7 WHERE id = $1", [orderId]);
  await db.query(
    `WITH c AS (INSERT INTO chat_conversations (user_id) VALUES ($1) RETURNING id)
     INSERT INTO chat_messages (conversation_id, role, content) SELECT id, 'user', 'nha toi o Le Loi' FROM c`,
    [userId]);

  const response = makeResponse();
  await auth.deleteAccount({ userId, body: { password: "matkhau123" } }, response);
  assert.equal(response.statusCode, 200, JSON.stringify(response.body));

  const leftover = (await db.query(
    `SELECT (SELECT count(*)::int FROM chat_messages) AS chats,
            (SELECT count(*)::int FROM orders WHERE ship_lat IS NOT NULL OR ship_lng IS NOT NULL) AS coords`)).rows[0];
  assert.deepEqual(leftover, { chats: 0, coords: 0 }, "khong duoc giu lich su chat va toa do giao hang");

  const user = (await db.query("SELECT * FROM users WHERE id = $1", [userId])).rows[0];
  assert.ok(user.deleted_at);
  assert.equal(user.is_active, false);
  assert.equal(user.phone, "");
  assert.equal(user.address, "");
  assert.notEqual(user.email, "xoa@test.local");
  assert.equal(user.token_version, 1, "token cu het hieu luc ngay");
  assert.equal(await bcrypt.compare("matkhau123", user.password), false);

  const order = (await db.query("SELECT * FROM orders WHERE id = $1", [orderId])).rows[0];
  assert.ok(order, "don hang van giu cho ke toan");
  assert.equal(order.ship_phone, "");
  assert.equal(order.ship_address, "");
  assert.equal((await db.query("SELECT count(*)::int AS n FROM addresses WHERE user_id = $1", [userId])).rows[0].n, 0);
  assert.equal((await db.query("SELECT count(*)::int AS n FROM notifications WHERE user_id = $1", [userId])).rows[0].n, 0);

  const login = makeResponse();
  await auth.loginUser({ body: { email: "xoa@test.local", password: "matkhau123" } }, login);
  assert.equal(login.statusCode, 401, "khong dang nhap lai duoc tai khoan da xoa");

  const register = makeResponse();
  await auth.registerUser({ body: { name: "Moi", email: "xoa@test.local", password: "matkhau123" } }, register);
  assert.equal(register.statusCode, 201, "email da duoc giai phong");
});

test("xoa tai khoan: sai mat khau -> 400, khong doi gi", { skip }, async () => {
  const userId = await makeAccount();
  const response = makeResponse();
  await auth.deleteAccount({ userId, body: { password: "doan-sai" } }, response);
  assert.equal(response.statusCode, 400);
  const user = (await db.query("SELECT deleted_at, email FROM users WHERE id = $1", [userId])).rows[0];
  assert.equal(user.deleted_at, null);
  assert.equal(user.email, "xoa@test.local");
});

// ---------------------------------------------------------------------------
// Quen mat khau

test("forgot-password: email khong ton tai van tra 200 voi thong bao giong email co ton tai", { skip }, async () => {
  const hash = await bcrypt.hash("matkhaucu", 10);
  await db.query("INSERT INTO users (name, email, password) VALUES ('A', 'conmail@test.local', $1)", [hash]);

  const exists = makeResponse();
  await auth.requestPasswordReset({ body: { email: "conmail@test.local" } }, exists);

  const notExists = makeResponse();
  await auth.requestPasswordReset({ body: { email: "khong-ton-tai@test.local" } }, notExists);

  assert.equal(exists.statusCode, 200);
  assert.equal(notExists.statusCode, 200);
  assert.equal(exists.body.message, notExists.body.message, "khong duoc tiet lo email nao ton tai");

  // Chi tai khoan ton tai moi co ma duoc tao
  assert.equal(
    (await db.query("SELECT count(*)::int AS n FROM password_reset_codes")).rows[0].n, 1);
});

test("reset-password: dat lai thanh cong voi ma dung, token cu het hieu luc", { skip }, async () => {
  const hash = await bcrypt.hash("matkhaucu", 10);
  const { rows } = await db.query(
    `INSERT INTO users (name, email, password, token_version)
     VALUES ('A', 'quenmk@test.local', $1, 2) RETURNING id`, [hash]);
  const userId = rows[0].id;

  const request = makeResponse();
  await auth.requestPasswordReset({ body: { email: "quenmk@test.local" } }, request);
  assert.equal(request.statusCode, 200);

  // SMTP chua cau hinh trong test nen ma thuc gui chi duoc log, khong doc duoc
  // tu day - tu chen mot ma biet truoc (cung cach hash voi controller) de test
  // duong dan resetPassword, thay vi doan lai ma that da gui o tren.
  const crypto = await import("node:crypto");
  const code = "123456";
  const codeHash = crypto.createHash("sha256").update(code).digest("hex");
  await db.query(
    `INSERT INTO password_reset_codes (user_id, code_hash, expires_at)
     VALUES ($1, $2, now() + interval '15 minutes')`, [userId, codeHash]);

  const response = makeResponse();
  await auth.resetPassword(
    { body: { email: "quenmk@test.local", code, newPassword: "matkhaumoi" } }, response);
  assert.equal(response.statusCode, 200, JSON.stringify(response.body));

  const after = await db.query("SELECT password, token_version FROM users WHERE id = $1", [userId]);
  assert.ok(await bcrypt.compare("matkhaumoi", after.rows[0].password));
  assert.equal(after.rows[0].token_version, 3, "token cu phai het hieu luc");

  // Dung lai ma cu lan nua phai bi tu choi (used_at da duoc danh dau)
  const reuse = makeResponse();
  await auth.resetPassword(
    { body: { email: "quenmk@test.local", code, newPassword: "khac-nua" } }, reuse);
  assert.equal(reuse.statusCode, 400);
});

test("reset-password: ma sai hoac het han bi tu choi, khong doi mat khau", { skip }, async () => {
  const hash = await bcrypt.hash("matkhaucu", 10);
  const { rows } = await db.query(
    `INSERT INTO users (name, email, password, token_version)
     VALUES ('A', 'masai@test.local', $1, 0) RETURNING id`, [hash]);
  const userId = rows[0].id;

  const crypto = await import("node:crypto");
  const codeHash = crypto.createHash("sha256").update("111111").digest("hex");
  await db.query(
    `INSERT INTO password_reset_codes (user_id, code_hash, expires_at)
     VALUES ($1, $2, now() - interval '1 minute')`, [userId, codeHash]); // da het han

  const response = makeResponse();
  await auth.resetPassword(
    { body: { email: "masai@test.local", code: "111111", newPassword: "matkhaumoi" } }, response);
  assert.equal(response.statusCode, 400);

  const after = await db.query("SELECT password, token_version FROM users WHERE id = $1", [userId]);
  assert.equal(after.rows[0].password, hash, "mat khau khong duoc doi khi ma het han");
  assert.equal(after.rows[0].token_version, 0);
});

const insertResetCode = (userId, code) => db.query(
  `INSERT INTO password_reset_codes (user_id, code_hash, expires_at)
   VALUES ($1, encode(sha256($2::bytea), 'hex'), now() + interval '15 minutes')`, [userId, code]);
const tryReset = async (email, code) => {
  const response = makeResponse();
  await auth.resetPassword({ body: { email, code, newPassword: "matkhaumoi" } }, response);
  return response.statusCode;
};

test("reset-password: xin ma moi thi ma cu het hieu luc, ke ca sau khi ma moi da dung", { skip }, async () => {
  const email = "macu@test.local";
  const userId = await makeAccount(email);
  await insertResetCode(userId, "111111");
  await auth.requestPasswordReset({ body: { email } }, makeResponse());
  assert.equal(await tryReset(email, "111111"), 400, "ma cu phai bi tu choi");

  await insertResetCode(userId, "222222");
  assert.equal(await tryReset(email, "222222"), 200);
  assert.equal(await tryReset(email, "111111"), 400);
});

test("reset-password: sai 5 lan thi khoa ma (ke ca gui song song), xin ma moi thi dung lai duoc", { skip }, async () => {
  const email = "khoama@test.local";
  const userId = await makeAccount(email);
  await insertResetCode(userId, "111111");
  await Promise.all(["000001", "000002", "000003", "000004", "000005"].map((code) => tryReset(email, code)));
  assert.equal(await tryReset(email, "111111"), 400, "ma dung cung phai bi khoa sau 5 lan sai");

  await insertResetCode(userId, "222222");
  for (const code of ["000001", "000002", "000003", "000004"]) assert.equal(await tryReset(email, code), 400);
  assert.equal(await tryReset(email, "222222"), 200, "sai 4 lan van con dung duoc");
});

test("xoa tai khoan: con don dang giao -> 409; don VNPay chua tra tien thi duoc huy", { skip }, async () => {
  const blocked = await makeAccount("dangiao@test.local");
  await makeOrderFor(blocked, { status: "shipped" });
  const refused = makeResponse();
  await auth.deleteAccount({ userId: blocked, body: { password: "matkhau123" } }, refused);
  assert.equal(refused.statusCode, 409);
  assert.equal((await db.query("SELECT deleted_at FROM users WHERE id = $1", [blocked])).rows[0].deleted_at, null);

  const userId = await makeAccount("vnpay@test.local");
  const pendingVnpay = await makeOrderFor(userId, { status: "pending", paymentMethod: "vnpay" });
  const response = makeResponse();
  await auth.deleteAccount({ userId, body: { password: "matkhau123" } }, response);
  assert.equal(response.statusCode, 200, JSON.stringify(response.body));
  assert.equal((await db.query("SELECT status FROM orders WHERE id = $1", [pendingVnpay])).rows[0].status, "cancelled");
});
