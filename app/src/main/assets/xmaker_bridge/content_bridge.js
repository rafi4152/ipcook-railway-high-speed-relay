(function() {
  if (window.__XMAKER_P15_MASTER) return;
  window.__XMAKER_P15_MASTER = true;
  window.__XM_LOGS = ["[P1.5] GoLogin Anti-Detect + Fast 20-Follow + Auto-Extensions Ready"];
  window.__XM_SLOT = parseInt(sessionStorage.getItem("__xm_slot_idx") || "-1", 10);
  window.__XM_BOT_ON = true;
  window.__XM_STOP = false;
  window.__XM_RUNNING = false;
  window.__XM_RECORDING = false;
  window.__XM_REC_STEPS = [];
  window.__XM_LAST_REC_TS = 0;
  window.__XM_PROFILE = null;
  window.__XM_ZOOM_PCT = 44;
  window.__XM_CAPTCHA_REPORTED = false;
  window.__XM_AUTO_EXT_RAN = false;
  window.__XM_GOLOGIN = {
    blockWebRtc: true,
    canvasNoise: false,
    audioNoise: false,
    cores: 8,
    memory: 8,
    screenW: 1080,
    screenH: 2400,
    cleanWebdriver: true
  };
  window.__XM_RULES = {
    otpErrorKeywords: ["incorrect", "wrong code", "invalid code", "code is invalid", "please try again", "didn't match", "expired"],
    minTopics: 5,
    maxTopics: 10,
    followTarget: 20,
    autoClearWrongOtp: true
  };
  window.__XM_AUTO_SCRIPTS = [];
  window.__XM_BAD_OTP = "";
  window.__XM_USER_TRY = 0;

  let port = null;
  let userTouched = false;

  function logStep(m) {
    const t = new Date().toTimeString().split(" ")[0];
    window.__XM_LOGS.push("[" + t + "] " + m);
    if (window.__XM_LOGS.length > 55) window.__XM_LOGS.shift();
  }

  function sendPort(o) {
    try { o.slotIdx = window.__XM_SLOT; if (port) port.postMessage(o); } catch (e) {}
  }

  // GoLogin-Style Coherent Anti-Detect Engine (Optional / Non-Interfering)
  function applyGoLoginShield(gl) {
    if (!gl) return;
    window.__XM_GOLOGIN = gl;
    try {
      if (gl.cleanWebdriver) {
        Object.defineProperty(navigator, "webdriver", { get: () => undefined, configurable: true });
      }
      if (gl.cores) {
        Object.defineProperty(navigator, "hardwareConcurrency", { get: () => gl.cores, configurable: true });
      }
      if (gl.memory) {
        Object.defineProperty(navigator, "deviceMemory", { get: () => gl.memory, configurable: true });
      }
      if (gl.blockWebRtc && window.RTCPeerConnection) {
        const OrigRTC = window.RTCPeerConnection;
        window.RTCPeerConnection = function(cfg, k) {
          if (cfg && cfg.iceServers) cfg.iceServers = [];
          return new OrigRTC(cfg, k);
        };
        window.RTCPeerConnection.prototype = OrigRTC.prototype;
      }
      if (gl.canvasNoise && !window.__XM_CANVAS_HOOKED && window.HTMLCanvasElement) {
        window.__XM_CANVAS_HOOKED = true;
        const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
        HTMLCanvasElement.prototype.toDataURL = function() {
          try {
            const ctx = this.getContext("2d");
            if (ctx && this.width > 0 && this.height > 0) {
              const d = ctx.getImageData(0, 0, 1, 1);
              d.data[0] = (d.data[0] + 1) % 256;
              ctx.putImageData(d, 0, 0);
            }
          } catch (e) {}
          return origToDataURL.apply(this, arguments);
        };
      }
    } catch (e) {}
  }
  applyGoLoginShield(window.__XM_GOLOGIN);

  function applyEqualizerZoom(pct) {
    try {
      const p = Math.max(25, Math.min(100, pct || window.__XM_ZOOM_PCT || 44));
      window.__XM_ZOOM_PCT = p;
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

  // Keyboard Gate & Block X's '?' Keyboard Shortcuts Modal
  ["pointerdown", "touchstart", "mousedown"].forEach(ev => {
    window.addEventListener(ev, () => { userTouched = true; }, { passive: true, capture: true });
  });
  window.addEventListener("keydown", (ev) => {
    const tag = (ev.target && ev.target.tagName || "").toUpperCase();
    if (tag !== "INPUT" && tag !== "TEXTAREA" && (ev.key === "?" || ev.key === "/")) {
      ev.stopImmediatePropagation();
      ev.preventDefault();
    }
  }, true);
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
      if (sw) {
        const m = sw.innerText.match(/@([A-Za-z0-9_]{1,15})/);
        if (m) return cleanUsername(m[1]);
      }
      const prof = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (prof) {
        const h = prof.getAttribute("href") || "";
        if (h.startsWith("/") && h.length > 2) return cleanUsername(h.slice(1));
      }
      const hm = document.body && document.body.innerHTML.match(/"screen_name":"([A-Za-z0-9_]{1,15})"/);
      if (hm) return cleanUsername(hm[1]);
    } catch (e) {}
    return "";
  }

  function syncSlotRegistration() {
    if (window.__XM_SLOT < 0) return;
    const h = scrapeHandle();
    if (h && window.__XM_PROFILE && window.__XM_PROFILE.username !== h) {
      window.__XM_PROFILE.username = h;
      sendPort({ type: "USERNAME_LOCKED", username: h });
    }
    browser.runtime.sendMessage({
      action: "REGISTER_SLOT",
      slotIdx: window.__XM_SLOT,
      handle: h || (window.__XM_PROFILE ? window.__XM_PROFILE.username : ""),
      profile: window.__XM_PROFILE
    });
  }

  function runPostCreationAutoExtensions() {
    if (window.__XM_AUTO_EXT_RAN) return;
    window.__XM_AUTO_EXT_RAN = true;
    const list = window.__XM_AUTO_SCRIPTS || [];
    for (let i = 0; i < list.length; i++) {
      const item = list[i];
      if (item && item.autoRunOnCreate && item.code) {
        try {
          logStep("🧩 Auto-Extension -> " + (item.name || "Script #" + (i + 1)));
          (new Function(item.code))();
        } catch (e) {
          logStep("Auto-Ext Err: " + e.message);
        }
      }
    }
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
  }, 450);

  // Touch & Action Macro Recorder
  document.addEventListener("click", (ev) => {
    if (!window.__XM_RECORDING) return;
    const now = Date.now();
    const delay = window.__XM_LAST_REC_TS ? Math.min(4000, Math.max(350, now - window.__XM_LAST_REC_TS)) : 650;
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
        window.__XM_REC_STEPS.push({ action: "pause_otp", delayMs: 800 });
        logStep("REC Marker: {{PAUSE_OTP}}");
      }
      return;
    }
    if (tokenVar) {
      window.__XM_REC_STEPS.push({
        action: tag === "select" ? "select" : "fill",
        delayMs: 400,
        selector: tag === "select" ? ("select:" + Array.from(document.querySelectorAll("select")).indexOf(el)) : ('input[name="' + el.getAttribute("name") + '"]'),
        value: tokenVar
      });
      logStep("REC Field: " + tokenVar);
    }
  }, true);

  async function runFast5BackupSignup(prof, cfg) {
    if (!prof || !prof.email || !window.__XM_BOT_ON) return;
    window.__XM_PROFILE = prof;
    syncSlotRegistration();
    try { sessionStorage.setItem("__xm_prof", JSON.stringify(prof)); } catch (e) {}
    if (window.__XM_RUNNING) return;
    window.__XM_RUNNING = true;
    window.__XM_STOP = false;
    window.__XM_USER_TRY = 0;

    const minD = (cfg && cfg.minDelayMs) ? cfg.minDelayMs : 550;
    const maxD = (cfg && cfg.maxDelayMs) ? cfg.maxDelayMs : 1150;
    const wait = (base) => new Promise(r => setTimeout(r, base + Math.floor(Math.random() * Math.max(150, maxD - minD))));

    await wait(400);
    logStep("Fast Engine Running -> " + prof.email);

    try {
      for (let step = 0; step < 160 && !window.__XM_STOP && window.__XM_BOT_ON; step++) {
        applyEqualizerZoom(window.__XM_ZOOM_PCT);
        const url = String(location.href || "").toLowerCase();
        const txt = document.body ? document.body.innerText : "";
        const lowTxt = txt.toLowerCase();

        // Dismiss '?' Keyboard shortcuts popup if ever open
        if (lowTxt.includes("keyboard shortcuts") && lowTxt.includes("shortcut help")) {
          const closeBtn = document.querySelector('[data-testid="app-bar-close"], [aria-label="Close"]');
          if (closeBtn) { humanTap(closeBtn); await wait(300); continue; }
        }

        // Detect Face Captcha / Arkose Human Verification BEFORE code is sent -> Trigger 5x Auto-Reset!
        if (!window.__XM_CAPTCHA_REPORTED && (
            lowTxt.includes("confirm you're a human") ||
            lowTxt.includes("confirm with face") ||
            lowTxt.includes("prove you're human") ||
            lowTxt.includes("solve this puzzle") ||
            (lowTxt.includes("something went wrong") && !lowTxt.includes("verification code"))
        )) {
          window.__XM_CAPTCHA_REPORTED = true;
          logStep("🚨 Face Captcha / Block -> Triggering Auto-Wipe Retry!");
          sendPort({ type: "CAPTCHA_DETECTED" });
          break;
        }

        const els = Array.from(document.querySelectorAll('a, [role="button"], button, span'));
        const nInp = findField5Backup("name");
        const eInp = findField5Backup("email");
        const sels = document.querySelectorAll("select");
        const otpBoxes = getOtpInputs();
        const pInp = findField5Backup("password");
        const uInp = findField5Backup("username");

        // Step 1: Open Signup or Finish at Home
        if (!nInp && !eInp && sels.length < 3 && !otpBoxes.length && !pInp && !uInp &&
            !lowTxt.includes("privacy preferences") && !lowTxt.includes("profile picture") &&
            !lowTxt.includes("passkey") && !lowTxt.includes("interests") &&
            !lowTxt.includes("follow") && !lowTxt.includes("find people")) {
          if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
            const h = scrapeHandle() || cleanUsername(prof.username);
            prof.username = h;
            try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
            logStep("SUCCESS -> @" + h);
            syncSlotRegistration();
            browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: h, profile: prof, manual: false });
            runPostCreationAutoExtensions();
            break;
          }
          const su = document.querySelector('a[href="/i/flow/signup"]')
            || document.querySelector('a[href*="signup"]')
            || document.querySelector('[data-testid="signupButton"]')
            || els.find(e => /^(create account|sign up)$/i.test((e.innerText || "").trim()));
          if (su) {
            humanTap(su);
            logStep("Step 1: Opened Signup");
            await wait(750);
            continue;
          } else if (url.includes("/flow/login") || lowTxt.includes("sign in to x") || lowTxt.includes("email or username")) {
            location.replace("https://x.com/i/flow/signup");
            await wait(950);
            continue;
          }
        }

        // Step 2A: Switch Phone -> Email
        const emTog = els.find(e => /use email instead/i.test((e.innerText || "").trim()));
        if (emTog) {
          humanTap(emTog);
          logStep("Step 2: Switched to Email");
          await wait(350);
        }

        // Step 2B: Fill Name & Email
        if (nInp && !nInp.value && prof.name) {
          setReactInput(nInp, prof.name);
          logStep("Step 2: Name -> " + prof.name);
          await wait(220);
        }
        if (eInp && !eInp.value && prof.email) {
          setReactInput(eInp, prof.email);
          logStep("Step 2: Email -> " + prof.email);
          await wait(220);
        }

        // Step 2C: Fill DOB Dropdowns
        if (sels.length >= 3) {
          let dobOk = false;
          if (prof.m && (!sels[0].value || sels[0].selectedIndex <= 0)) dobOk = setReactSelect(sels[0], prof.m) || dobOk;
          if (prof.d && (!sels[1].value || sels[1].selectedIndex <= 0)) dobOk = setReactSelect(sels[1], prof.d) || dobOk;
          if (prof.y && (!sels[2].value || sels[2].selectedIndex <= 0 || sels[2].value === "2026")) dobOk = setReactSelect(sels[2], prof.y) || dobOk;
          if (dobOk) {
            logStep("Step 2: DOB -> " + prof.m + "/" + prof.d + "/" + prof.y);
            await wait(300);
          }
        }

        // Step 3: OTP Wait
        if (otpBoxes.length > 0) {
          const code = otpBoxes.map(b => (b.value || "").trim()).join("");
          if (code.length < 6 || window.__XM_BAD_OTP === code) {
            await wait(700);
            continue;
          }
        }

        // Step 4: Password
        if (pInp && !pInp.value && prof.password) {
          setReactInput(pInp, prof.password);
          logStep("Step 4: Password Set");
          await wait(250);
        }

        // Step 5: Exact Clean Username Lock + Digit Retry ONLY if taken
        if (uInp) {
          const taken = lowTxt.includes("taken") || lowTxt.includes("unavailable") || lowTxt.includes("already") || lowTxt.includes("try another");
          const curU = cleanUsername(uInp.value);
          if (!curU || curU.length < 4) {
            const exactU = cleanUsername(prof.username);
            setReactInput(uInp, exactU);
            prof.username = exactU;
            syncSlotRegistration();
            sendPort({ type: "USERNAME_LOCKED", username: exactU });
            logStep("Step 5: Exact Username -> @" + exactU);
            await wait(300);
          } else if (taken) {
            window.__XM_USER_TRY++;
            const stem = cleanUsername(prof.username).replace(/[0-9]+/g, "").slice(0, 9) || "xuser";
            const nextU = (stem + String(1000 + Math.floor(Math.random() * 899999))).slice(0, 15);
            prof.username = nextU;
            setReactInput(uInp, nextU);
            syncSlotRegistration();
            sendPort({ type: "USERNAME_LOCKED", username: nextU });
            logStep("Step 5: Taken -> New @" + nextU);
            await wait(300);
          } else if (curU !== prof.username) {
            prof.username = curU;
            syncSlotRegistration();
            sendPort({ type: "USERNAME_LOCKED", username: curU });
          }
        }

        // Step 6: Privacy Preferences -> Continue
        if (lowTxt.includes("privacy preferences")) {
          const contBtn = els.find(b => !b.disabled && /^continue$/i.test((b.innerText || "").trim()));
          if (contBtn) {
            humanTap(contBtn);
            logStep("Step 6: Privacy Preferences -> Continue");
            await wait(800);
            continue;
          }
        }

        // Step 7: Pick 5 to 10 Random Topics
        if (/pick your interests|choose.*topics|what do you want to see|interests/i.test(txt)) {
          const minT = (window.__XM_RULES && window.__XM_RULES.minTopics) || 5;
          const maxT = (window.__XM_RULES && window.__XM_RULES.maxTopics) || 10;
          const targetTopics = minT + Math.floor(Math.random() * Math.max(1, maxT - minT + 1));
          let pressed = els.filter(b => b.getAttribute("aria-pressed") === "true" || b.getAttribute("aria-checked") === "true").length;
          if (pressed < targetTopics) {
            window.scrollBy(0, 160);
            await new Promise(r => setTimeout(r, 200));
            const chips = Array.from(document.querySelectorAll('[role="button"], button')).filter(b => {
              const tx = (b.innerText || "").trim();
              return tx.length > 2 && tx.length < 30 && !/^(next|skip|back|done|continue|show more)$/i.test(tx) && b.getAttribute("aria-pressed") !== "true";
            });
            for (let c = 0; c < Math.min(targetTopics - pressed, chips.length); c++) {
              humanTap(chips[c]);
              await new Promise(r => setTimeout(r, 150));
            }
            logStep("Step 7: Selected " + targetTopics + " Topics");
            await wait(350);
          }
        }

        // Step 8: Follow Max ~20 Accounts (Stops immediately at 20 OR on Follow Limit!)
        if (/find people|follow.*account|who to follow|suggested/i.test(txt)) {
          const findBtn = els.find(b => /^find people$/i.test((b.innerText || "").trim()));
          if (findBtn) {
            humanTap(findBtn);
            logStep("Step 8: Clicked Find People");
            await wait(750);
            continue;
          }

          const maxF = Math.min(22, (window.__XM_RULES && window.__XM_RULES.followTarget) || 20);
          let followedCount = 0;
          let hitLimit = false;

          for (let scrollRound = 0; scrollRound < 6 && followedCount < maxF && !window.__XM_STOP; scrollRound++) {
            const pageNow = (document.body ? document.body.innerText : "").toLowerCase();
            if (pageNow.includes("unable to follow") || pageNow.includes("follow limit") || pageNow.includes("you are unable to follow more")) {
              hitLimit = true;
              logStep("Step 8: Follow Limit Hit at " + followedCount + " -> Skipping!");
              break;
            }
            const fBtns = Array.from(document.querySelectorAll('[role="button"], button')).filter(
              b => (b.innerText || "").trim() === "Follow"
            );
            for (let f = 0; f < fBtns.length && followedCount < maxF; f++) {
              const chk = (document.body ? document.body.innerText : "").toLowerCase();
              if (chk.includes("unable to follow") || chk.includes("follow limit")) {
                hitLimit = true;
                break;
              }
              humanTap(fBtns[f]);
              followedCount++;
              await new Promise(r => setTimeout(r, 130));
            }
            if (hitLimit || followedCount >= maxF) break;
            window.scrollBy(0, 420);
            await new Promise(r => setTimeout(r, 380));
          }
          logStep("Step 8: Followed " + followedCount + " -> Moving Next");
        }

        // Advance Next / Sign up / Continue / Skip (Includes Profile Pic & Passkey!)
        if (nInp || eInp || sels.length >= 3 || otpBoxes.length || pInp || uInp || /customize|create your account|privacy preferences|profile picture|avatar|passkey|security key|interests|follow|notifications|find people/i.test(txt)) {
          const nxt = document.querySelector('[data-testid="ocfSelectAvatarSkipForNowButton"]')
            || document.querySelector('[data-testid="ocfPasskeySkipButton"]')
            || document.querySelector('[data-testid="ocfEnterTextNextButton"]:not([disabled])')
            || document.querySelector('[data-testid="ocfSettingsListNextButton"]:not([disabled])')
            || document.querySelector('[data-testid="ocfSignupNextLink"]')
            || els.find(b => !b.disabled && b.getAttribute("aria-disabled") !== "true" && /^(next|sign up|continue|skip for now|not now)$/i.test((b.innerText || "").trim()));
          if (nxt) {
            humanTap(nxt);
            logStep("Advance -> " + (nxt.innerText || "Next").trim());
            await wait(800);
            syncSlotRegistration();
            browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeHandle(), profile: prof, manual: false });
            continue;
          }
        }

        // Final Home Check
        if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
          const h = scrapeHandle() || cleanUsername(prof.username);
          prof.username = h;
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
          logStep("DONE -> @" + h);
          syncSlotRegistration();
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: h, profile: prof, manual: false });
          runPostCreationAutoExtensions();
          break;
        }

        await wait(600);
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
        if (typeof msg.slotIdx === "number" && msg.slotIdx >= 0) {
          window.__XM_SLOT = msg.slotIdx;
          try { sessionStorage.setItem("__xm_slot_idx", String(msg.slotIdx)); } catch (e) {}
        }
        if (typeof msg.botOn === "boolean") window.__XM_BOT_ON = msg.botOn;
        if (typeof msg.zoomPct === "number") applyEqualizerZoom(msg.zoomPct);
        if (msg.rules) window.__XM_RULES = msg.rules;
        if (msg.profile) window.__XM_PROFILE = msg.profile;
        if (msg.gologin) applyGoLoginShield(msg.gologin);
        if (Array.isArray(msg.autoScripts)) window.__XM_AUTO_SCRIPTS = msg.autoScripts;
        syncSlotRegistration();

        if (msg.cmd === "SET_ZOOM") {
          applyEqualizerZoom(msg.zoomPct);
        } else if (msg.cmd === "RUN_CUSTOM_SCRIPT" && msg.code) {
          try {
            logStep("📜 Running Custom Script...");
            (new Function(msg.code))();
          } catch (err) {
            logStep("Script Error: " + err.message);
          }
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
          runFast5BackupSignup(msg.profile, msg.cfg);
        } else if (msg.cmd === "STOP_ALL") {
          window.__XM_STOP = true;
          window.__XM_RUNNING = false;
          window.__XM_RECORDING = false;
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
        } else if (msg.cmd === "REQUEST_HARVEST") {
          syncSlotRegistration();
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeHandle(), profile: window.__XM_PROFILE, manual: true });
        } else if (msg.cmd === "REQUEST_DIAG") {
          port.postMessage({ type: "DIAG_REPORT", diag: "URL: " + location.href + "\n" + window.__XM_LOGS.join("\n") });
        }
      });
      port.onDisconnect.addListener(() => setTimeout(connectPort, 800));
    } catch (e) {}
  }
  connectPort();

  try {
    const saved = sessionStorage.getItem("__xm_prof");
    if (saved) runFast5BackupSignup(JSON.parse(saved), null);
  } catch (e) {}

  setInterval(syncSlotRegistration, 1800);
})();
