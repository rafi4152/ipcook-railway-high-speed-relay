(function() {
  if (window.__XBULK_V2_CONTENT) return;
  window.__XBULK_V2_CONTENT = true;
  window.__XBULK_LOGS = ["[BOOT] Gecko Content Engine Active"];
  window.__XBULK_STOP = false;
  window.__XBULK_SLOT_IDX = -1;

  function logStep(m) {
    const t = new Date().toTimeString().split(" ")[0];
    window.__XBULK_LOGS.push("[" + t + "] " + m);
    if (window.__XBULK_LOGS.length > 45) window.__XBULK_LOGS.shift();
  }

  function applyCleanViewportScale(pct) {
    const z = Math.max(25, Math.min(100, pct)) / 100;
    const inv = (100 / z).toFixed(2) + "%";
    let st = document.getElementById("__xbulk_vp_style");
    if (!st) {
      st = document.createElement("style");
      st.id = "__xbulk_vp_style";
      (document.head || document.documentElement).appendChild(st);
    }
    if (z >= 0.99) {
      st.textContent = "html { transform: none !important; width: 100% !important; height: 100% !important; }";
    } else {
      st.textContent = "html { transform: scale(" + z + ") !important; transform-origin: 0 0 !important; width: " + inv + " !important; height: " + inv + " !important; overflow-x: hidden !important; }";
    }
  }

  function applyCoherentHardware(fp) {
    if (!fp) return;
    try {
      Object.defineProperty(navigator, "hardwareConcurrency", { get: () => fp.cores || 8 });
      Object.defineProperty(navigator, "deviceMemory", { get: () => fp.mem || 8 });
      Object.defineProperty(navigator, "webdriver", { get: () => false });
    } catch (e) {}
  }

  function nativeSetInput(el, val) {
    if (!el || val === undefined || val === null) return false;
    el.focus();
    const proto = el.tagName === "TEXTAREA" ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
    const desc = Object.getOwnPropertyDescriptor(proto, "value");
    if (desc && desc.set) desc.set.call(el, val);
    else el.value = val;
    el.dispatchEvent(new Event("input", { bubbles: true }));
    el.dispatchEvent(new Event("change", { bubbles: true }));
    return true;
  }

  function humanClick(el) {
    if (!el) return false;
    try { el.scrollIntoView({ block: "center", behavior: "instant" }); } catch (e) {}
    ["pointerdown", "mousedown", "pointerup", "mouseup", "click"].forEach(ev => {
      el.dispatchEvent(new MouseEvent(ev, { bubbles: true, cancelable: true, view: window }));
    });
    return true;
  }

  function scrapeHandle() {
    try {
      const sw = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if (sw) {
        const m = sw.innerText.match(/@([A-Za-z0-9_]{1,15})/);
        if (m) return m[1];
      }
      const htmlMatch = document.body && document.body.innerHTML.match(/"screen_name":"([A-Za-z0-9_]{1,15})"/);
      if (htmlMatch) return htmlMatch[1];
      const prof = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (prof) {
        const h = prof.getAttribute("href") || "";
        if (h.startsWith("/") && h.length > 1) return h.slice(1);
      }
    } catch (e) {}
    return "";
  }

  async function runFullSignup(prof) {
    if (!prof) return;
    window.__XBULK_STOP = false;
    const fast = prof.fastMode !== false;
    const wait = (ms) => new Promise(r => setTimeout(r, fast ? Math.max(120, ms * 0.4) : ms));
    logStep("Auto-Signup Engine Started -> " + (prof.email || "NoMail"));

    for (let step = 0; step < 50 && !window.__XBULK_STOP; step++) {
      const pageTxt = document.body ? document.body.innerText : "";

      if (location.pathname === "/home" || document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]')) {
        const h = scrapeHandle();
        logStep("Account Active! Handle: @" + h);
        browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XBULK_SLOT_IDX, handle: h, manual: false });
        break;
      }

      const allBtns = Array.from(document.querySelectorAll('[role="button"], button'));
      const createBtn = allBtns.find(b => /create account/i.test(b.innerText));
      if (createBtn && !document.querySelector('input[name="name"]')) {
        humanClick(createBtn);
        logStep("Clicked Create Account");
        await wait(800);
        continue;
      }

      const emailToggle = Array.from(document.querySelectorAll('[role="button"], span')).find(
        el => /use email instead/i.test(el.innerText)
      );
      if (emailToggle) {
        humanClick(emailToggle);
        logStep("Switched to Email Input");
        await wait(450);
      }

      const nameInp = document.querySelector('input[name="name"]');
      const emailInp = document.querySelector('input[name="email"]');
      if (nameInp && !nameInp.value && prof.name) {
        nativeSetInput(nameInp, prof.name);
        logStep("Filled Name: " + prof.name);
        await wait(250);
      }
      if (emailInp && !emailInp.value && prof.email) {
        nativeSetInput(emailInp, prof.email);
        logStep("Filled Email: " + prof.email);
        await wait(250);
      }
      const selects = document.querySelectorAll("select");
      if (selects.length >= 3) {
        if (!selects[0].value && prof.m) nativeSetInput(selects[0], String(prof.m));
        if (!selects[1].value && prof.d) nativeSetInput(selects[1], String(prof.d));
        if (!selects[2].value && prof.y) nativeSetInput(selects[2], String(prof.y));
      }

      const passInp = document.querySelector('input[name="password"], input[type="password"]');
      if (passInp && !passInp.value && prof.password) {
        nativeSetInput(passInp, prof.password);
        logStep("Filled Password");
        await wait(350);
      }

      const userInp = document.querySelector('input[name="username"]');
      if (userInp && prof.username && (!userInp.value || userInp.value.length < 4)) {
        nativeSetInput(userInp, prof.username);
        logStep("Set Username: @" + prof.username);
        await wait(350);
      }

      if (/pick your interests/i.test(pageTxt)) {
        const chips = allBtns.filter(b => {
          const tx = (b.innerText || "").trim();
          return tx.length > 2 && tx.length < 28 && !/^(next|back|skip)$/i.test(tx) && b.getAttribute("aria-pressed") !== "true";
        });
        for (let c = 0; c < Math.min(3, chips.length); c++) {
          humanClick(chips[c]);
          await wait(220);
        }
        logStep("Selected 3 Interests");
      }

      if (/follow 1 or more/i.test(pageTxt)) {
        const followBtn = allBtns.find(b => (b.innerText || "").trim() === "Follow");
        if (followBtn) {
          humanClick(followBtn);
          logStep("Followed 1 Suggested Account");
          await wait(400);
        }
      }

      const otpInp = document.querySelector('input[name="verfication_code"], input[inputmode="numeric"]');
      if (otpInp && (!otpInp.value || otpInp.value.trim().length < 6)) {
        logStep("WAITING FOR 6-DIGIT OTP...");
        await wait(1400);
        continue;
      }

      const nextBtn = Array.from(document.querySelectorAll('[data-testid="ocfEnterTextNextButton"], [data-testid="ocfSettingsListNextButton"], [data-testid="ocfSignupNextLink"], [role="button"], button')).find(
        b => !b.disabled && b.getAttribute("aria-disabled") !== "true" && /^(next|sign up|continue|skip for now)$/i.test((b.innerText || "").trim())
      );
      if (nextBtn) {
        humanClick(nextBtn);
        logStep("Clicked -> " + nextBtn.innerText.trim());
        await wait(950);
        browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XBULK_SLOT_IDX, handle: scrapeHandle(), manual: false });
        continue;
      }

      await wait(900);
    }
  }

  async function runWarmup(cfg) {
    if (!cfg) return;
    window.__XBULK_STOP = false;
    logStep("Warmup Active");
    let liked = 0, followed = 0;
    for (let i = 0; i < 12 && !window.__XBULK_STOP; i++) {
      window.scrollBy(0, 420);
      await new Promise(r => setTimeout(r, 800));
      if (liked < (cfg.likes || 3)) {
        const lk = document.querySelector('[data-testid="like"]');
        if (lk) { humanClick(lk); liked++; logStep("Liked #" + liked); }
      }
      if (followed < (cfg.follows || 2)) {
        const fl = Array.from(document.querySelectorAll('[role="button"]')).find(b => b.innerText.trim() === "Follow");
        if (fl) { humanClick(fl); followed++; logStep("Followed #" + followed); }
      }
      if (liked >= (cfg.likes || 3) && followed >= (cfg.follows || 2)) break;
    }
    logStep("Warmup Done");
  }

  let port = null;
  function connectPort() {
    try {
      port = browser.runtime.connectNative("browser");
      port.onMessage.addListener((msg) => {
        if (!msg || !msg.cmd) return;
        if (typeof msg.slotIdx === "number") {
          window.__XBULK_SLOT_IDX = msg.slotIdx;
          browser.runtime.sendMessage({ action: "REGISTER_SLOT", slotIdx: msg.slotIdx, handle: scrapeHandle() });
        }
        if (msg.fp) applyCoherentHardware(msg.fp);
        if (typeof msg.zoom === "number") applyCleanViewportScale(msg.zoom);

        if (msg.cmd === "INIT_SLOT") {
          applyCleanViewportScale(msg.zoom || 48);
        } else if (msg.cmd === "START_SIGNUP") {
          runFullSignup(msg.profile);
        } else if (msg.cmd === "RUN_WARMUP") {
          runWarmup(msg.cfg);
        } else if (msg.cmd === "SET_ZOOM") {
          applyCleanViewportScale(msg.zoom);
        } else if (msg.cmd === "STOP_ALL") {
          window.__XBULK_STOP = true;
        } else if (msg.cmd === "REQUEST_HARVEST") {
          browser.runtime.sendMessage({ action: "HARVEST_STORE", slotIdx: window.__XBULK_SLOT_IDX, handle: scrapeHandle(), manual: true });
        } else if (msg.cmd === "REQUEST_DIAG") {
          port.postMessage({ type: "DIAG_REPORT", diag: "URL: " + location.href + "\n" + window.__XBULK_LOGS.join("\n") });
        }
      });
      port.onDisconnect.addListener(() => setTimeout(connectPort, 1200));
    } catch (e) {}
  }
  connectPort();

  setInterval(() => {
    const h = scrapeHandle();
    if (h || window.__XBULK_SLOT_IDX >= 0) {
      browser.runtime.sendMessage({ action: "REGISTER_SLOT", slotIdx: window.__XBULK_SLOT_IDX, handle: h });
    }
  }, 2500);
})();
