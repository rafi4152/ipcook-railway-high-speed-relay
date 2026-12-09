(function() {
  if (window.__XMAKER_V1_CORE) return;
  window.__XMAKER_V1_CORE = true;
  window.__XM_LOGS = ["[BOOT] X Maker 1.0 Core Ready"];
  window.__XM_SLOT = -1;
  window.__XM_ACTIVE = false;
  window.__XM_STOP = false;
  window.__XM_RECORDING = false;
  window.__XM_REC_STEPS = [];
  window.__XM_LAST_REC_TS = 0;
  window.__XM_PROFILE = null;
  window.__XM_RULES = {
    otpErrorKeywords: ["incorrect", "wrong code", "invalid code", "code is invalid", "please try again", "didn't match", "expired"],
    minTopics: 3,
    followTarget: 25,
    autoClearWrongOtp: true
  };
  window.__XM_BAD_OTP = "";

  let port = null;
  let userTouched = false;

  function logStep(m) {
    const t = new Date().toTimeString().split(" ")[0];
    window.__XM_LOGS.push("[" + t + "] " + m);
    if (window.__XM_LOGS.length > 50) window.__XM_LOGS.shift();
  }

  function sendPort(o) {
    try {
      o.slotIdx = window.__XM_SLOT;
      if (port) port.postMessage(o);
    } catch (e) {}
  }

  // Keyboard Gate: Never open Android keyboard automatically until user taps the screen!
  ["pointerdown", "touchstart", "mousedown"].forEach(ev => {
    window.addEventListener(ev, () => { userTouched = true; }, { passive: true, capture: true });
  });
  try {
    const origFocus = HTMLElement.prototype.focus;
    HTMLElement.prototype.focus = function() {
      if (!userTouched && !window.__XM_ACTIVE) return;
      return origFocus.apply(this, arguments);
    };
  } catch (e) {}

  function cleanUsername(raw) {
    return String(raw || "")
      .replace(/^@+/, "")
      .replace(/[\/\\\-–—_]+/g, "")
      .replace(/[^A-Za-z0-9]/g, "")
      .slice(0, 15);
  }

  function scrapeHandle() {
    try {
      const sw = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if (sw) {
        const m = sw.innerText.match(/@([A-Za-z0-9_]{1,15})/);
        if (m) return cleanUsername(m[1]);
      }
      const hm = document.body && document.body.innerHTML.match(/"screen_name":"([A-Za-z0-9_]{1,15})"/);
      if (hm) return cleanUsername(hm[1]);
      const prof = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (prof) {
        const h = prof.getAttribute("href") || "";
        if (h.startsWith("/") && h.length > 1) return cleanUsername(h.slice(1));
      }
    } catch (e) {}
    return "";
  }

  function setReactInput(el, val) {
    if (!el || val === undefined || val === null) return false;
    const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    const desc = Object.getOwnPropertyDescriptor(proto, "value");
    if (desc && desc.set) desc.set.call(el, val);
    else el.value = val;
    try {
      el.dispatchEvent(new InputEvent("input", { bubbles: true, cancelable: true, inputType: "insertText", data: String(val) }));
    } catch (e) {
      el.dispatchEvent(new Event("input", { bubbles: true }));
    }
    el.dispatchEvent(new Event("change", { bubbles: true }));
    el.dispatchEvent(new Event("blur", { bubbles: true }));
    return true;
  }

  const MONTHS = ["", "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
  function setReactSelect(sel, num) {
    if (!sel || !num) return false;
    const ts = String(num);
    const mn = (num >= 1 && num <= 12) ? MONTHS[num].toLowerCase() : "";
    for (let i = 0; i < sel.options.length; i++) {
      const o = sel.options[i];
      const ov = (o.value || "").trim();
      const ot = (o.text || "").trim().toLowerCase();
      if (ov === ts || ot === ts || (mn && ot === mn)) {
        sel.selectedIndex = i;
        const desc = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, "value");
        if (desc && desc.set) desc.set.call(sel, o.value);
        else sel.value = o.value;
        sel.dispatchEvent(new Event("input", { bubbles: true }));
        sel.dispatchEvent(new Event("change", { bubbles: true }));
        return true;
      }
    }
    return false;
  }

  function humanTap(el) {
    if (!el) return false;
    const target = el.closest('button, a, [role="button"], [role="link"]') || el;
    if (target.disabled || target.getAttribute("aria-disabled") === "true") return false;
    try { target.scrollIntoView({ block: "center", behavior: "instant" }); } catch (e) {}
    const r = target.getBoundingClientRect();
    const cx = Math.round(r.left + Math.max(2, r.width * (0.35 + Math.random() * 0.3)));
    const cy = Math.round(r.top + Math.max(2, r.height * (0.35 + Math.random() * 0.3)));
    const opts = { bubbles: true, cancelable: true, view: window, clientX: cx, clientY: cy };
    ["pointerover", "pointerdown", "mousedown", "pointerup", "mouseup", "click"].forEach(ev => {
      target.dispatchEvent(new MouseEvent(ev, opts));
    });
    if (typeof target.click === "function") {
      try { target.click(); } catch (e) {}
    }
    return true;
  }

  function getOtpInputs() {
    const s = document.querySelector('input[name="verfication_code"], input[name="verification_code"]');
    if (s) return [s];
    return Array.from(document.querySelectorAll('input[inputmode="numeric"], input[type="tel"], input[type="text"]')).filter(el => {
      const st = window.getComputedStyle(el);
      if (st.display === "none" || st.visibility === "hidden") return false;
      const nm = (el.name || "").toLowerCase();
      if (nm.includes("phone") || nm.includes("email") || nm === "name") return false;
      return el.maxLength === 1 || nm.includes("code") || el.inputMode === "numeric";
    });
  }

  // Wrong-OTP Auto-Clear Watcher driven by rules.json
  setInterval(() => {
    if (!window.__XM_RULES || window.__XM_RULES.autoClearWrongOtp === false) return;
    const boxes = getOtpInputs();
    if (!boxes.length) {
      window.__XM_BAD_OTP = "";
      return;
    }
    const code = boxes.map(b => (b.value || "").trim()).join("");
    const txt = (document.body ? document.body.innerText : "").toLowerCase();
    const kws = window.__XM_RULES.otpErrorKeywords || ["incorrect", "wrong code", "invalid code"];
    const hasErr = kws.some(k => txt.includes(String(k).toLowerCase()));
    if (hasErr && code.length > 0 && window.__XM_BAD_OTP !== code) {
      window.__XM_BAD_OTP = code;
      boxes.forEach(b => setReactInput(b, ""));
      logStep("Wrong OTP -> Cleared all boxes");
      sendPort({ type: "OTP_CLEARED" });
    }
  }, 600);

  // =========================================================================
  // TOUCH & ACTION MACRO RECORDER (Captures manual steps into JSON)
  // =========================================================================
  document.addEventListener("click", (ev) => {
    if (!window.__XM_RECORDING) return;
    const now = Date.now();
    const delay = window.__XM_LAST_REC_TS ? Math.min(5000, Math.max(400, now - window.__XM_LAST_REC_TS)) : 800;
    window.__XM_LAST_REC_TS = now;

    const el = ev.target.closest('button, a, [role="button"], input, select') || ev.target;
    const tag = (el.tagName || "").toLowerCase();
    const nameAttr = el.getAttribute("name") || "";
    const testId = el.getAttribute("data-testid") || "";
    const label = (el.innerText || el.getAttribute("aria-label") || "").trim().slice(0, 32);
    const xPct = +(ev.clientX / Math.max(1, window.innerWidth)).toFixed(3);
    const yPct = +(ev.clientY / Math.max(1, window.innerHeight)).toFixed(3);

    if (tag === "input" || tag === "select") return; // Handled on change/blur

    window.__XM_REC_STEPS.push({
      action: "tap",
      delayMs: delay,
      testId: testId,
      text: label,
      xPct: xPct,
      yPct: yPct
    });
    logStep("REC Tap: " + (label || testId || (xPct + "," + yPct)));
  }, true);

  document.addEventListener("change", (ev) => {
    if (!window.__XM_RECORDING) return;
    const el = ev.target;
    const tag = (el.tagName || "").toLowerCase();
    const nm = (el.getAttribute("name") || "").toLowerCase();
    const type = (el.getAttribute("type") || "").toLowerCase();

    let tokenVar = "";
    if (nm === "name") tokenVar = "{{NAME}}";
    else if (nm === "email" || type === "email") tokenVar = "{{EMAIL}}";
    else if (nm === "password" || type === "password") tokenVar = "{{PASSWORD}}";
    else if (nm === "username") tokenVar = "{{USERNAME}}";
    else if (tag === "select") {
      const sels = Array.from(document.querySelectorAll("select"));
      const idx = sels.indexOf(el);
      tokenVar = idx === 0 ? "{{DOB_M}}" : (idx === 1 ? "{{DOB_D}}" : "{{DOB_Y}}");
    } else if (nm.includes("code") || el.inputMode === "numeric" || el.maxLength === 1) {
      // Insert OTP pause marker once
      if (!window.__XM_REC_STEPS.some(s => s.action === "pause_otp")) {
        window.__XM_REC_STEPS.push({ action: "pause_otp", delayMs: 1000 });
        logStep("REC Marker: {{PAUSE_OTP}}");
      }
      return;
    }

    if (tokenVar) {
      window.__XM_REC_STEPS.push({
        action: tag === "select" ? "select" : "fill",
        delayMs: 500,
        selector: tag === "select" ? ("select:" + Array.from(document.querySelectorAll("select")).indexOf(el)) : ('input[name="' + el.getAttribute("name") + '"]'),
        value: tokenVar
      });
      logStep("REC Field: " + tokenVar);
    }
  }, true);

  function resolveVar(val, prof) {
    if (!prof) return val;
    return String(val)
      .replace("{{NAME}}", prof.name || "")
      .replace("{{EMAIL}}", prof.email || "")
      .replace("{{PASSWORD}}", prof.password || "")
      .replace("{{USERNAME}}", cleanUsername(prof.username || ""))
      .replace("{{DOB_M}}", String(prof.m || 5))
      .replace("{{DOB_D}}", String(prof.d || 15))
      .replace("{{DOB_Y}}", String(prof.y || 1999));
  }

  // =========================================================================
  // JSON MACRO PLAYER (Runs recorded or custom JSON steps + Topic/Follow rules)
  // =========================================================================
  async function playMacroSteps(steps, prof, cfg) {
    if (!Array.isArray(steps) || !steps.length) return;
    window.__XM_STOP = false;
    const minD = (cfg && cfg.minDelayMs) ? cfg.minDelayMs : 900;
    const maxD = (cfg && cfg.maxDelayMs) ? cfg.maxDelayMs : 1900;
    const jitter = () => new Promise(r => setTimeout(r, minD + Math.floor(Math.random() * Math.max(100, maxD - minD))));

    await jitter();
    logStep("Playing Macro (" + steps.length + " steps) -> " + (prof ? prof.email : ""));

    for (let i = 0; i < steps.length && !window.__XM_STOP; i++) {
      const st = steps[i];
      if (!st || !st.action) continue;
      await jitter();

      if (st.action === "fill") {
        const el = document.querySelector(st.selector);
        if (el) {
          setReactInput(el, resolveVar(st.value, prof));
          logStep("Fill -> " + st.value);
        }
      } else if (st.action === "select") {
        const parts = String(st.selector || "").split(":");
        const sels = document.querySelectorAll("select");
        const sEl = sels[parseInt(parts[1] || "0", 10)];
        if (sEl) {
          setReactSelect(sEl, resolveVar(st.value, prof));
          logStep("Select -> " + st.value);
        }
      } else if (st.action === "tap") {
        let target = null;
        if (st.testId) target = document.querySelector('[data-testid="' + st.testId + '"]');
        if (!target && st.text) {
          const low = st.text.toLowerCase();
          target = Array.from(document.querySelectorAll('button, a, [role="button"], span')).find(
            e => (e.innerText || "").trim().toLowerCase() === low
          );
        }
        if (!target && typeof st.xPct === "number" && typeof st.yPct === "number") {
          target = document.elementFromPoint(st.xPct * window.innerWidth, st.yPct * window.innerHeight);
        }
        if (target) {
          humanTap(target);
          logStep("Tap -> " + (st.text || st.testId || "Coord"));
        }
      } else if (st.action === "pause_otp") {
        logStep("Waiting for 6-Digit OTP...");
        while (!window.__XM_STOP) {
          const boxes = getOtpInputs();
          const code = boxes.map(b => (b.value || "").trim()).join("");
          if (code.length >= 6 && window.__XM_BAD_OTP !== code) break;
          await new Promise(r => setTimeout(r, 800));
        }
      } else if (st.action === "select_topics") {
        const need = (window.__XM_RULES && window.__XM_RULES.minTopics) || st.count || 3;
        const chips = Array.from(document.querySelectorAll('[role="button"], button')).filter(b => {
          const tx = (b.innerText || "").trim();
          return tx.length > 1 && tx.length < 28 && !/^(next|skip|back|done|continue)$/i.test(tx) && b.getAttribute("aria-pressed") !== "true";
        });
        for (let c = 0; c < Math.min(need, chips.length); c++) {
          humanTap(chips[c]);
          await new Promise(r => setTimeout(r, 250));
        }
        logStep("Selected " + need + " Topics");
      } else if (st.action === "follow_accounts") {
        const maxF = (window.__XM_RULES && window.__XM_RULES.followTarget) || st.count || 25;
        const fBtns = Array.from(document.querySelectorAll('[role="button"], button')).filter(
          b => (b.innerText || "").trim() === "Follow"
        );
        for (let f = 0; f < Math.min(maxF, fBtns.length); f++) {
          humanTap(fBtns[f]);
          await new Promise(r => setTimeout(r, 220));
        }
        logStep("Followed " + Math.min(maxF, fBtns.length) + " Accounts");
      }
    }

    const h = scrapeHandle();
    browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: h, manual: false });
    logStep("Macro Completed");
  }

  function connectPort() {
    try {
      port = browser.runtime.connectNative("browser");
      port.onMessage.addListener((msg) => {
        if (!msg || !msg.cmd) return;
        if (typeof msg.slotIdx === "number") {
          window.__XM_SLOT = msg.slotIdx;
          browser.runtime.sendMessage({ action: "REGISTER_SLOT", slotIdx: msg.slotIdx, handle: scrapeHandle() });
        }
        if (typeof msg.isActive === "boolean") window.__XM_ACTIVE = msg.isActive;
        if (msg.rules) window.__XM_RULES = msg.rules;
        if (msg.profile) window.__XM_PROFILE = msg.profile;

        if (msg.cmd === "START_REC") {
          window.__XM_RECORDING = true;
          window.__XM_REC_STEPS = [];
          window.__XM_LAST_REC_TS = Date.now();
          logStep("🔴 Recording Manual Actions...");
        } else if (msg.cmd === "STOP_REC") {
          window.__XM_RECORDING = false;
          logStep("⏹ Saved " + window.__XM_REC_STEPS.length + " Steps");
          port.postMessage({ type: "MACRO_RECORDED", steps: window.__XM_REC_STEPS });
        } else if (msg.cmd === "PLAY_MACRO") {
          playMacroSteps(msg.steps, msg.profile, msg.cfg);
        } else if (msg.cmd === "STOP_ALL") {
          window.__XM_STOP = true;
          window.__XM_RECORDING = false;
        } else if (msg.cmd === "REQUEST_HARVEST") {
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeHandle(), manual: true });
        } else if (msg.cmd === "REQUEST_DIAG") {
          port.postMessage({ type: "DIAG_REPORT", diag: "URL: " + location.href + "\n" + window.__XM_LOGS.join("\n") });
        }
      });
      port.onDisconnect.addListener(() => setTimeout(connectPort, 1000));
    } catch (e) {}
  }
  connectPort();

  setInterval(() => {
    const h = scrapeHandle();
    if (h || window.__XM_SLOT >= 0) {
      browser.runtime.sendMessage({ action: "REGISTER_SLOT", slotIdx: window.__XM_SLOT, handle: h });
    }
  }, 2500);
})();
