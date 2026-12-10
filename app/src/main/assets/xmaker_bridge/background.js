let batteryLiteMode = true;
let runtimePort = null;
const storeToSlot = {};
const storeToHandle = {};
const storeToProfile = {};

function connectRuntimeBridge() {
  try {
    runtimePort = browser.runtime.connectNative("browser");
    runtimePort.onMessage.addListener((msg) => {
      if (!msg || !msg.cmd) return;
      if (msg.cmd === "SET_BATTERY_LITE") {
        batteryLiteMode = !!msg.enabled;
      } else if (msg.cmd === "HARVEST_NOW") {
        // Explicit manual copy request from user button tap ONLY
        harvestAllStores(true, msg.targetSlot);
      } else if (msg.cmd === "CLEAR_STORE_MAP") {
        const target = msg.targetSlot;
        for (const k of Object.keys(storeToSlot)) {
          if (storeToSlot[k] === target) {
            delete storeToSlot[k];
            delete storeToHandle[k];
            delete storeToProfile[k];
          }
        }
      }
    });
    runtimePort.onDisconnect.addListener(() => {
      runtimePort = null;
      setTimeout(connectRuntimeBridge, 1200);
    });
  } catch (e) {
    setTimeout(connectRuntimeBridge, 1800);
  }
}
connectRuntimeBridge();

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
  const storeId = sender && sender.tab && sender.tab.cookieStoreId ? sender.tab.cookieStoreId : "";
  if (!storeId) return;

  if (msg.action === "REGISTER_SLOT") {
    if (typeof msg.slotIdx === "number" && msg.slotIdx >= 0) {
      storeToSlot[storeId] = msg.slotIdx;
    }
    if (msg.handle && msg.handle.length >= 3 && !msg.handle.includes("@")) {
      storeToHandle[storeId] = msg.handle;
    }
    if (msg.profile) {
      storeToProfile[storeId] = msg.profile;
    }
  } else if (msg.action === "HARVEST_STORE") {
    if (typeof msg.slotIdx === "number" && msg.slotIdx >= 0) {
      storeToSlot[storeId] = msg.slotIdx;
    }
    if (msg.handle && msg.handle.length >= 3 && !msg.handle.includes("@")) {
      storeToHandle[storeId] = msg.handle;
    }
    if (msg.profile) {
      storeToProfile[storeId] = msg.profile;
    }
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
      const sid = c.storeId || "";
      if (!sid) continue;
      if (!byStore[sid]) byStore[sid] = {};
      byStore[sid][c.name] = c.value;
    }

    let foundForRequested = false;
    for (const sid of Object.keys(byStore)) {
      let slotIdx = (typeof storeToSlot[sid] === "number" && storeToSlot[sid] >= 0) ? storeToSlot[sid] : -1;
      if (slotIdx === -1) {
        const cm = sid.match(/(\d+)$/);
        if (cm) slotIdx = Math.max(0, (parseInt(cm[1], 10) - 1) % 8);
        else if (typeof requestedSlot === "number" && requestedSlot >= 0) slotIdx = requestedSlot;
        else continue;
      }

      const jar = byStore[sid];
      if (jar.auth_token && jar.auth_token.length >= 20) {
        if (slotIdx === requestedSlot) foundForRequested = true;
        const prof = storeToProfile[sid] || {};
        const exactUser = (storeToHandle[sid] && !storeToHandle[sid].includes("@"))
          ? storeToHandle[sid]
          : (prof.username || "");
        const payload = {
          type: "COOKIES_CAPTURED",
          slotIdx: slotIdx,
          auth_token: jar.auth_token,
          ct0: jar.ct0 || "",
          twid: jar.twid || "",
          username: exactUser,
          password: prof.password || "",
          email: prof.email || "",
          manual: !!manual && (slotIdx === requestedSlot)
        };
        if (runtimePort) runtimePort.postMessage(payload);
        else browser.runtime.sendNativeMessage("browser", payload);
      }
    }

    if (manual && typeof requestedSlot === "number" && requestedSlot >= 0 && !foundForRequested) {
      const emptyMsg = { type: "NO_TOKEN_YET", slotIdx: requestedSlot };
      if (runtimePort) runtimePort.postMessage(emptyMsg);
    }
  } catch (e) {}
}

// Silent background harvest only (manual = false -> NEVER overwrites clipboard!)
setInterval(() => harvestAllStores(false, -1), 1800);
