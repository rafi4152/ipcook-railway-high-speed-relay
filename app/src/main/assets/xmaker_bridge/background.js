let batteryLiteMode = true;
let runtimePort = null;
const storeToSlot = {};
const storeToHandle = {};

function connectRuntimeBridge() {
  try {
    runtimePort = browser.runtime.connectNative("browser");
    runtimePort.onMessage.addListener((msg) => {
      if (!msg || !msg.cmd) return;
      if (msg.cmd === "SET_BATTERY_LITE") {
        batteryLiteMode = !!msg.enabled;
      } else if (msg.cmd === "HARVEST_NOW") {
        harvestAllStores(true, msg.targetSlot);
      }
    });
    runtimePort.onDisconnect.addListener(() => {
      runtimePort = null;
      setTimeout(connectRuntimeBridge, 1500);
    });
  } catch (e) {
    setTimeout(connectRuntimeBridge, 2000);
  }
}
connectRuntimeBridge();

// Battery & RAM Saver Filter: Blocks heavy video & analytics, NEVER blocks Cloudflare/Turnstile/Arkose!
browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    if (!batteryLiteMode) return { cancel: false };
    const u = (details.url || "").toLowerCase();
    const doc = (details.documentUrl || details.originUrl || "").toLowerCase();

    if (
      u.includes("cloudflare") || doc.includes("cloudflare") ||
      u.includes("turnstile") || doc.includes("turnstile") ||
      u.includes("arkoselabs") || doc.includes("arkoselabs") ||
      u.includes("funcaptcha") || doc.includes("funcaptcha") ||
      u.includes("hcaptcha") || u.includes("recaptcha") ||
      u.includes("captcha") || u.includes("challenge")
    ) {
      return { cancel: false };
    }

    if (["media", "beacon", "csp_report"].includes(details.type)) {
      return { cancel: true };
    }
    if (u.includes("video.twimg.com") || u.includes("google-analytics.com") || u.includes("doubleclick.net") || u.includes("sentry.io")) {
      return { cancel: true };
    }
    return { cancel: false };
  },
  { urls: ["<all_urls>"] },
  ["blocking"]
);

browser.runtime.onMessage.addListener((msg, sender) => {
  if (!msg) return;
  const storeId = sender && sender.tab && sender.tab.cookieStoreId ? sender.tab.cookieStoreId : "firefox-default";
  if (msg.action === "REGISTER_SLOT") {
    if (typeof msg.slotIdx === "number" && msg.slotIdx >= 0) storeToSlot[storeId] = msg.slotIdx;
    if (msg.handle) storeToHandle[storeId] = msg.handle;
  } else if (msg.action === "HARVEST_STORE") {
    if (msg.handle) storeToHandle[storeId] = msg.handle;
    harvestAllStores(!!msg.manual, msg.slotIdx);
  }
});

async function harvestAllStores(manual, requestedSlot) {
  try {
    const allCookies = await browser.cookies.getAll({});
    const byStore = {};
    for (const c of allCookies) {
      const dom = (c.domain || "").toLowerCase();
      if (!dom.includes("x.com") && !dom.includes("twitter.com")) continue;
      const sid = c.storeId || "firefox-default";
      if (!byStore[sid]) byStore[sid] = {};
      byStore[sid][c.name] = c.value;
    }

    let foundAny = false;
    const storeKeys = Object.keys(byStore);
    for (let idx = 0; idx < storeKeys.length; idx++) {
      const sid = storeKeys[idx];
      const jar = byStore[sid];
      if (jar.auth_token && jar.auth_token.length >= 20) {
        foundAny = true;
        let slotIdx = typeof storeToSlot[sid] === "number" ? storeToSlot[sid] : -1;
        if (slotIdx === -1) {
          const m = sid.match(/(\d+)$/);
          slotIdx = m ? Math.max(0, (parseInt(m[1], 10) - 1) % 8) : (typeof requestedSlot === "number" ? requestedSlot : 0);
        }
        const payload = {
          type: "COOKIES_CAPTURED",
          slotIdx: slotIdx,
          auth_token: jar.auth_token,
          ct0: jar.ct0 || "",
          twid: jar.twid || "",
          username: storeToHandle[sid] || "",
          manual: !!manual
        };
        if (runtimePort) runtimePort.postMessage(payload);
        else browser.runtime.sendNativeMessage("browser", payload);
      }
    }

    if (manual && !foundAny) {
      const emptyMsg = { type: "NO_TOKEN_YET", slotIdx: typeof requestedSlot === "number" ? requestedSlot : 0 };
      if (runtimePort) runtimePort.postMessage(emptyMsg);
    }
  } catch (e) {}
}

setInterval(() => harvestAllStores(false, -1), 2000);
