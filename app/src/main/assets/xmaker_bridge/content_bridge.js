(function() {
  if (window.__XMAKER_P11_CORE) return;
  window.__XMAKER_P11_CORE = true;
  window.__XM_LOGS = ["[P1.1] GeckoView Viewport & Full Auto-Signup Ready"];
  window.__XM_SLOT = -1;
  window.__XM_ACTIVE = false;
  window.__XM_STOP = false;
  window.__XM_RUNNING = false;
  window.__XM_RECORDING = false;
  window.__XM_REC_STEPS = [];
  window.__XM_LAST_REC_TS = 0;
  window.__XM_PROFILE = null;
  window.__XM_ZOOM_PCT = 55;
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
    try {
      o.slotIdx = window.__XM_SLOT;
      if (port) port.postMessage(o);
    } catch (e) {}
  }

  // Clean Viewport Scaling for 4-Grid (No oversized Apple button, No black bottom void)
  function applyCleanViewport(pct) {
    try {
      const p = Math.max(35, Math.min(100, pct || window.__XM_ZOOM_PCT || 55));
      window.__XM_ZOOM_PCT = p;
      const virtW = Math.round(39000 / p);
      let meta = document.querySelector('meta[name="viewport"]');
      if (!meta) {
        meta = document.createElement("meta");
        meta.name = "viewport";
        (document.head || document.documentElement).appendChild(meta);
      }
      meta.setAttribute("content", "width=" + virtW + ", initial-scale=" + (p / 100).toFixed(2) + ", user-scalable=yes");
    } catch (e) {}
  }
  applyCleanViewport(55);
  document.addEventListener("DOMContentLoaded", () => applyCleanViewport(window.__XM_ZOOM_PCT));

  // Keyboard Gate: Never pop up Android keyboard automatically until user taps the screen!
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
    try { if (el._valueTracker) el._valueTracker.setValue(""); } catch (e) {}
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

  // Wrong-OTP Auto-Clear Watcher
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
  }, 550);

  // =========================================================================
  // TOUCH & ACTION MACRO RECORDER
  // =========================================================================
  document.addEventListener("click", (ev) => {
    if (!window.__XM_RECORDING) return;
    const now = Date.now();
    const delay = window.__XM_LAST_REC_TS ? Math.min(5000, Math.max(400, now - window.__XM_LAST_REC_TS)) : 800;
    window.__XM_LAST_REC_TS = now;

    const el = ev.target.closest('button, a, [role="button"], input, select') || ev.target;
    const tag = (el.tagName || "").toLowerCase();
    const testId = el.getAttribute("data-testid") || "";
    const label = (el.innerText || el.getAttribute("aria-label") || "").trim().slice(0, 32);
    const xPct = +(ev.clientX / Math.max(1, window.innerWidth)).toFixed(3);
    const yPct = +(ev.clientY / Math.max(1, window.innerHeight)).toFixed(3);
    if (tag === "input" || tag === "select") return;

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
  // FULL SMART AUTO-SIGNUP + ONBOARDING ENGINE (Handles Login Redirect, Name,
  // Email, DOB, OTP Wait, Password, Clean Username Digit Retry, 3+ Topics, 25+ Follows)
  // =========================================================================
  async function runSmartAutoSignup(prof, cfg, customSteps) {
    if (!prof || !prof.email) return;
    try { sessionStorage.setItem("__xm_prof", JSON.stringify(prof)); } catch (e) {}
    if (window.__XM_RUNNING) return;
    window.__XM_RUNNING = true;
    window.__XM_STOP = false;
    window.__XM_USER_TRY = 0;

    const minD = (cfg && cfg.minDelayMs) ? cfg.minDelayMs : 900;
    const maxD = (cfg && cfg.maxDelayMs) ? cfg.maxDelayMs : 1900;
    const wait = (base) => new Promise(r => setTimeout(r, base + Math.floor(Math.random() * Math.max(200, maxD - minD))));

    await wait(700);
    logStep("Auto-Signup Engine Started -> " + prof.email);

    try {
      for (let step = 0; step < 110 && !window.__XM_STOP; step++) {
        applyCleanViewport(window.__XM_ZOOM_PCT);
        const url = String(location.href || "").toLowerCase();
        const txt = document.body ? document.body.innerText : "";
        const lowTxt = txt.toLowerCase();

        // 0. Done -> Harvest token & clean handle
        if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
          const h = scrapeHandle() || cleanUsername(prof.username);
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
          logStep("SUCCESS -> @" + h);
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: h, manual: false });
          break;
        }

        const els = Array.from(document.querySelectorAll('a, [role="button"], button, span'));
        const nInp = document.querySelector('input[name="name"], input[autocomplete="name"]');
        const sels = document.querySelectorAll("select");
        const otpBoxes = getOtpInputs();
        const pInp = document.querySelector('input[name="password"], input[type="password"]');
        const uInp = document.querySelector('input[name="username"]');

        // 1. If on Login ("Email or username") or Landing ("See what's happening"), open Signup!
        if (!nInp && sels.length < 3 && !otpBoxes.length && !pInp && !uInp) {
          const su = document.querySelector('a[href="/i/flow/signup"], a[href*="signup"], [data-testid="signupButton"]') ||
            els.find(e => /^(create account|sign up)$/i.test((e.innerText || "").trim()));
          if (su) {
            humanTap(su.closest('a, [role="button"], button') || su);
            logStep("Opened Signup Form");
            await wait(1100);
            continue;
          } else if (url.includes("/flow/login") || lowTxt.includes("sign in to x") || lowTxt.includes("email or username")) {
            logStep("Switching Login -> Signup");
            location.replace("https://x.com/i/flow/signup");
            await wait(1400);
            continue;
          }
        }

        // 2. Switch Phone -> Email
        const emTog = els.find(e => /use email instead/i.test((e.innerText || "").trim()));
        if (emTog) {
          humanTap(emTog.closest('[role="button"], button') || emTog);
          logStep("Switched Phone -> Email");
          await wait(500);
        }

        // 3. Fill Name & Email
        const eInp = document.querySelector('input[name="email"], input[type="email"]');
        if (nInp && !nInp.value && prof.name) {
          setReactInput(nInp, prof.name);
          logStep("Filled Name: " + prof.name);
          await wait(350);
        }
        if (eInp && !eInp.value && prof.email) {
          setReactInput(eInp, prof.email);
          logStep("Filled Email: " + prof.email);
          await wait(350);
        }

        // 4. Fill Birthday Dropdowns
        if (sels.length >= 3) {
          let dobChanged = false;
          if (prof.m && (!sels[0].value || sels[0].selectedIndex <= 0)) dobChanged = setReactSelect(sels[0], prof.m) || dobChanged;
          if (prof.d && (!sels[1].value || sels[1].selectedIndex <= 0)) dobChanged = setReactSelect(sels[1], prof.d) || dobChanged;
          if (prof.y && (!sels[2].value || sels[2].selectedIndex <= 0 || sels[2].value === "2026")) dobChanged = setReactSelect(sels[2], prof.y) || dobChanged;
          if (dobChanged) {
            logStep("Filled DOB: " + prof.m + "/" + prof.d + "/" + prof.y);
            await wait(450);
          }
        }

        // 5. OTP Screen -> Wait for 6 digits (Wrong OTP auto-cleared by watcher)
        if (otpBoxes.length > 0) {
          const code = otpBoxes.map(b => (b.value || "").trim()).join("");
          if (code.length < 6 || window.__XM_BAD_OTP === code) {
            await wait(900);
            continue;
          }
        }

        // 6. Password Step
        if (pInp && !pInp.value && prof.password) {
          setReactInput(pInp, prof.password);
          logStep("Filled Password");
          await wait(400);
        }

        // 7. Username Step (Clean alphanumeric + digit retry if taken)
        if (uInp) {
          const taken = lowTxt.includes("taken") || lowTxt.includes("unavailable") || lowTxt.includes("already") || lowTxt.includes("try another");
          const curU = cleanUsername(uInp.value);
          if (!curU || curU.length < 4 || taken) {
            window.__XM_USER_TRY++;
            const stem = cleanUsername(prof.username).replace(/[0-9]+/g, "").slice(0, 9) || "xuser";
            const nextU = (stem + String(1000 + Math.floor(Math.random() * 899999))).slice(0, 15);
            prof.username = nextU;
            setReactInput(uInp, nextU);
            logStep("Set Clean Username -> @" + nextU);
            await wait(450);
          }
        }

        // 8. Onboarding Topics (>= minTopics from rules.json)
        if (/pick your interests|choose.*topics|interests/i.test(txt)) {
          const need = (window.__XM_RULES && window.__XM_RULES.minTopics) || 3;
          const pressed = els.filter(b => b.getAttribute("aria-pressed") === "true").length;
          if (pressed < need) {
            const chips = els.filter(b => {
              const tx = (b.innerText || "").trim();
              return tx.length > 1 && tx.length < 28 && !/^(next|skip|back|done|continue)$/i.test(tx) && b.getAttribute("aria-pressed") !== "true";
            });
            for (let c = 0; c < Math.min(need + 1 - pressed, chips.length); c++) {
              humanTap(chips[c]);
              await new Promise(r => setTimeout(r, 240));
            }
            logStep("Selected Topics (" + need + "+)");
          }
        }

        // 9. Onboarding Follow Accounts (followTarget from rules.json, default 25)
        if (/follow.*account|who to follow|suggested/i.test(txt)) {
          const maxF = (window.__XM_RULES && window.__XM_RULES.followTarget) || 25;
          const fBtns = els.filter(b => (b.innerText || "").trim() === "Follow");
          if (fBtns.length > 0) {
            const toClick = Math.min(maxF, fBtns.length);
            for (let f = 0; f < toClick; f++) {
              humanTap(fBtns[f]);
              await new Promise(r => setTimeout(r, 200));
            }
            logStep("Followed " + toClick + " Accounts");
          }
        }

        // 10. Click Next / Sign up / Continue / Skip
        if (nInp || sels.length >= 3 || otpBoxes.length || pInp || uInp || /customize|create your account|interests|follow|notifications/i.test(txt)) {
          const nxt = els.find(b => !b.disabled && b.getAttribute("aria-disabled") !== "true" && /^(next|sign up|continue|skip for now)$/i.test((b.innerText || "").trim()));
          if (nxt) {
            humanTap(nxt.closest('[role="button"], button') || nxt);
            logStep("Clicked -> " + nxt.innerText.trim());
            await wait(1100);
            browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeHandle(), manual: false });
            continue;
          }
        }

        await wait(850);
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
        if (typeof msg.isActive === "boolean") window.__XM_ACTIVE = msg.isActive;
        if (typeof msg.zoomPct === "number") applyCleanViewport(msg.zoomPct);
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
          runSmartAutoSignup(msg.profile, msg.cfg, msg.steps);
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
      port.onDisconnect.addListener(() => setTimeout(connectPort, 1000));
    } catch (e) {}
  }
  connectPort();

  // Auto-resume if navigation happened during signup
  try {
    const saved = sessionStorage.getItem("__xm_prof");
    if (saved) runSmartAutoSignup(JSON.parse(saved), null, null);
  } catch (e) {}

  setInterval(() => {
    const h = scrapeHandle();
    if (h || window.__XM_SLOT >= 0) {
      browser.runtime.sendMessage({ action: "REGISTER_SLOT", slotIdx: window.__XM_SLOT, handle: h });
    }
  }, 2500);
})();
