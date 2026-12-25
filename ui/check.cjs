const { chromium } = require("playwright");
(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  const p = await browser.newPage({ viewport: { width: 1320, height: 940 } });
  p.setDefaultTimeout(4000);
  p.on("pageerror", console.log);
  p.on("dialog", async (d) => {
    console.log(d.message());
    await d.accept();
  });
  const shot = (name) =>
    p.screenshot({ path: "docs/" + name + ".png", fullPage: true });
  const fill = (key, val) => p.fill("[name=" + key + "]", val);
  await p.goto("http://127.0.0.1:18475");
  await p.waitForSelector("#welcome");
  await shot("login");
  const name = "demo" + Date.now().toString().slice(-5);
  await p.click("#switch");
  async function auth() {
    await fill("username", name);
    await fill("password", "DemoPass123");
    await p.click("#submitAuth");
    await p.waitForSelector("#total:not(:empty)");
  }
  await auth();
  await p.fill("#month", "2026-12");
  await p.dispatchEvent("#month", "change");
  await p.click("#limit");
  await fill("amount", "3500");
  await p.click("#editor .primary");
  await p.waitForSelector("#modal", { state: "hidden" });
  for (const [title, category, amount, day] of [
    ["Salary", "Salary", "6200", "02"],
    ["Studio rent", "Home", "1750", "04"],
    ["Train pass", "Transport", "110", "07"],
    ["Market groceries", "Food", "265.75", "12"],
    ["Concert tickets", "Leisure", "180", "15"],
  ]) {
    await p.click("#add");
    await fill("title", title);
    await fill("amount", amount);
    await fill("booked", "2026-12-" + day);
    await p.selectOption("[name=category]", category);
    if (category === "Salary") await p.selectOption("[name=type]", "Income");
    await p.click("#editor .primary");
    await p.waitForSelector("#rows >> text=" + title);
  }
  await shot("dashboard");
  await p.setViewportSize({ width: 390, height: 844 });
  await shot("mobile");
  console.log(
    await p.locator("#total").innerText(),
    await p.evaluate(() => document.body.scrollWidth),
  );
  await p.locator(".item").first().click();
  await fill("title", "Tickets edited");
  await p.click("#editor .primary");
  await p.click("text=Tickets edited");
  await p.click("#remove");
  await p.waitForSelector("text=Tickets edited", { state: "detached" });
  await p.click("#logout");
  await p.waitForSelector("#welcome");
  await auth();
  await p.fill("#month", "2026-12");
  await p.dispatchEvent("#month", "change");
  await p.waitForSelector(".item");
  require("node:assert").equal(await p.locator(".item").count(), 4);
  await browser.close();
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
