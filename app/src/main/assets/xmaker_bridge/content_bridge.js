(function() {
  if (window.__XMAKER_FINAL_CORE) return;
  window.__XMAKER_FINAL_CORE = true;
  window.__XM_LOGS = ["[FINAL] Exact @Username + 1-Shot Topics + Silent Keyboard Ready"];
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

  function logStep(m) {
    const t = new Date().toTimeString().split(" ")[0];
    window.__XM_LOGS.push("[" + t + "] " + m);
    if (window.__XM_LOGS.length > 55) window.__XM_LOGS.shift();
  }

  function sendPort(o) {
    try { o.slotIdx = window.__XM_SLOT; if (port) port.postMessage(o); } catch (e) {}
  }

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

  // Strict Keyboard Gate: NEVER allow programmatic focus or keyboard popup until user taps!
  ["pointerdown", "touchstart", "mousedown"].forEach(ev => {
    window.addEventListener(ev, (e) => {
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
      if (!userTouched) return;
      return origFocus.apply(this, arguments);
    };
  } catch (e) {}

  function cleanUsername(raw) {
    return String(raw || "").replace(/^@+/, "").replace(/[\/\\\-–—_]+/g, "").replace(/[^A-Za-z0-9]/g, "").slice(0, 15);
  }

  // Exact Real @Username Extractor (Checks Account Switcher, Profile Link, and UID-matched screen_name!)
  function scrapeExactHandle() {
    try {
      const reserved = /^(home|explore|notifications|messages|settings|compose|search|i|tos|privacy|login|signup|logout)$/i;

      // 1. Account Switcher Button (@exacthandle)
      const sw = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if (sw) {
        const m = sw.innerText.match(/@([A-Za-z0-9_]{3,15})/);
        if (m && !reserved.test(m[1])) return cleanUsername(m[1]);
      }

      // 2. Profile Link in Navigation Bar
      const prof = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (prof) {
        const h = (prof.getAttribute("href") || "").replace(/^\//, "").split("/")[0];
        if (h.length >= 3 && !reserved.test(h)) return cleanUsername(h);
      }

      // 3. Match logged-in numeric UID from document cookies against initial state JSON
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

      // 4. Visible @handle in header/profile card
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
          logStep("🧩 Auto-Extension -> " + (item.name || "Script #" + (i + 1)));
          (new Function(item.code))();
        } catch (e) {
          logStep("Auto-Ext Err: " + e.message);
        }
      }
    }
  }

  // Silent React Input Setter (Does NOT focus/click input -> zero keyboard jump!)
  function setReactInputSilent(el, val) {
    if (!el || val === undefined || val === null) return false;
    const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    const desc = Object.getOwnPropertyDescriptor(proto, "value");
    if (desc && desc.set) desc.set.call(el, val); else el.value = val;
    try { if (el._valueTracker) el._valueTracker.setValue(""); } catch (e) {}
    try { el.dispatchEvent(new InputEvent("input", { bubbles: true, cancelable: true, inputType: "insertText", data: String(val) })); }
    catch (e) { el.dispatchEvent(new Event("input", { bubbles: true })); }
    el.dispatchEvent(new Event("change", { bubbles: true }));
    return true;
  }

  // Strict Field Isolation: Username field is NEVER confused with Email or Name!
  function findFieldStrict(kind) {
    const all = Array.from(document.querySelectorAll("input")).filter(e => {
      const st = window.getComputedStyle(e);
      return st.display !== "none" && st.visibility !== "hidden" && e.type !== "hidden";
    });
    const isUsernameEl = (e) => {
      const nm = (e.name || "").toLowerCase();
      const ac = (e.getAttribute("autocomplete") || "").toLowerCase();
      const lb = (e.getAttribute("aria-label") || e.placeholder || "").toLowerCase();
      return nm === "username" || ac === "username" || (lb.includes("username") && !lb.includes("email"));
    };

    if (kind === "username") {
      return all.find(isUsernameEl) || null;
    }
    if (kind === "name") {
      return all.find(e => !isUsernameEl(e) && (e.name === "name" || e.getAttribute("autocomplete") === "name" || /name/i.test(e.getAttribute("aria-label") || e.placeholder || ""))) || null;
    }
    if (kind === "email") {
      return all.find(e => !isUsernameEl(e) && (e.name === "email" || e.type === "email" || e.name === "username_or_email" || /email/i.test(e.getAttribute("aria-label") || e.placeholder || ""))) || null;
    }
    if (kind === "password") {
      return all.find(e => e.name === "password" || e.type === "password" || /password/i.test(e.getAttribute("aria-label") || e.placeholder || "")) || null;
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
      if (nm.includes("phone") || nm.includes("email") || nm === "name" || nm === "username") return false;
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
      boxes.forEach(b => setReactInputSilent(b, ""));
      logStep("Wrong OTP -> Cleared all boxes");
      sendPort({ type: "OTP_CLEARED" });
    }
  }, 450);

  async function runFastSignupEngine(prof, cfg) {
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

    await wait(350);
    logStep("Engine Active -> " + prof.email);

    try {
      for (let step = 0; step < 160 && !window.__XM_STOP && window.__XM_BOT_ON; step++) {
        applyEqualizerZoom(window.__XM_ZOOM_PCT);
        const url = String(location.href || "").toLowerCase();
        const txt = document.body ? document.body.innerText : "";
        const lowTxt = txt.toLowerCase();

        // Dismiss '?' Keyboard shortcuts popup if ever open
        if (lowTxt.includes("keyboard shortcuts") && lowTxt.includes("shortcut help")) {
          const closeBtn = document.querySelector('[data-testid="app-bar-close"], [aria-label="Close"]');
          if (closeBtn) { humanTap(closeBtn); await wait(250); continue; }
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
        const nInp = findFieldStrict("name");
        const eInp = findFieldStrict("email");
        const sels = document.querySelectorAll("select");
        const otpBoxes = getOtpInputs();
        const pInp = findFieldStrict("password");
        const uInp = findFieldStrict("username");

        // Step 1: Open Signup OR Finish at Home
        if (!nInp && !eInp && sels.length < 3 && !otpBoxes.length && !pInp && !uInp &&
            !lowTxt.includes("privacy preferences") && !lowTxt.includes("profile picture") &&
            !lowTxt.includes("passkey") && !lowTxt.includes("interests") &&
            !lowTxt.includes("follow") && !lowTxt.includes("find people")) {
          if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
            const realH = scrapeExactHandle() || cleanUsername(prof.username);
            prof.username = realH;
            try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
            logStep("SUCCESS -> @" + realH);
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

        // Step 2B: Fill Name & Email (ONLY when not on username step!)
        if (!uInp) {
          if (nInp && !nInp.value && prof.name) {
            setReactInputSilent(nInp, prof.name);
            logStep("Step 2: Name -> " + prof.name);
            await wait(200);
          }
          if (eInp && !eInp.value && prof.email) {
            setReactInputSilent(eInp, prof.email);
            logStep("Step 2: Email -> " + prof.email);
            await wait(200);
          }
        }

        // Step 2C: Fill DOB Dropdowns
        if (sels.length >= 3) {
          let dobOk = false;
          if (prof.m && (!sels[0].value || sels[0].selectedIndex <= 0)) dobOk = setReactSelect(sels[0], prof.m) || dobOk;
          if (prof.d && (!sels[1].value || sels[1].selectedIndex <= 0)) dobOk = setReactSelect(sels[1], prof.d) || dobOk;
          if (prof.y && (!sels[2].value || sels[2].selectedIndex <= 0 || sels[2].value === "2026")) dobOk = setReactSelect(sels[2], prof.y) || dobOk;
          if (dobOk) {
            logStep("Step 2: DOB -> " + prof.m + "/" + prof.d + "/" + prof.y);
            await wait(280);
          }
        }

        // Step 3: OTP Wait
        if (otpBoxes.length > 0) {
          const code = otpBoxes.map(b => (b.value || "").trim()).join("");
          if (code.length < 6 || window.__XM_BAD_OTP === code) {
            await wait(650);
            continue;
          }
        }

        // Step 4: Password
        if (pInp && !pInp.value && prof.password) {
          setReactInputSilent(pInp, prof.password);
          logStep("Step 4: Password Set");
          await wait(220);
        }

        // Step 5: Exact Clean Username Lock (NEVER puts email here; preserves valid X suggestion or exact prof.username!)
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
            logStep("Step 5: Set Username -> @" + exactU);
            await wait(280);
          } else if (taken) {
            window.__XM_USER_TRY++;
            const stem = cleanUsername(prof.username).replace(/[0-9]+/g, "").slice(0, 9) || "xuser";
            const nextU = (stem + String(1000 + Math.floor(Math.random() * 899999))).slice(0, 15);
            prof.username = nextU;
            setReactInputSilent(uInp, nextU);
            syncSlotRegistration();
            sendPort({ type: "USERNAME_LOCKED", username: nextU });
            logStep("Step 5: Taken -> New @" + nextU);
            await wait(280);
          } else {
            // Lock whatever valid clean username is currently in the input box so Vault matches 100%!
            if (prof.username !== curClean) {
              prof.username = curClean;
              syncSlotRegistration();
              sendPort({ type: "USERNAME_LOCKED", username: curClean });
            }
          }
        }

        // Step 6: Privacy Preferences -> Continue
        if (lowTxt.includes("privacy preferences")) {
          const contBtn = els.find(b => !b.disabled && /^continue$/i.test((b.innerText || "").trim()));
          if (contBtn) {
            humanTap(contBtn);
            logStep("Step 6: Privacy Preferences -> Continue");
            await wait(700);
            continue;
          }
        }

        // Step 7: ONE-SHOT 3 to 5 Random Topics Selector (Never unselects, never loops 5-6 times!)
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

            // Shuffle chips once randomly
            for (let k = chips.length - 1; k > 0; k--) {
              const j = Math.floor(Math.random() * (k + 1));
              const tmp = chips[k]; chips[k] = chips[j]; chips[j] = tmp;
            }

            const toPick = Math.min(pickCount, chips.length);
            for (let c = 0; c < toPick; c++) {
              chips[c].setAttribute("data-xm-picked", "1");
              humanTap(chips[c]);
              await new Promise(r => setTimeout(r, 120));
            }
            logStep("Step 7: 1-Shot Picked " + toPick + " Random Topics");
            await wait(250);
          }
        }

        // Step 8: Fast Follow Max ~20 Accounts (Stops immediately at 20 OR on Follow Limit)
        if (/find people|follow.*account|who to follow|suggested/i.test(txt)) {
          const findBtn = els.find(b => /^find people$/i.test((b.innerText || "").trim()));
          if (findBtn) {
            humanTap(findBtn);
            logStep("Step 8: Clicked Find People");
            await wait(700);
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
                await new Promise(r => setTimeout(r, 110));
              }
              if (hitLimit || followedCount >= maxF) break;
              window.scrollBy(0, 400);
              await new Promise(r => setTimeout(r, 320));
            }
            logStep("Step 8: Followed " + followedCount + " -> Advancing");
          }
        }

        // Advance Next / Sign up / Continue / Skip (Includes Profile Pic & Passkey)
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
            await wait(750);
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
          logStep("DONE -> @" + realH);
          syncSlotRegistration();
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: realH, profile: prof, manual: false });
          runPostCreationAutoExtensions();
          break;
        }

        await wait(550);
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
        } else if (msg.cmd === "PLAY_MACRO") {
          runFastSignupEngine(msg.profile, msg.cfg);
        } else if (msg.cmd === "STOP_ALL") {
          window.__XM_STOP = true;
          window.__XM_RUNNING = false;
          try { sessionStorage.removeItem("__xm_prof"); } catch (e) {}
        } else if (msg.cmd === "REQUEST_HARVEST") {
          syncSlotRegistration();
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XM_SLOT, handle: scrapeExactHandle(), profile: window.__XM_PROFILE, manual: true });
        } else if (msg.cmd === "REQUEST_DIAG") {
          port.postMessage({ type: "DIAG_REPORT", diag: "URL: " + location.href + "\n" + window.__XM_LOGS.join("\n") });
        }
      });
      port.onDisconnect.addListener(() => setTimeout(connectPort, 750));
    } catch (e) {}
  }
  connectPort();

  try {
    const saved = sessionStorage.getItem("__xm_prof");
    if (saved) runFastSignupEngine(JSON.parse(saved), null);
  } catch (e) {}

  setInterval(syncSlotRegistration, 1500);
})();
