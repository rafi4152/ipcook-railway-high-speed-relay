(function() {
  if (window.__XMAKER_P12_EQ) return;
  window.__XMAKER_P12_EQ = true;
  window.__XM_LOGS = ["[P1.2] Equalizer Viewport + 5-Backup Engine Ready"];
  window.__XM_SLOT = -1;
  window.__XM_BOT_ON = true;
  window.__XM_STOP = false;
  window.__XM_RUNNING = false;
  window.__XM_RECORDING = false;
  window.__XM_REC_STEPS = [];
  window.__XM_LAST_REC_TS = 0;
  window.__XM_PROFILE = null;
  window.__XM_ZOOM_PCT = 44;
  window.__XM_RULES = {
    otpErrorKeywords: ["incorrect", "wrong code", "invalid code", "code is invalid", "please try again", "didn't match", "expired"],
    minTopics: 3,
    followTarget: 25,
    autoClearWrongOtp: true
  };
  window.__XM_BAD_OTP = "";
  window.__XM_USER_TRY = 0;

  let port = null;
  let userTouched = false;

  function logStep(m) {
    const t = new Date().toTimeString().split(" ")[0];
    window.__XM_LOGS.push("[" + t + "] " + m);
    if (window.__XM_LOGS.length > 50) window.__XM_LOGS.shift();
  }

  function sendPort(o) {
    try { o.slotIdx = window.__XM_SLOT; if (port) port.postMessage(o); } catch (e) {}
  }

  // Real-Time Equalizer Viewport Scaler (Works live with VIEWPORT_MODE_DESKTOP!)
  function applyEqualizerZoom(pct) {
    try {
      const p = Math.max(25, Math.min(100, pct || window.__XM_ZOOM_PCT || 44));
      window.__XM_ZOOM_PCT = p;
      // Smaller zoom % => wider virtual viewport width => shrinks full X UI cleanly inside 4-grid!
      const virtW = Math.round(38000 / p);
      let meta = document.querySelector('meta[name="viewport"]');
      if (!meta) {
        meta = document.createElement("meta");
        meta.name = "viewport";
        (document.head || document.documentElement).appendChild(meta);
      }
      meta.setAttribute("content", "width=" + virtW + ", initial-scale=" + (p / 100).toFixed(2) + ", user-scalable=yes");
    } catch (e) {}
  }
  applyEqualizerZoom(44);
  document.addEventListener("DOMContentLoaded", () => applyEqualizerZoom(window.__XM_ZOOM_PCT));

  // Keyboard Gate: Never pop up Android keyboard automatically until user taps the screen
  ["pointerdown", "touchstart", "mousedown"].forEach(ev => {
    window.addEventListener(ev, () => { userTouched = true; }, { passive: true, capture: true });
  });
  try {
    const origFocus = HTMLElement.prototype.focus;
    HTMLElement.prototype.focus = function() {
      if (!userTouched) return;
      return origFocus.apply(this, arguments);
    };
  } catch (e) {}

  function cleanUsername(raw) {
    return String(raw || "").replace(/^@+/, "").replace(/[\/\\\-–—_]+/g, "").replace(/[^A-Za-z0-9]/g, "").slice(0, 15);
  }

  function scrapeHandle() {
    try {
      const sw = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if (sw) { const m = sw.innerText.match(/@([A-Za-z0-9_]{1,15})/); if (m) return cleanUsername(m[1]); }
      const hm = document.body && document.body.innerHTML.match(/"screen_name":"([A-Za-z0-9_]{1,15})"/);
      if (hm) return cleanUsername(hm[1]);
      const prof = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (prof) { const h = prof.getAttribute("href") || ""; if (h.startsWith("/") && h.length > 1) return cleanUsername(h.slice(1)); }
    } catch (e) {}
    return "";
  }

  function setReactInput(el, val) {
    if (!el || val === undefined || val === null) return false;
    const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    const desc = Object.getOwnPropertyDescriptor(proto, "value");
    if (desc && desc.set) desc.set.call(el, val); else el.value = val;
    try { if (el._valueTracker) el._valueTracker.setValue(""); } catch (e) {}
    try { el.dispatchEvent(new InputEvent("input", { bubbles: true, cancelable: true, inputType: "insertText", data: String(val) })); }
    catch (e) { el.dispatchEvent(new Event("input", { bubbles: true })); }
    el.dispatchEvent(new Event("change", { bubbles: true }));
    el.dispatchEvent(new Event("blur", { bubbles: true }));
    return true;
  }

  function findField5Backup(kind) {
    const all = Array.from(document.querySelectorAll("input")).filter(e => {
      const st = window.getComputedStyle(e);
      return st.display !== "none" && st.visibility !== "hidden" && e.type !== "hidden";
    });
    if (kind === "name") {
      return document.querySelector('input[name="name"]')
        || document.querySelector('input[autocomplete="name"]')
        || all.find(e => /name/i.test(e.getAttribute("aria-label") || e.placeholder || ""))
        || (all.length >= 2 && all[0].type === "text" && all[1].type === "email" ? all[0] : null);
    }
    if (kind === "email") {
      return document.querySelector('input[name="email"]')
        || document.querySelector('input[type="email"]')
        || document.querySelector('input[name="username_or_email"]')
        || all.find(e => /email/i.test(e.getAttribute("aria-label") || e.placeholder || ""))
        || (all.length >= 2 && all[0].name === "name" ? all[1] : null);
    }
    if (kind === "password") {
      return document.querySelector('input[name="password"]')
        || document.querySelector('input[type="password"]')
        || all.find(e => /password/i.test(e.getAttribute("aria-label") || e.placeholder || ""));
    }
    if (kind === "username") {
      return document.querySelector('input[name="username"]')
        || all.find(e => /username/i.test(e.getAttribute("aria-label") || e.placeholder || ""));
    }
    return null;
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
        if (desc && desc.set) desc.set.call(sel, o.value); else sel.value = o.value;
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
    ["pointerover", "pointerdown", "mousedown", "pointerup", "mouseup", "click"].forEach(ev => target.dispatchEvent(new MouseEvent(ev, opts)));
    try { target.click(); } catch (e) {}
    try { const sp = target.querySelector("span"); if (sp) sp.click(); } catch (e) {}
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

  // Wrong-OTP Auto-Clear Watcher
  setInterval(() => {
    if (!window.__XM_RULES || window.__XM_RULES.autoClearWrongOtp === false) return;
    const boxes = getOtpInputs();
    if (!boxes.length) { window.__XM_BAD_OTP = ""; return; }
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
  }, 500);

  // Touch & Action Macro Recorder
  document.addEventListener("click", (ev) => {
    if (!window.__XM_RECORDING) return;
    const now = Date.now();
    const delay = window.__XM_LAST_REC_TS ? Math.min(5000, Math.max(400, now - window.__XM_LAST_REC_TS)) : 800;
    window.__XM_LAST_REC_TS = now;
    const el = ev.target.closest('button, a, [role="button"], input, select') || ev.target;
    const tag = (el.tagName || "").toLowerCase();
    if (tag === "input" || tag === "select") return;
    const testId = el.getAttribute("data-testid") || "";
    const label = (el.innerText || el.getAttribute("aria-label") || "").trim().slice(0, 32);
    const xPct = +(ev.clientX / Math.max(1, window.innerWidth)).toFixed(3);
    const yPct = +(ev.clientY / Math.max(1, window.innerHeight)).toFixed(3);
    window.__XM_REC_STEPS.push({ action: "tap", delayMs: delay, testId: testId, text: label, xPct: xPct, yPct: yPct });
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

  async function run5BackupAutoSignup(prof, cfg) {
    if (!prof || !prof.email || !window.__XM_BOT_ON) return;
    try { sessionStorage.setItem("__xm_prof", JSON.stringify(prof)); } catch (e) {}
    if (window.__XM_RUNNING) return;
    window.__XM_RUNNING = true;
    window.__XM_STOP = false;
    window.__XM_USER_TRY = 0;

    const minD = (cfg && cfg.minDelayMs) ? cfg.minDelayMs : 850;
    const maxD = (cfg && cfg.maxDelayMs) ? cfg.maxDelayMs : 1750;
    const wait = (base) => new Promise(r => setTimeout(r, base + Math.floor(Math.random() * Math.max(200, maxD - minD))));

    await wait(550);
    logStep("5-Backup Engine Running -> " + prof.email);

    try {
      for (let step = 0; step < 120 && !window.__XM_STOP && window.__XM_BOT_ON; step++) {
        applyEqualizerZoom(window.__XM_ZOOM_PCT);
        const url = String(location.href || "").toLowerCase();
        const txt = document.body ? document.body.innerText : "";
        const lowTxt = txt.toLowerCase();

        if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
          const h = scrapeHandle() || cleanUsername(prof.username);
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
          logStep("SUCCESS -> @" + h);
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: h, manual: false });
          break;
        }

        const els = Array.from(document.querySelectorAll('a, [role="button"], button, span'));
        const nInp = findField5Backup("name");
        const eInp = findField5Backup("email");
        const sels = document.querySelectorAll("select");
        const otpBoxes = getOtpInputs();
        const pInp = findField5Backup("password");
        const uInp = findField5Backup("username");

        if (!nInp && !eInp && sels.length < 3 && !otpBoxes.length && !pInp && !uInp) {
          const su = document.querySelector('a[href="/i/flow/signup"]')
            || document.querySelector('a[href*="signup"]')
            || document.querySelector('[data-testid="signupButton"]')
            || els.find(e => /^(create account|sign up)$/i.test((e.innerText || "").trim()));
          if (su) {
            humanTap(su);
            logStep("Step 1: Opened Signup");
            await wait(1000);
            continue;
          } else if (url.includes("/flow/login") || lowTxt.includes("sign in to x") || lowTxt.includes("email or username")) {
            location.replace("https://x.com/i/flow/signup");
            await wait(1250);
            continue;
          }
        }

        const emTog = els.find(e => /use email instead/i.test((e.innerText || "").trim()));
        if (emTog) {
          humanTap(emTog);
          logStep("Step 2: Switched to Email");
          await wait(450);
        }

        if (nInp && !nInp.value && prof.name) {
          setReactInput(nInp, prof.name);
          logStep("Step 2: Name -> " + prof.name);
          await wait(280);
        }
        if (eInp && !eInp.value && prof.email) {
          setReactInput(eInp, prof.email);
          logStep("Step 2: Email -> " + prof.email);
          await wait(280);
        }

        if (sels.length >= 3) {
          let dobOk = false;
          if (prof.m && (!sels[0].value || sels[0].selectedIndex <= 0)) dobOk = setReactSelect(sels[0], prof.m) || dobOk;
          if (prof.d && (!sels[1].value || sels[1].selectedIndex <= 0)) dobOk = setReactSelect(sels[1], prof.d) || dobOk;
          if (prof.y && (!sels[2].value || sels[2].selectedIndex <= 0 || sels[2].value === "2026")) dobOk = setReactSelect(sels[2], prof.y) || dobOk;
          if (dobOk) {
            logStep("Step 2: DOB -> " + prof.m + "/" + prof.d + "/" + prof.y);
            await wait(380);
          }
        }

        if (otpBoxes.length > 0) {
          const code = otpBoxes.map(b => (b.value || "").trim()).join("");
          if (code.length < 6 || window.__XM_BAD_OTP === code) {
            await wait(850);
            continue;
          }
        }

        if (pInp && !pInp.value && prof.password) {
          setReactInput(pInp, prof.password);
          logStep("Step 4: Password Set");
          await wait(320);
        }

        if (uInp) {
          const taken = lowTxt.includes("taken") || lowTxt.includes("unavailable") || lowTxt.includes("already") || lowTxt.includes("try another");
          const curU = cleanUsername(uInp.value);
          if (!curU || curU.length < 4 || taken) {
            window.__XM_USER_TRY++;
            const stem = cleanUsername(prof.username).replace(/[0-9]+/g, "").slice(0, 9) || "xuser";
            const nextU = (stem + String(1000 + Math.floor(Math.random() * 899999))).slice(0, 15);
            prof.username = nextU;
            setReactInput(uInp, nextU);
            logStep("Step 5: Username -> @" + nextU);
            await wait(380);
          }
        }

        if (/pick your interests|choose.*topics|interests/i.test(txt)) {
          const need = (window.__XM_RULES && window.__XM_RULES.minTopics) || 3;
          const pressed = els.filter(b => b.getAttribute("aria-pressed") === "true" || b.getAttribute("aria-checked") === "true").length;
          if (pressed < need) {
            const chips = els.filter(b => {
              const tx = (b.innerText || "").trim();
              return tx.length > 1 && tx.length < 28 && !/^(next|skip|back|done|continue)$/i.test(tx) && b.getAttribute("aria-pressed") !== "true";
            });
            for (let c = 0; c < Math.min(need + 1 - pressed, chips.length); c++) {
              humanTap(chips[c]);
              await new Promise(r => setTimeout(r, 200));
            }
            logStep("Step 6: Picked " + need + "+ Topics");
          }
        }

        if (/follow.*account|who to follow|suggested/i.test(txt)) {
          const maxF = (window.__XM_RULES && window.__XM_RULES.followTarget) || 25;
          const fBtns = els.filter(b => (b.innerText || "").trim() === "Follow");
          if (fBtns.length > 0) {
            const toClick = Math.min(maxF, fBtns.length);
            for (let f = 0; f < toClick; f++) {
              humanTap(fBtns[f]);
              await new Promise(r => setTimeout(r, 170));
            }
            logStep("Step 7: Followed " + toClick + " Accounts");
          }
        }

        if (nInp || eInp || sels.length >= 3 || otpBoxes.length || pInp || uInp || /customize|create your account|interests|follow|notifications/i.test(txt)) {
          const nxt = document.querySelector('[data-testid="ocfEnterTextNextButton"]:not([disabled])')
            || document.querySelector('[data-testid="ocfSettingsListNextButton"]:not([disabled])')
            || document.querySelector('[data-testid="ocfSignupNextLink"]')
            || els.find(b => !b.disabled && b.getAttribute("aria-disabled") !== "true" && /^(next|sign up|continue|skip for now)$/i.test((b.innerText || "").trim()));
          if (nxt) {
            humanTap(nxt);
            logStep("Advance -> " + (nxt.innerText || "Next").trim());
            await wait(1000);
            browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeHandle(), manual: false });
            continue;
          }
        }

        await wait(800);
      }
    } finally {
      window.__XM_RUNNING = false;
    }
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
        if (typeof msg.botOn === "boolean") window.__XM_BOT_ON = msg.botOn;
        if (typeof msg.zoomPct === "number") applyEqualizerZoom(msg.zoomPct);
        if (msg.rules) window.__XM_RULES = msg.rules;
        if (msg.profile) window.__XM_PROFILE = msg.profile;

        if (msg.cmd === "SET_ZOOM") {
          applyEqualizerZoom(msg.zoomPct);
        } else if (msg.cmd === "START_REC") {
          window.__XM_RECORDING = true;
          window.__XM_REC_STEPS = [];
          window.__XM_LAST_REC_TS = Date.now();
          logStep("🔴 Recording Manual Actions...");
        } else if (msg.cmd === "STOP_REC") {
          window.__XM_RECORDING = false;
          logStep("⏹ Saved " + window.__XM_REC_STEPS.length + " Steps");
          port.postMessage({ type: "MACRO_RECORDED", steps: window.__XM_REC_STEPS });
        } else if (msg.cmd === "PLAY_MACRO") {
          run5BackupAutoSignup(msg.profile, msg.cfg);
        } else if (msg.cmd === "STOP_ALL") {
          window.__XM_STOP = true;
          window.__XM_RUNNING = false;
          window.__XM_RECORDING = false;
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
        } else if (msg.cmd === "REQUEST_HARVEST") {
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeHandle(), manual: true });
        } else if (msg.cmd === "REQUEST_DIAG") {
          port.postMessage({ type: "DIAG_REPORT", diag: "URL: " + location.href + "\n" + window.__XM_LOGS.join("\n") });
        }
      });
      port.onDisconnect.addListener(() => setTimeout(connectPort, 900));
    } catch (e) {}
  }
  connectPort();

  try {
    const saved = sessionStorage.getItem("__xm_prof");
    if (saved) run5BackupAutoSignup(JSON.parse(saved), null);
  } catch (e) {}

  setInterval(() => {
    const h = scrapeHandle();
    if (h || window.__XM_SLOT >= 0) browser.runtime.sendMessage({ action: "REGISTER_SLOT", slotIdx: window.__XM_SLOT, handle: h });
  }, 2500);
})();
