import test from "node:test";
import assert from "node:assert/strict";

const base = process.env.API_BASE_URL ?? "http://127.0.0.1:4000";
const origin = process.env.WEB_ORIGIN ?? "http://localhost:3000";
const suffix = `${Date.now()}-${Math.floor(Math.random() * 1_000_000)}`;
const password = "CorrectHorseBattery42!";

async function call(path, { method = "GET", body, cookie } = {}) {
  const headers = { Origin: origin };
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (cookie) headers.Cookie = cookie;
  const response = await fetch(base + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const data = await response.json().catch(() => ({}));
  return { response, data, setCookie: response.headers.get("set-cookie") };
}

function cookiePair(setCookie) {
  assert.ok(setCookie, "server must issue a session cookie");
  return setCookie.split(";")[0];
}

test("authentication and tenant isolation", async () => {
  const googleNotConfigured = await call("/v1/auth/google", {
    method: "POST", body: { idToken: "x".repeat(120) },
  });
  assert.equal(googleNotConfigured.response.status, 503);

  const first = await call("/v1/auth/register", {
    method: "POST",
    body: { displayName: "AMAL Test Owner A", email: `owner-a-${suffix}@example.test`, password },
  });
  assert.equal(first.response.status, 201, JSON.stringify(first.data));
  assert.ok(first.data.user.id);
  assert.equal("password" in first.data.user, false);
  const firstCookie = cookiePair(first.setCookie);

  const unverifiedAccess = await call("/v1/owner/businesses", { cookie: firstCookie });
  assert.equal(unverifiedAccess.response.status, 403);
  const verifyFirst = await call("/v1/auth/verify-email", {
    method: "POST", body: { token: first.data.verificationToken },
  });
  assert.equal(verifyFirst.response.status, 200, JSON.stringify(verifyFirst.data));
  const reusedVerification = await call("/v1/auth/verify-email", {
    method: "POST", body: { token: first.data.verificationToken },
  });
  assert.equal(reusedVerification.response.status, 400);

  const businessA = await call("/v1/owner/businesses", {
    method: "POST", cookie: firstCookie,
    body: { name: "Test Cafe A", slug: `test-cafe-a-${suffix}` },
  });
  assert.equal(businessA.response.status, 201, JSON.stringify(businessA.data));
  const businessAId = businessA.data.business.id;


  const profileUpdate = await call(`/v1/owner/businesses/${businessAId}`, {
    method: "PATCH", cookie: firstCookie,
    body: { name: "Test Cafe A Updated", description: "Independent test cafe", phone: "+251911000000", address: "Jimma", logoUrl: "https://cdn.example.test/logo.png", coverUrl: "https://cdn.example.test/cover.jpg" },
  });
  assert.equal(profileUpdate.response.status, 200, JSON.stringify(profileUpdate.data));
  assert.equal(profileUpdate.data.business.name, "Test Cafe A Updated");
  assert.equal(profileUpdate.data.business.logo_url, "https://cdn.example.test/logo.png");


  const invalidBranding = await call(`/v1/owner/businesses/${businessAId}`, {
    method: "PATCH", cookie: firstCookie, body: { logoUrl: "javascript:alert(1)" },
  });
  assert.equal(invalidBranding.response.status, 400);

  const categoryA = await call(`/v1/owner/businesses/${businessAId}/categories`, {
    method: "POST", cookie: firstCookie, body: { name: "Coffee" },
  });
  assert.equal(categoryA.response.status, 201, JSON.stringify(categoryA.data));


  const renamedCategory = await call(`/v1/owner/businesses/${businessAId}/categories/${categoryA.data.category.id}`, {
    method: "PATCH", cookie: firstCookie, body: { name: "Hot Drinks" },
  });
  assert.equal(renamedCategory.response.status, 200);
  assert.equal(renamedCategory.data.category.name, "Hot Drinks");


  const hideCategory = await call(`/v1/owner/businesses/${businessAId}/categories/${categoryA.data.category.id}`, {
    method: "PATCH", cookie: firstCookie, body: { isVisible: false },
  });
  assert.equal(hideCategory.response.status, 200);
  assert.equal(hideCategory.data.category.is_visible, false);
  const showCategory = await call(`/v1/owner/businesses/${businessAId}/categories/${categoryA.data.category.id}`, {
    method: "PATCH", cookie: firstCookie, body: { isVisible: true },
  });
  assert.equal(showCategory.response.status, 200);
  assert.equal(showCategory.data.category.is_visible, true);

  const productA = await call(`/v1/owner/businesses/${businessAId}/products`, {
    method: "POST", cookie: firstCookie,
    body: { categoryId: categoryA.data.category.id, name: "Macchiato", priceMinor: 6500, imageUrl: "https://cdn.example.test/macchiato.jpg" },
  });
  assert.equal(productA.response.status, 201, JSON.stringify(productA.data));

  const menuA = await call(`/v1/owner/businesses/${businessAId}/menu`, { cookie: firstCookie });
  assert.equal(menuA.response.status, 200, JSON.stringify(menuA.data));
  assert.equal(menuA.data.products.length, 1);
  assert.equal(menuA.data.products[0].name, "Macchiato");


  const productPatch = await call(`/v1/owner/businesses/${businessAId}/products/${productA.data.product.id}`, {
    method: "PATCH", cookie: firstCookie, body: { name: "Large Macchiato", priceMinor: 8500, imageUrl: "https://cdn.example.test/macchiato-large.jpg" },
  });
  assert.equal(productPatch.response.status, 200);
  assert.equal(productPatch.data.product.name, "Large Macchiato");
  assert.equal(productPatch.data.product.price_minor, 8500);

  const second = await call("/v1/auth/register", {
    method: "POST",
    body: { displayName: "AMAL Test Owner B", email: `owner-b-${suffix}@example.test`, password },
  });
  assert.equal(second.response.status, 201, JSON.stringify(second.data));
  const secondCookie = cookiePair(second.setCookie);
  const resend = await call("/v1/auth/resend-verification", { method: "POST", cookie: secondCookie, body: {} });
  assert.equal(resend.response.status, 200, JSON.stringify(resend.data));
  const verifySecond = await call("/v1/auth/verify-email", {
    method: "POST", body: { token: resend.data.verificationToken },
  });
  assert.equal(verifySecond.response.status, 200);


  const secondMe = await call("/v1/auth/me", { cookie: secondCookie });
  assert.equal(secondMe.response.status, 200);
  assert.equal(secondMe.data.user.isPlatformAdmin, false);
  const adminRouteDenied = await call("/v1/platform/businesses?status=pending", { cookie: secondCookie });
  assert.equal(adminRouteDenied.response.status, 403);

  const businessesB = await call("/v1/owner/businesses", { cookie: secondCookie });
  assert.equal(businessesB.response.status, 200);
  assert.equal(businessesB.data.businesses.length, 0);


  const crossTenantProfile = await call(`/v1/owner/businesses/${businessAId}`, {
    method: "PATCH", cookie: secondCookie, body: { name: "Hijacked business" },
  });
  assert.equal(crossTenantProfile.response.status, 403);

  const crossTenantRead = await call(`/v1/owner/businesses/${businessAId}/menu`, { cookie: secondCookie });
  assert.equal(crossTenantRead.response.status, 403);

  const crossTenantWrite = await call(`/v1/owner/businesses/${businessAId}/categories`, {
    method: "POST", cookie: secondCookie, body: { name: "Unauthorized category" },
  });
  assert.equal(crossTenantWrite.response.status, 403);

  const login = await call("/v1/auth/login", {
    method: "POST",
    body: { email: `owner-a-${suffix}@example.test`, password },
  });
  assert.equal(login.response.status, 200, JSON.stringify(login.data));
  assert.ok(login.setCookie?.includes("HttpOnly"));


  const adminCookie = process.env.TEST_ADMIN_COOKIE;
  assert.ok(adminCookie, "CI must provide a seeded platform-admin session");
  const pendingQueue = await call("/v1/platform/businesses?status=pending", { cookie: adminCookie });
  assert.equal(pendingQueue.response.status, 200, JSON.stringify(pendingQueue.data));
  assert.ok(pendingQueue.data.businesses.some(b => b.id === businessAId));
  const approval = await call(`/v1/platform/businesses/${businessAId}/status`, {
    method: "PATCH", cookie: adminCookie, body: { status: "active" },
  });
  assert.equal(approval.response.status, 200, JSON.stringify(approval.data));
  assert.equal(approval.data.business.status, "active");
  const publishedMenu = await call(`/v1/public/menus/test-cafe-a-${suffix}`);
  assert.equal(publishedMenu.response.status, 200, JSON.stringify(publishedMenu.data));
  assert.equal(publishedMenu.data.business.logoUrl, "https://cdn.example.test/logo.png");
  assert.equal(publishedMenu.data.categories[0].products[0].imageUrl, "https://cdn.example.test/macchiato-large.jpg");

  const productDelete = await call(`/v1/owner/businesses/${businessAId}/products/${productA.data.product.id}`, {
    method: "DELETE", cookie: firstCookie,
  });
  assert.equal(productDelete.response.status, 200);

  const categoryDelete = await call(`/v1/owner/businesses/${businessAId}/categories/${categoryA.data.category.id}`, {
    method: "DELETE", cookie: firstCookie,
  });
  assert.equal(categoryDelete.response.status, 200);

  const unauthenticated = await call(`/v1/owner/businesses/${businessAId}/menu`);
  assert.equal(unauthenticated.response.status, 401);



  const logout = await call("/v1/auth/logout", { method: "POST", cookie: firstCookie, body: {} });
  assert.equal(logout.response.status, 200);

  const forgot = await call("/v1/auth/forgot-password", {
    method: "POST", body: { email: `owner-a-${suffix}@example.test` },
  });
  assert.equal(forgot.response.status, 200);
  assert.ok(forgot.data.resetToken);
  const resetPassword = await call("/v1/auth/reset-password", {
    method: "POST", body: { token: forgot.data.resetToken, password: "NewCorrectHorseBattery57!" },
  });
  assert.equal(resetPassword.response.status, 200, JSON.stringify(resetPassword.data));
  const reusedReset = await call("/v1/auth/reset-password", {
    method: "POST", body: { token: forgot.data.resetToken, password: "AnotherCorrectHorseBattery58!" },
  });
  assert.equal(reusedReset.response.status, 400);
  const oldLoginSession = await call("/v1/auth/me", { cookie: cookiePair(login.setCookie) });
  assert.equal(oldLoginSession.response.status, 401);
  const oldPasswordLogin = await call("/v1/auth/login", {
    method: "POST", body: { email: `owner-a-${suffix}@example.test`, password },
  });
  assert.equal(oldPasswordLogin.response.status, 401);
  const newPasswordLogin = await call("/v1/auth/login", {
    method: "POST", body: { email: `owner-a-${suffix}@example.test`, password: "NewCorrectHorseBattery57!" },
  });
  assert.equal(newPasswordLogin.response.status, 200);
});
