(function() {
  if (window.__XMAKER_P17_CORE) return;
  window.__XMAKER_P17_CORE = true;
  window.__XM_SLOT = parseInt(sessionStorage.getItem("__xm_slot_idx") || "-1", 10);
  window.__XM_BOT_ON = true;
  window.__XM_STOP = false;
  window.__XM_RUNNING = false;
  window.__XM_PROFILE = null;
  window.__XM_ZOOM_PCT = 88;
  window.__XM_CAPTCHA_REPORTED = false;
  window.__XM_AUTO_EXT_RAN = false;
  window.__XM_TOPICS_DONE = false;
  window.__XM_FOLLOWS_DONE = false;
  window.__XM_GOLOGIN = {
    blockWebRtc: true,
    canvasNoise: false,
    audioNoise: false,
    cores: 8,
    memory: 8,
    cleanWebdriver: true
  };
  window.__XM_RULES = {
    otpErrorKeywords: ["incorrect", "wrong code", "invalid code", "code is invalid", "please try again", "didn't match", "expired"],
    minTopics: 3,
    maxTopics: 5,
    followTarget: 20,
    autoClearWrongOtp: true
  };
  window.__XM_AUTO_SCRIPTS = [];
  window.__XM_BAD_OTP = "";
  window.__XM_USER_TRY = 0;

  let port = null;
  let userTouched = false;

  function sendPort(o) {
    try { o.slotIdx = window.__XM_SLOT; if (port) port.postMessage(o); } catch (e) {}
  }

  function logTrace(level, msg) {
    sendPort({ type: "TRACE_LOG", level: level, msg: msg });
  }

  window.addEventListener("error", (ev) => {
    logTrace("ERR", "JS_ERR: " + (ev.message || "err") + " @" + (ev.lineno || 0));
  });

  function applyGoLoginShield(gl) {
    if (!gl) return;
    window.__XM_GOLOGIN = gl;
    try {
      if (gl.cleanWebdriver) Object.defineProperty(navigator, "webdriver", { get: () => undefined, configurable: true });
      if (gl.cores) Object.defineProperty(navigator, "hardwareConcurrency", { get: () => gl.cores, configurable: true });
      if (gl.memory) Object.defineProperty(navigator, "deviceMemory", { get: () => gl.memory, configurable: true });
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

  window.__XM_VIEW_BANDS = [20, 35, 0, 80, 75, 85, 70, 0, 15, 50];
  window.__XM_KEY_BLOCK_LEVEL = 75;

  function applyCustomView10(bands) {
    try {
      if (Array.isArray(bands) && bands.length >= 10) window.__XM_VIEW_BANDS = bands;
      const b = window.__XM_VIEW_BANDS;
      const scale = Math.max(0.28, Math.min(1.40, 0.50 + (b[0] * 0.004))).toFixed(2);
      const virtW = Math.round(Math.max(360, Math.min(1200, 680 + (b[1] * 2.5))));
      const lockTapZoom = b[3] > 0;
      window.__XM_KEY_BLOCK_LEVEL = b[4];

      let meta = document.querySelector('meta[name="viewport"]');
      if (!meta) {
        meta = document.createElement("meta");
        meta.name = "viewport";
        (document.head || document.documentElement).appendChild(meta);
      }
      const zoomPart = lockTapZoom
        ? (", initial-scale=" + scale + ", minimum-scale=" + scale + ", maximum-scale=" + scale + ", user-scalable=no")
        : (", initial-scale=" + scale + ", user-scalable=yes");
      meta.setAttribute("content", "width=" + virtW + zoomPart);

      let st = document.getElementById("__xm_view_css");
      if (!st && (document.head || document.documentElement)) {
        st = document.createElement("style");
        st.id = "__xm_view_css";
        (document.head || document.documentElement).appendChild(st);
      }
      if (st) {
        const fontPct = Math.max(65, Math.min(150, 100 + Math.round(b[2] * 0.35)));
        const touchRule = b[5] > 0 ? "touch-action: manipulation !important;" : "";
        const panRule = b[6] > 0 ? "overflow-x: hidden !important;" : "";
        const btnScale = Math.max(0.72, Math.min(1.25, 1.0 - (b[8] * 0.0015))).toFixed(2);
        st.textContent = "html, body { -webkit-text-size-adjust: " + fontPct + "% !important; " + touchRule + " " + panRule + " } " +
                         "input, select, textarea { font-size: 16px !important; } " +
                         "[role='button'], button { transform: scale(" + btnScale + "); transform-origin: center; }";
      }
    } catch (e) {}
  }
  applyCustomView10(window.__XM_VIEW_BANDS);
  document.addEventListener("DOMContentLoaded", () => applyCustomView10(window.__XM_VIEW_BANDS));

  // Strict Keyboard Gate: Never pop up Android keyboard until user touches the screen
  ["pointerdown", "touchstart", "mousedown"].forEach(ev => {
    window.addEventListener(ev, () => {
      userTouched = true;
      sendPort({ type: "USER_TAPPED_SLOT" });
    }, { passive: true, capture: true });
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
      if (!userTouched && window.__XM_KEY_BLOCK_LEVEL > 0) return;
      return origFocus.apply(this, arguments);
    };
  } catch (e) {}

  function cleanUsername(raw) {
    return String(raw || "").replace(/^@+/, "").replace(/[\/\\\-–—_]+/g, "").replace(/[^A-Za-z0-9]/g, "").slice(0, 15);
  }

  function scrapeExactHandle() {
    try {
      const reserved = /^(home|explore|notifications|messages|settings|compose|search|i|tos|privacy|login|signup|logout)$/i;
      const sw = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if (sw) {
        const m = sw.innerText.match(/@([A-Za-z0-9_]{3,15})/);
        if (m && !reserved.test(m[1])) return cleanUsername(m[1]);
      }
      const prof = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (prof) {
        const h = (prof.getAttribute("href") || "").replace(/^\//, "").split("/")[0];
        if (h.length >= 3 && !reserved.test(h)) return cleanUsername(h);
      }
      const html = document.body ? document.body.innerHTML : "";
      const uidMatch = document.cookie.match(/twid=u%3D(\d+)|twid="?u=(\d+)/);
      if (uidMatch) {
        const uid = uidMatch[1] || uidMatch[2];
        const re1 = new RegExp('"id_str":"' + uid + '"[^}]{0,300}"screen_name":"([A-Za-z0-9_]{3,15})"');
        const m1 = html.match(re1);
        if (m1 && !reserved.test(m1[1])) return cleanUsername(m1[1]);
        const re2 = new RegExp('"screen_name":"([A-Za-z0-9_]{3,15})"[^}]{0,300}"id_str":"' + uid + '"');
        const m2 = html.match(re2);
        if (m2 && !reserved.test(m2[1])) return cleanUsername(m2[1]);
      }
      const userNameCell = document.querySelector('[data-testid="UserName"]');
      if (userNameCell) {
        const m3 = userNameCell.innerText.match(/@([A-Za-z0-9_]{3,15})/);
        if (m3 && !reserved.test(m3[1])) return cleanUsername(m3[1]);
      }
    } catch (e) {}
    return "";
  }

  function syncSlotRegistration() {
    if (window.__XM_SLOT < 0) return;
    const h = scrapeExactHandle();
    if (h && h.length >= 3) {
      if (window.__XM_PROFILE && window.__XM_PROFILE.username !== h) {
        window.__XM_PROFILE.username = h;
      }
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
          logTrace("EXT", "Auto-Extension -> " + (item.name || "Script #" + (i + 1)));
          (new Function(item.code))();
        } catch (e) {
          logTrace("ERR", "Auto-Ext Err: " + e.message);
        }
      }
    }
  }

  // 5-Layer Silent React Input Setter (Triggers React state WITHOUT opening Android keyboard!)
  function setReactInputSilent(el, val) {
    if (!el || val === undefined || val === null) return false;
    const targetVal = String(val);
    // Layer 1: Synthetic FocusEvent (triggers React onFocus without OS keyboard)
    try { el.dispatchEvent(new FocusEvent("focus", { bubbles: true })); } catch (e) {}
    // Layer 2: Native Prototype Value Setter
    const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    const desc = Object.getOwnPropertyDescriptor(proto, "value");
    if (desc && desc.set) desc.set.call(el, targetVal);
    else el.value = targetVal;
    // Layer 3: Reset React _valueTracker
    try { if (el._valueTracker) el._valueTracker.setValue(""); } catch (e) {}
    // Layer 4: InputEvent + Event('input')
    try { el.dispatchEvent(new InputEvent("input", { bubbles: true, cancelable: true, inputType: "insertText", data: targetVal })); }
    catch (e) { el.dispatchEvent(new Event("input", { bubbles: true })); }
    // Layer 5: Change + Blur events
    el.dispatchEvent(new Event("change", { bubbles: true }));
    try { el.dispatchEvent(new FocusEvent("blur", { bubbles: true })); } catch (e) {}
    return el.value === targetVal;
  }

  // 5-Layer Multi-Strategy Field Finder (Fixes "Full name" on Set up your account!)
  function findField5Layer(kind) {
    const visibleInputs = Array.from(document.querySelectorAll("input")).filter(e => {
      const st = window.getComputedStyle(e);
      return st.display !== "none" && st.visibility !== "hidden" && e.type !== "hidden" && !e.disabled;
    });

    const getMetaText = (e) => {
      const nm = (e.name || "").toLowerCase();
      const ac = (e.getAttribute("autocomplete") || "").toLowerCase();
      const lb = (e.getAttribute("aria-label") || "").toLowerCase();
      const ph = (e.placeholder || "").toLowerCase();
      const box = e.closest("label, div");
      const boxTxt = box ? (box.innerText || "").toLowerCase().slice(0, 60) : "";
      return { nm, ac, lb, ph, boxTxt };
    };

    const isUsername = (e) => {
      const m = getMetaText(e);
      return m.nm === "username" || m.ac === "username" || (m.lb.includes("username") && !m.lb.includes("email")) || (m.boxTxt.includes("username") && !m.boxTxt.includes("email") && !m.boxTxt.includes("full name"));
    };

    if (kind === "username") {
      return visibleInputs.find(isUsername) || null;
    }

    if (kind === "name") {
      // Layer 1: Exact name/autocomplete
      let f = visibleInputs.find(e => !isUsername(e) && (e.name === "name" || e.getAttribute("autocomplete") === "name"));
      if (f) return f;
      // Layer 2: Placeholder "Full name" or aria-label containing "name"
      f = visibleInputs.find(e => !isUsername(e) && /full name|^name/i.test((e.placeholder || "") + " " + (e.getAttribute("aria-label") || "")));
      if (f) return f;
      // Layer 3: Surrounding label text contains "Name"
      f = visibleInputs.find(e => {
        if (isUsername(e) || e.type === "email" || e.type === "password") return false;
        const m = getMetaText(e);
        return m.boxTxt.includes("name") && !m.boxTxt.includes("username");
      });
      if (f) return f;
      // Layer 4: On "Set up your account" (Name, Username, Password), first text input before username!
      const uIdx = visibleInputs.findIndex(isUsername);
      if (uIdx > 0 && visibleInputs[0].type === "text") return visibleInputs[0];
      return null;
    }

    if (kind === "email") {
      return visibleInputs.find(e => !isUsername(e) && (
        e.name === "email" || e.type === "email" || e.name === "username_or_email" ||
        /email/i.test((e.getAttribute("aria-label") || "") + " " + (e.placeholder || ""))
      )) || null;
    }

    if (kind === "password") {
      return visibleInputs.find(e => e.name === "password" || e.type === "password" || /password/i.test((e.getAttribute("aria-label") || "") + " " + (e.placeholder || ""))) || null;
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
        if (sel.selectedIndex === i) return false;
        try { sel.dispatchEvent(new FocusEvent("focus", { bubbles: true })); } catch (e) {}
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
      if (nm.includes("phone") || nm.includes("email") || nm === "name" || nm === "username") return false;
      return el.maxLength === 1 || nm.includes("code") || el.inputMode === "numeric";
    });
  }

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
      boxes.forEach(b => setReactInputSilent(b, ""));
      logTrace("OTP", "Wrong OTP cleared automatically");
      sendPort({ type: "OTP_CLEARED" });
    }
  }, 450);

  async function run5xAntiCrashSignupEngine(prof, cfg) {
    if (!prof || !prof.email || !window.__XM_BOT_ON) return;
    window.__XM_PROFILE = prof;
    syncSlotRegistration();
    try { sessionStorage.setItem("__xm_prof", JSON.stringify(prof)); } catch (e) {}
    if (window.__XM_RUNNING) return;
    window.__XM_RUNNING = true;
    window.__XM_STOP = false;
    window.__XM_USER_TRY = 0;

    const minD = (cfg && cfg.minDelayMs) ? cfg.minDelayMs : 450;
    const maxD = (cfg && cfg.maxDelayMs) ? cfg.maxDelayMs : 950;
    const wait = (base) => new Promise(r => setTimeout(r, base + Math.floor(Math.random() * Math.max(120, maxD - minD))));

    await wait(300);
    logTrace("START", "5x Anti-Crash Engine Started | Mail=" + prof.email + " | User=@" + prof.username);

    try {
      for (let step = 0; step < 180 && !window.__XM_STOP && window.__XM_BOT_ON; step++) {
        applyCustomView10(window.__XM_VIEW_BANDS);
        const url = String(location.href || "").toLowerCase();
        const txt = document.body ? document.body.innerText : "";
        const lowTxt = txt.toLowerCase();

        // Dismiss '?' Keyboard shortcuts modal if open
        if (lowTxt.includes("keyboard shortcuts") && lowTxt.includes("shortcut help")) {
          const closeBtn = document.querySelector('[data-testid="app-bar-close"], [aria-label="Close"]');
          if (closeBtn) { humanTap(closeBtn); await wait(220); continue; }
        }

        // Detect Face Captcha OR "Sorry, something is not right" (S2 screenshot bug!) -> 5x Auto-Reset!
        if (!window.__XM_CAPTCHA_REPORTED && (
            lowTxt.includes("confirm you're a human") ||
            lowTxt.includes("confirm with face") ||
            lowTxt.includes("prove you're human") ||
            lowTxt.includes("solve this puzzle") ||
            lowTxt.includes("something is not right") ||
            lowTxt.includes("different method to sign up") ||
            (lowTxt.includes("something went wrong") && !lowTxt.includes("verification code"))
        )) {
          window.__XM_CAPTCHA_REPORTED = true;
          logTrace("BLOCK", "Captcha/Error detected (" + url + ") -> Triggering 5x Auto-Wipe Retry!");
          sendPort({ type: "CAPTCHA_DETECTED" });
          break;
        }

        const els = Array.from(document.querySelectorAll('a, [role="button"], button, span'));
        const nInp = findField5Layer("name");
        const eInp = findField5Layer("email");
        const sels = document.querySelectorAll("select");
        const otpBoxes = getOtpInputs();
        const pInp = findField5Layer("password");
        const uInp = findField5Layer("username");

        // Step 1: Open Signup OR Finish at Home
        if (!nInp && !eInp && sels.length < 3 && !otpBoxes.length && !pInp && !uInp &&
            !lowTxt.includes("privacy preferences") && !lowTxt.includes("profile picture") &&
            !lowTxt.includes("passkey") && !lowTxt.includes("interests") &&
            !lowTxt.includes("follow") && !lowTxt.includes("find people")) {
          if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
            const realH = scrapeExactHandle() || cleanUsername(prof.username);
            prof.username = realH;
            try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
            logTrace("DONE", "Home Reached -> Exact @" + realH + " | Harvesting Token");
            syncSlotRegistration();
            browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: realH, profile: prof, manual: false });
            runPostCreationAutoExtensions();
            break;
          }
          const su = document.querySelector('a[href="/i/flow/signup"]')
            || document.querySelector('a[href*="signup"]')
            || document.querySelector('[data-testid="signupButton"]')
            || els.find(e => /^(create account|sign up)$/i.test((e.innerText || "").trim()));
          if (su) {
            humanTap(su);
            logTrace("STEP1", "Clicked Create Account / Sign Up");
            await wait(650);
            continue;
          } else if (url.includes("/flow/login") || lowTxt.includes("sign in to x") || lowTxt.includes("email or username")) {
            logTrace("STEP1", "Redirecting Login -> /i/flow/signup");
            location.replace("https://x.com/i/flow/signup");
            await wait(850);
            continue;
          }
        }

        // Step 2A: Switch Phone -> Email
        const emTog = els.find(e => /use email instead/i.test((e.innerText || "").trim()));
        if (emTog) {
          humanTap(emTog);
          logTrace("STEP2", "Switched Phone -> Email");
          await wait(300);
        }

        // Step 2B: 5x Rapid Fallback Fill for Name (Works both on initial form AND "Set up your account"!)
        if (nInp && (!nInp.value || nInp.value.trim().length < 2) && prof.name) {
          for (let tryN = 1; tryN <= 5; tryN++) {
            setReactInputSilent(nInp, prof.name);
            if (nInp.value === prof.name) {
              logTrace("STEP2", "Name Filled (try #" + tryN + "): " + prof.name);
              break;
            }
            await new Promise(r => setTimeout(r, 140));
          }
          await wait(180);
        }

        // Step 2C: 5x Rapid Fallback Fill for Email (Only when not on Username screen)
        if (!uInp && eInp && (!eInp.value || !eInp.value.includes("@")) && prof.email) {
          for (let tryE = 1; tryE <= 5; tryE++) {
            setReactInputSilent(eInp, prof.email);
            if (eInp.value === prof.email) {
              logTrace("STEP2", "Email Filled (try #" + tryE + "): " + prof.email);
              break;
            }
            await new Promise(r => setTimeout(r, 140));
          }
          await wait(180);
        }

        // Step 2D: 5x Rapid Fallback Fill for Birthday (Overrides pre-selected today's date Dec 10, 2026!)
        if (sels.length >= 3) {
          const targetMonthName = MONTHS[Math.max(1, Math.min(12, prof.m || 5))];
          const targetDayStr = String(prof.d || 15);
          const targetYearStr = String(prof.y || 1999);
          let dobChanged = false;

          for (let tryD = 1; tryD <= 5; tryD++) {
            const curM = sels[0].options[sels[0].selectedIndex] ? sels[0].options[sels[0].selectedIndex].text.trim() : "";
            const curD = sels[1].options[sels[1].selectedIndex] ? sels[1].options[sels[1].selectedIndex].text.trim() : "";
            const curY = sels[2].options[sels[2].selectedIndex] ? sels[2].options[sels[2].selectedIndex].text.trim() : "";

            if (curM !== targetMonthName) dobChanged = setReactSelect(sels[0], prof.m || 5) || dobChanged;
            if (curD !== targetDayStr) dobChanged = setReactSelect(sels[1], prof.d || 15) || dobChanged;
            if (curY !== targetYearStr) dobChanged = setReactSelect(sels[2], prof.y || 1999) || dobChanged;

            if (curM === targetMonthName && curD === targetDayStr && curY === targetYearStr) break;
            await new Promise(r => setTimeout(r, 150));
          }
          if (dobChanged) {
            logTrace("STEP2", "Birthday Set: " + targetMonthName + " " + targetDayStr + ", " + targetYearStr);
            await wait(250);
          }
        }

        // Step 3: OTP Wait
        if (otpBoxes.length > 0) {
          const code = otpBoxes.map(b => (b.value || "").trim()).join("");
          if (code.length < 6 || window.__XM_BAD_OTP === code) {
            await wait(600);
            continue;
          }
        }

        // Step 4: 5x Rapid Fallback Fill for Password
        if (pInp && !pInp.value && prof.password) {
          for (let tryP = 1; tryP <= 5; tryP++) {
            setReactInputSilent(pInp, prof.password);
            if (pInp.value === prof.password) {
              logTrace("STEP4", "Password Filled (try #" + tryP + ")");
              break;
            }
            await new Promise(r => setTimeout(r, 140));
          }
          await wait(200);
        }

        // Step 5: Exact Clean Username Lock (Never puts email here!)
        if (uInp) {
          const rawVal = (uInp.value || "").trim();
          const hasEmailInBox = rawVal.includes("@");
          const taken = lowTxt.includes("taken") || lowTxt.includes("unavailable") || lowTxt.includes("already") || lowTxt.includes("try another");
          const curClean = cleanUsername(rawVal);

          if (hasEmailInBox || curClean.length < 4) {
            const exactU = cleanUsername(prof.username);
            setReactInputSilent(uInp, exactU);
            prof.username = exactU;
            syncSlotRegistration();
            sendPort({ type: "USERNAME_LOCKED", username: exactU });
            logTrace("STEP5", "Set Username -> @" + exactU);
            await wait(250);
          } else if (taken) {
            window.__XM_USER_TRY++;
            const stem = cleanUsername(prof.username).replace(/[0-9]+/g, "").slice(0, 9) || "xuser";
            const nextU = (stem + String(1000 + Math.floor(Math.random() * 899999))).slice(0, 15);
            prof.username = nextU;
            setReactInputSilent(uInp, nextU);
            syncSlotRegistration();
            sendPort({ type: "USERNAME_LOCKED", username: nextU });
            logTrace("STEP5", "Taken -> Retry Username @" + nextU);
            await wait(250);
          } else if (prof.username !== curClean) {
            prof.username = curClean;
            syncSlotRegistration();
            sendPort({ type: "USERNAME_LOCKED", username: curClean });
          }
        }

        // Step 6: Privacy Preferences -> Continue
        if (lowTxt.includes("privacy preferences")) {
          const contBtn = els.find(b => !b.disabled && /^continue$/i.test((b.innerText || "").trim()));
          if (contBtn) {
            humanTap(contBtn);
            logTrace("STEP6", "Privacy Preferences -> Clicked Continue");
            await wait(650);
            continue;
          }
        }

        // Step 7: ONE-SHOT 3 to 5 Random Topics Selector
        if (/pick your interests|choose.*topics|what do you want to see|interests/i.test(txt)) {
          if (!window.__XM_TOPICS_DONE) {
            window.__XM_TOPICS_DONE = true;
            const minT = Math.max(3, (window.__XM_RULES && window.__XM_RULES.minTopics) || 3);
            const maxT = Math.max(minT, (window.__XM_RULES && window.__XM_RULES.maxTopics) || 5);
            const pickCount = minT + Math.floor(Math.random() * (maxT - minT + 1));

            const chips = Array.from(document.querySelectorAll('[role="button"], button')).filter(b => {
              if (b.getAttribute("data-xm-picked") === "1") return false;
              const tx = (b.innerText || "").trim();
              return tx.length > 2 && tx.length < 28 && !/^(next|skip|back|done|continue|show more)$/i.test(tx);
            });

            for (let k = chips.length - 1; k > 0; k--) {
              const j = Math.floor(Math.random() * (k + 1));
              const tmp = chips[k]; chips[k] = chips[j]; chips[j] = tmp;
            }

            const toPick = Math.min(pickCount, chips.length);
            for (let c = 0; c < toPick; c++) {
              chips[c].setAttribute("data-xm-picked", "1");
              humanTap(chips[c]);
              await new Promise(r => setTimeout(r, 110));
            }
            logTrace("STEP7", "1-Shot Selected " + toPick + " Random Topics");
            await wait(220);
          }
        }

        // Step 8: Fast Follow Max ~20 Accounts (Stops immediately at 20 OR on Follow Limit)
        if (/find people|follow.*account|who to follow|suggested/i.test(txt)) {
          const findBtn = els.find(b => /^find people$/i.test((b.innerText || "").trim()));
          if (findBtn) {
            humanTap(findBtn);
            logTrace("STEP8", "Clicked Find People");
            await wait(650);
            continue;
          }

          if (!window.__XM_FOLLOWS_DONE) {
            window.__XM_FOLLOWS_DONE = true;
            const maxF = Math.min(20, (window.__XM_RULES && window.__XM_RULES.followTarget) || 20);
            let followedCount = 0;
            let hitLimit = false;

            for (let scrollRound = 0; scrollRound < 5 && followedCount < maxF && !window.__XM_STOP; scrollRound++) {
              const pageNow = (document.body ? document.body.innerText : "").toLowerCase();
              if (pageNow.includes("unable to follow") || pageNow.includes("follow limit") || pageNow.includes("you are unable to follow more")) {
                hitLimit = true;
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
                await new Promise(r => setTimeout(r, 100));
              }
              if (hitLimit || followedCount >= maxF) break;
              window.scrollBy(0, 380);
              await new Promise(r => setTimeout(r, 280));
            }
            logTrace("STEP8", "Followed " + followedCount + " accounts (LimitHit=" + hitLimit + ")");
          }
        }

        // Advance Next / Sign up / Continue / Skip
        if (nInp || eInp || sels.length >= 3 || otpBoxes.length || pInp || uInp || /customize|create your account|set up your account|when's your birthday|privacy preferences|profile picture|avatar|passkey|security key|interests|follow|notifications|find people/i.test(txt)) {
          const nxt = document.querySelector('[data-testid="ocfSelectAvatarSkipForNowButton"]')
            || document.querySelector('[data-testid="ocfPasskeySkipButton"]')
            || document.querySelector('[data-testid="ocfEnterTextNextButton"]:not([disabled])')
            || document.querySelector('[data-testid="ocfSettingsListNextButton"]:not([disabled])')
            || document.querySelector('[data-testid="ocfSignupNextLink"]')
            || els.find(b => !b.disabled && b.getAttribute("aria-disabled") !== "true" && /^(next|sign up|continue|skip for now|not now)$/i.test((b.innerText || "").trim()));
          if (nxt) {
            humanTap(nxt);
            logTrace("NEXT", "Clicked -> " + (nxt.innerText || "Next").trim());
            await wait(700);
            syncSlotRegistration();
            browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeExactHandle(), profile: prof, manual: false });
            continue;
          }
        }

        // Final Home Check
        if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
          const realH = scrapeExactHandle() || cleanUsername(prof.username);
          prof.username = realH;
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
          logTrace("DONE", "Account Live -> @" + realH);
          syncSlotRegistration();
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: realH, profile: prof, manual: false });
          runPostCreationAutoExtensions();
          break;
        }

        await wait(500);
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
        if (Array.isArray(msg.viewBands)) applyCustomView10(msg.viewBands);
        if (msg.rules) window.__XM_RULES = msg.rules;
        if (msg.profile) window.__XM_PROFILE = msg.profile;
        if (msg.gologin) applyGoLoginShield(msg.gologin);
        if (Array.isArray(msg.autoScripts)) window.__XM_AUTO_SCRIPTS = msg.autoScripts;
        syncSlotRegistration();

        if (msg.cmd === "SET_ZOOM" || msg.cmd === "SET_VIEW_10") {
          if (Array.isArray(msg.viewBands)) applyCustomView10(msg.viewBands);
        } else if (msg.cmd === "RUN_CUSTOM_SCRIPT" && msg.code) {
          try {
            logTrace("SCRIPT", "Executing Custom Script...");
            (new Function(msg.code))();
          } catch (err) {
            logTrace("ERR", "Script Error: " + err.message);
          }
        } else if (msg.cmd === "PLAY_MACRO") {
          run5xAntiCrashSignupEngine(msg.profile, msg.cfg);
        } else if (msg.cmd === "STOP_ALL") {
          window.__XM_STOP = true;
          window.__XM_RUNNING = false;
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
          logTrace("STOP", "Automation Stopped Manually");
        } else if (msg.cmd === "REQUEST_HARVEST") {
          syncSlotRegistration();
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeExactHandle(), profile: window.__XM_PROFILE, manual: true });
        }
      });
      port.onDisconnect.addListener(() => setTimeout(connectPort, 750));
    } catch (e) {}
  }
  connectPort();

  try {
    const saved = sessionStorage.getItem("__xm_prof");
    if (saved) run5xAntiCrashSignupEngine(JSON.parse(saved), null);
  } catch (e) {}

  setInterval(syncSlotRegistration, 1500);
})();
