(function() {
  if (window.__XBULK_BRIDGE_BOUND) return;
  window.__XBULK_BRIDGE_BOUND = true;

  let port = null;
  function connectPort() {
    try {
      port = browser.runtime.connectNative("browser");
      port.onMessage.addListener((msg) => {
        if (!msg || !msg.cmd) return;
        if (msg.cmd === "START_SIGNUP") {
          window.__XGRID_FP = msg.fp;
          window.__XGRID_PROFILE = msg.profile;
          if (window.__XGRID_START_SIGNUP) window.__XGRID_START_SIGNUP(msg.profile);
        } else if (msg.cmd === "RUN_WARMUP") {
          if (window.__XGRID_RUN_WARMUP) window.__XGRID_RUN_WARMUP(msg.cfg);
        } else if (msg.cmd === "SET_ZOOM") {
          if (window.__XGRID_SET_ZOOM) window.__XGRID_SET_ZOOM(msg.zoom);
        } else if (msg.cmd === "STOP_ALL") {
          if (window.__XGRID_STOP_ALL) window.__XGRID_STOP_ALL();
        } else if (msg.cmd === "REQUEST_HARVEST") {
          pollCookiesAndSend(true);
        } else if (msg.cmd === "REQUEST_DIAG") {
          const diag = window.__XGRID_GET_DIAG ? window.__XGRID_GET_DIAG() : "No diag";
          sendNative({ type: "DIAG_REPORT", diag });
        }
      });
      port.onDisconnect.addListener(() => {
        setTimeout(connectPort, 1500);
      });
    } catch (e) {}
  }

  function sendNative(obj) {
    try {
      if (port) port.postMessage(obj);
      else browser.runtime.sendNativeMessage("browser", obj);
    } catch (e) {}
  }

  async function pollCookiesAndSend(manual) {
    try {
      const ck = await browser.runtime.sendMessage({ action: "GET_ISOLATED_COOKIES" });
      if (ck && ck.auth_token && ck.auth_token.length > 20) {
        const handle = window.__XGRID_SCRAPE_HANDLE ? window.__XGRID_SCRAPE_HANDLE() : "";
        sendNative({
          type: "COOKIES_CAPTURED",
          auth_token: ck.auth_token,
          ct0: ck.ct0 || "",
          twid: ck.twid || "",
          username: handle,
          manual: !!manual
        });
      } else if (manual) {
        sendNative({ type: "NO_TOKEN_YET" });
      }
    } catch (e) {}
  }

  connectPort();
  setInterval(() => pollCookiesAndSend(false), 3000);
})();
