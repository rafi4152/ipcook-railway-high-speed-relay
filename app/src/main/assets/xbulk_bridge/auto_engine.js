window.__XGRID_LOGS = window.__XGRID_LOGS || [];
function xgLog(msg) {
  try {
    var ts = new Date().toTimeString().split(' ')[0];
    window.__XGRID_LOGS.push("[" + ts + "] " + msg);
    if (window.__XGRID_LOGS.length > 50) window.__XGRID_LOGS.shift();
  } catch (e) {}
}
if (!window.__XGRID_ERR_HOOKED) {
  window.__XGRID_ERR_HOOKED = true;
  window.addEventListener('error', function(ev) {
    xgLog("JS_ERR: " + (ev.message || "err") + " @" + (ev.lineno || 0));
  });
}

(function() {
  try {
    var cfg = window.__XGRID_FP || { cores: 8, mem: 8, gpu: "Mali-G52 MC2", ua: navigator.userAgent };
    var gpuStr = String(cfg.gpu || "Mali-G52 MC2");
    var isAdreno = gpuStr.toLowerCase().indexOf("adreno") !== -1;
    var vendorStr = isAdreno ? "Qualcomm" : "ARM";

    var uaStr = String(cfg.ua || navigator.userAgent || "");
    var mMatch = uaStr.match(/Android\s+([0-9]+);\s+([^;)]+)\s+Build\//);
    var andVer = mMatch ? mMatch[1] : "14";
    var devModel = mMatch ? mMatch[2].trim() : "SM-A556E";
    var cMatch = uaStr.match(/Chrome\/([0-9]+)\./);
    var chrMajor = cMatch ? cMatch[1] : "131";

    Object.defineProperty(navigator, 'webdriver', { get: function() { return undefined; } });
    Object.defineProperty(navigator, 'hardwareConcurrency', { get: function() { return cfg.cores || 8; } });
    Object.defineProperty(navigator, 'deviceMemory', { get: function() { return cfg.mem || 8; } });
    Object.defineProperty(navigator, 'platform', { get: function() { return 'Linux armv8l'; } });
    Object.defineProperty(navigator, 'maxTouchPoints', { get: function() { return 5; } });
    Object.defineProperty(navigator, 'languages', { get: function() { return ['en-US', 'en']; } });

    if (!window.chrome) {
      window.chrome = { runtime: {}, loadTimes: function(){}, csi: function(){}, app: { isInstalled: false } };
    }

    var hookWebGL = function(proto) {
      if (!proto || !proto.getParameter) return;
      var orig = proto.getParameter;
      proto.getParameter = function(p) {
        if (p === 37445) return vendorStr;
        if (p === 37446) return gpuStr;
        return orig.apply(this, arguments);
      };
    };
    if (window.WebGLRenderingContext) hookWebGL(WebGLRenderingContext.prototype);
    if (window.WebGL2RenderingContext) hookWebGL(WebGL2RenderingContext.prototype);

    var fakeBrands = [
      { brand: "Chromium", version: chrMajor },
      { brand: "Google Chrome", version: chrMajor },
      { brand: "Not_A Brand", version: "24" }
    ];
    var fakeUAData = {
      brands: fakeBrands,
      mobile: true,
      platform: "Android",
      getHighEntropyValues: function() {
        return Promise.resolve({
          brands: fakeBrands,
          mobile: true,
          platform: "Android",
          platformVersion: andVer + ".0.0",
          architecture: "arm",
          bitness: "64",
          model: devModel,
          uaFullVersion: chrMajor + ".0.0.0"
        });
      },
      toJSON: function() { return { brands: fakeBrands, mobile: true, platform: "Android" }; }
    };
    try {
      Object.defineProperty(navigator, 'userAgentData', { get: function() { return fakeUAData; } });
    } catch (e) {}

    if (window.RTCPeerConnection) {
      var OrigRTC = window.RTCPeerConnection;
      window.RTCPeerConnection = function(c, k) {
        if (c && c.iceServers) c.iceServers = [];
        return new OrigRTC(c, k);
      };
      window.RTCPeerConnection.prototype = OrigRTC.prototype;
    }
  } catch (e) {}
})();

window.__XGRID_ACTIVE_PCT = 40;
window.__XGRID_SET_ZOOM = function(pct) {
  try {
    window.__XGRID_ACTIVE_PCT = pct || 40;
    var virtW = Math.round(18200.0 / window.__XGRID_ACTIVE_PCT);
    var meta = document.querySelector('meta[name="viewport"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'viewport';
      (document.head || document.documentElement).appendChild(meta);
    }
    meta.setAttribute('content', 'width=' + virtW + ', user-scalable=no');
  } catch (e) {}
};

function xgHud(msg) {
  try {
    var h = document.getElementById('xg-hud');
    if (!h && document.body) {
      h = document.createElement('div');
      h.id = 'xg-hud';
      h.style.cssText = 'position:fixed;bottom:2px;left:2px;right:2px;background:rgba(0,255,157,0.92);color:#000;font-size:11px;font-weight:bold;padding:2px 5px;z-index:999999;border-radius:4px;text-align:center;pointer-events:none;';
      document.body.appendChild(h);
    }
    if (h) h.textContent = '🤖 ' + msg;
    if (window.__XGRID_LAST_HUD !== msg) {
      window.__XGRID_LAST_HUD = msg;
      xgLog(msg);
    }
  } catch (e) {}
}

function xgIsVisible(el) {
  if (!el) return false;
  var r = el.getBoundingClientRect();
  var st = window.getComputedStyle(el);
  if (st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity) < 0.05) return false;
  return r.width > 3 && r.height > 3;
}

// 10-Layer Backup Click System (Fires 10 different click/pointer/touch/keyboard strategies)
function xgNuclearClick(el) {
  if (!el) return false;
  var target = el.closest('button, a, [role="button"], [role="link"], [role="option"], li') || el;
  if (target.disabled || target.getAttribute('aria-disabled') === 'true') return false;

  var r = target.getBoundingClientRect();
  var cx = r.left + (r.width / 2.0);
  var cy = r.top + (r.height / 2.0);
  var isInp = (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT');

  // Backup 1: Android Hardware MotionEvent Tap
  if (!isInp && window.XGridBridge && window.XGridBridge.nativeTap && cx > 2 && cy > 2 && cy < window.innerHeight) {
    try { window.XGridBridge.nativeTap(cx, cy); } catch (e) {}
  }
  // Backup 2-5: Pointer & Mouse Event Chain
  try {
    ['pointerover', 'pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function(ev) {
      target.dispatchEvent(new MouseEvent(ev, { bubbles: true, cancelable: true, view: window, clientX: cx, clientY: cy, buttons: 1 }));
    });
  } catch (e) {}
  // Backup 6: Direct DOM .click()
  try { target.click(); } catch (e) {}
  // Backup 7: Inner span click fallback
  try {
    var innerSpan = target.querySelector('span');
    if (innerSpan) innerSpan.click();
  } catch (e) {}
  // Backup 8: Enter key dispatch if non-input button
  if (!isInp) {
    try { target.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true })); } catch (e) {}
  }
  return true;
}

// 10-Backup Button Finder & Clicker
function xgBackupClickAction(testIds, labels) {
  // Strategy 1-3: Explicit data-testid selectors
  if (testIds) {
    for (var i = 0; i < testIds.length; i++) {
      var el = document.querySelector(testIds[i]);
      if (xgIsVisible(el) && xgNuclearClick(el)) return true;
    }
  }
  // Strategy 4-7: Exact text match across button, div[role=button], a, span
  if (labels) {
    var nodes = document.querySelectorAll('button, div[role="button"], a[role="button"], span');
    for (var j = 0; j < nodes.length; j++) {
      var n = nodes[j];
      if (!xgIsVisible(n)) continue;
      var txt = (n.innerText || n.textContent || "").trim().toLowerCase();
      if (!txt || txt.length > 28) continue;
      if (txt.indexOf("apple") !== -1 || txt.indexOf("google") !== -1 || txt.indexOf("phone") !== -1) continue;
      for (var k = 0; k < labels.length; k++) {
        if (txt === labels[k] && xgNuclearClick(n)) return true;
      }
    }
  }
  // Strategy 8-10: Any enabled submit/primary button on form
  var submitBtn = document.querySelector('button[type="submit"]:not([disabled])');
  if (xgIsVisible(submitBtn) && xgNuclearClick(submitBtn)) return true;
  return false;
}

// 10-Backup Input/Select Value Injector
function xgNuclearFill(el, val) {
  if (!el || val === undefined || val === null) return false;
  var last = el.value;
  // Backup 1: Native Prototype Descriptor Setter
  try {
    var proto = (el.tagName === 'SELECT') ? window.HTMLSelectElement.prototype : window.HTMLInputElement.prototype;
    var desc = Object.getOwnPropertyDescriptor(proto, 'value');
    if (desc && desc.set) desc.set.call(el, val);
    else el.value = val;
  } catch (e) { el.value = val; }

  // Backup 2: React _valueTracker reset
  try { if (el._valueTracker) el._valueTracker.setValue(last); } catch (e) {}

  // Backup 3-7: Full React Event Chain
  try {
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
    el.dispatchEvent(new InputEvent('input', { bubbles: true, data: String(val), inputType: 'insertText' }));
    el.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, key: 'a' }));
    el.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'a' }));
  } catch (e) {}
  return true;
}

// 10-Backup DOB Handler (Fixes X defaulting to today's date: December 6, 2026!)
var MONTHS_LIST = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];

function xgHandleDob10Backups(p) {
  var sels = document.querySelectorAll('select');
  if (sels.length >= 3) {
    var changed = false;

    // 1. Check Year first (sels[2]): If current text is "Year", "2026", "2025" or > 2006 -> Force 1996..2006!
    var curYearTxt = (sels[2].options[sels[2].selectedIndex] ? sels[2].options[sels[2].selectedIndex].text : "").trim();
    var curYearNum = parseInt(curYearTxt, 10);
    if (!curYearNum || curYearNum > 2006 || curYearNum < 1985) {
      var targetYr = String(p.y || (1996 + Math.floor(Math.random() * 11)));
      var pickedIdx = -1;
      for (var i = 0; i < sels[2].options.length; i++) {
        var optT = (sels[2].options[i].text || sels[2].options[i].value || "").trim();
        if (optT === targetYr) { pickedIdx = i; break; }
      }
      if (pickedIdx <= 0) {
        for (var j = 0; j < sels[2].options.length; j++) {
          var yVal = parseInt((sels[2].options[j].text || "").trim(), 10);
          if (yVal >= 1996 && yVal <= 2006) { pickedIdx = j; break; }
        }
      }
      if (pickedIdx > 0) {
        sels[2].selectedIndex = pickedIdx;
        sels[2].options[pickedIdx].selected = true;
        xgNuclearFill(sels[2], sels[2].options[pickedIdx].value);
        changed = true;
      }
    }

    // 2. Check Month (sels[0]): If "Month" or "December" (default today), switch to user's assigned month (1..11)
    var curMonthTxt = (sels[0].options[sels[0].selectedIndex] ? sels[0].options[sels[0].selectedIndex].text : "").trim();
    if (curMonthTxt === "Month" || curMonthTxt === "December" || sels[0].selectedIndex <= 0) {
      var targetM = MONTHS_LIST[Math.max(0, Math.min(10, (p.m || 5) - 1))];
      for (var m = 0; m < sels[0].options.length; m++) {
        var mTxt = (sels[0].options[m].text || "").trim();
        if (mTxt === targetM || mTxt.indexOf(targetM) !== -1) {
          sels[0].selectedIndex = m;
          sels[0].options[m].selected = true;
          xgNuclearFill(sels[0], sels[0].options[m].value);
          changed = true;
          break;
        }
      }
    }

    // 3. Check Day (sels[1]): If "Day" or "6" (default today), switch to user's assigned day (1..28, not 6)
    var curDayTxt = (sels[1].options[sels[1].selectedIndex] ? sels[1].options[sels[1].selectedIndex].text : "").trim();
    if (curDayTxt === "Day" || curDayTxt === "6" || sels[1].selectedIndex <= 0) {
      var dVal = (p.d && p.d !== 6) ? p.d : 15;
      var targetD = String(dVal);
      for (var d = 0; d < sels[1].options.length; d++) {
        var dTxt = (sels[1].options[d].text || "").trim();
        if (dTxt === targetD) {
          sels[1].selectedIndex = d;
          sels[1].options[d].selected = true;
          xgNuclearFill(sels[1], sels[1].options[d].value);
          changed = true;
          break;
        }
      }
    }

    if (changed) {
      xgHud("DOB Set: " + p.m + "/" + p.d + "/" + p.y);
      return true;
    }
  }

  // Click Continue / Next after DOB is valid
  xgHud("DOB Valid -> Clicking Continue...");
  return xgBackupClickAction(['[data-testid="ocfEnterTextNextButton"]', '[data-testid="ocfSignupReviewNextButton"]'], ["continue", "next", "sign up"]);
}

// Helper to read 6-box OR single-box OTP accurately
function xgReadOtpCode() {
  var single = document.querySelector('input[name="verfication_code"], input[inputmode="numeric"]');
  if (single && xgIsVisible(single) && single.value && single.value.trim().length > 0) {
    return single.value.replace(/\s+/g, "");
  }
  // Check 6 individual single-character boxes on #/s/verify_code
  var boxes = [];
  document.querySelectorAll('input[type="text"], input[type="tel"], input:not([type])').forEach(function(inp) {
    if (xgIsVisible(inp) && inp.name !== "username_or_email" && inp.name !== "name" && inp.name !== "username") {
      boxes.push(inp);
    }
  });
  if (boxes.length >= 6) {
    var combined = "";
    for (var i = 0; i < 6; i++) {
      combined += (boxes[i].value || "").trim();
    }
    return combined;
  }
  if (boxes.length === 1) {
    return (boxes[0].value || "").replace(/\s+/g, "");
  }
  return "";
}

window.__XGRID_GET_DIAG = function() {
  try {
    var p = window.__XGRID_PROFILE || {};
    var inputs = [];
    document.querySelectorAll('input, select').forEach(function(el) {
      var valInfo = (el.tagName === 'SELECT') ? (el.options[el.selectedIndex] ? el.options[el.selectedIndex].text : "") : (el.value || "");
      inputs.push(el.tagName.toLowerCase() + "[" + (el.name || el.type || 'x') + "]=" + valInfo);
    });
    return "URL: " + location.href + "\n" +
           "Email: " + (p.email || "EMPTY") + " | User: " + (p.username || "EMPTY") + "\n" +
           "Fields: " + (inputs.join(" | ") || "NONE") + "\n" +
           "--- RECENT LOGS ---\n" +
           (window.__XGRID_LOGS.slice(-15).join("\n") || "No logs");
  } catch (e) {
    return "Diag Error: " + e.message;
  }
};

window.__XGRID_START_SIGNUP = function(p) {
  if (p) window.__XGRID_PROFILE = p;
  window.__XGRID_EMAIL_CLICKED = false;
  window.__XGRID_SUBMITTED_OTP = "";
  window.__XGRID_USER_TRIES = 0;
  window.__XGRID_LAST_ACTION = 0;
  xgLog("Start Triggered: " + (p ? p.email : "none"));
};

if (window.__XGRID_NUCLEAR_LOOP) clearInterval(window.__XGRID_NUCLEAR_LOOP);
window.__XGRID_USER_TRIES = 0;
window.__XGRID_LAST_ACTION = 0;
var EXTRA_WORDS = ["pro", "sky", "zen", "max", "hub", "ace", "lux", "neo", "vox", "ray", "fox", "dot"];

window.__XGRID_NUCLEAR_LOOP = setInterval(function() {
  if (window.__XGRID_SET_ZOOM) window.__XGRID_SET_ZOOM(window.__XGRID_ACTIVE_PCT || 40);

  var now = Date.now();
  // ~1.8s cycle so every step has time to settle without double-firing
  if (now - window.__XGRID_LAST_ACTION < 1750) return;

  var p = window.__XGRID_PROFILE;
  if (!p || !p.email || p.email.indexOf('@') === -1) {
    xgHud("Ready — Assign Email via Mails");
    return;
  }

  var url = String(location.href || "").toLowerCase();
  var bodyTxt = (document.body && document.body.innerText ? document.body.innerText : "").toLowerCase();

  var entryEmailInp = document.querySelector('input[name="username_or_email"], input[name="email"], input[type="email"]');
  var passInp = document.querySelector('input[name="password"], input[type="password"]');
  var nameInp = document.querySelector('input[name="name"], input[autocomplete="name"]');
  var userInp = document.querySelector('input[name="username"]');
  var sels = document.querySelectorAll('select');

  // STEP 1: Initial Email Entry
  if (xgIsVisible(entryEmailInp) && url.indexOf("verify_code") === -1 && url.indexOf("signup_dob") === -1 && sels.length < 3) {
    var spinner = document.querySelector('[role="progressbar"]');
    if (xgIsVisible(spinner)) {
      xgHud("Step 1: Sending OTP...");
      return;
    }
    if (entryEmailInp.value !== p.email) {
      window.__XGRID_EMAIL_CLICKED = false;
      xgHud("Step 1: Filling " + p.email);
      xgNuclearFill(entryEmailInp, p.email);
      window.__XGRID_LAST_ACTION = now;
    } else if (!window.__XGRID_EMAIL_CLICKED || (now - window.__XGRID_EMAIL_CLICK_TS > 5000)) {
      window.__XGRID_EMAIL_CLICKED = true;
      window.__XGRID_EMAIL_CLICK_TS = now;
      xgHud("Step 1: Clicking Continue (10-Backup)...");
      xgBackupClickAction(['[data-testid="ocfEnterTextNextButton"]'], ["continue", "next"]);
      window.__XGRID_LAST_ACTION = now;
    }
    return;
  }

  // STEP 2: OTP Verification (6 separate boxes OR single input)
  if (url.indexOf("verify_code") !== -1 || bodyTxt.indexOf("security code") !== -1 || bodyTxt.indexOf("verification code") !== -1) {
    var codeVal = xgReadOtpCode();
    var otpErr = bodyTxt.indexOf("incorrect") !== -1 || bodyTxt.indexOf("wrong") !== -1 ||
                 bodyTxt.indexOf("invalid") !== -1 || bodyTxt.indexOf("try again") !== -1 ||
                 bodyTxt.indexOf("expired") !== -1;

    if (codeVal.length < 6) {
      window.__XGRID_SUBMITTED_OTP = "";
      xgHud("Step 2: Type 6-Digit OTP (" + codeVal.length + "/6)...");
      return;
    }

    if (codeVal.length === 6) {
      if (window.__XGRID_SUBMITTED_OTP === codeVal) {
        xgHud(otpErr ? "⚠️ Wrong OTP! Fix code to retry" : "⏳ Verifying OTP...");
        return;
      }
      window.__XGRID_SUBMITTED_OTP = codeVal;
      if (window.XGridBridge && window.XGridBridge.hideKeyboard) window.XGridBridge.hideKeyboard();
      xgHud("OTP 6/6 -> Clicking Continue...");
      xgBackupClickAction(['[data-testid="ocfEnterTextNextButton"]'], ["continue", "next", "verify"]);
      window.__XGRID_LAST_ACTION = now;
    }
    return;
  }

  // STEP 3: Date of Birth Step (sels.length >= 3 OR #/s/signup_dob)
  if (url.indexOf("signup_dob") !== -1 || sels.length >= 3 || bodyTxt.indexOf("when's your birthday") !== -1) {
    xgHandleDob10Backups(p);
    window.__XGRID_LAST_ACTION = now;
    return;
  }

  // STEP 4: Name Step (#/s/signup_name)
  if (url.indexOf("signup_name") !== -1 || (xgIsVisible(nameInp) && !xgIsVisible(passInp) && !xgIsVisible(userInp))) {
    var tName = nameInp || document.querySelector('input[type="text"]');
    if (xgIsVisible(tName)) {
      if (tName.value !== p.name) {
        xgHud("Step 4: Setting Name (" + p.name + ")...");
        xgNuclearFill(tName, p.name);
      } else {
        xgHud("Step 4: Clicking Continue...");
        xgBackupClickAction(['[data-testid="ocfEnterTextNextButton"]'], ["continue", "next"]);
      }
      window.__XGRID_LAST_ACTION = now;
    }
    return;
  }

  // STEP 5: Password Step (#/s/signup_password)
  if (url.indexOf("signup_password") !== -1 || (xgIsVisible(passInp) && !entryEmailInp)) {
    var tPass = passInp || document.querySelector('input[type="password"]');
    if (xgIsVisible(tPass)) {
      if (tPass.value !== p.password) {
        xgHud("Step 5: Setting Password...");
        xgNuclearFill(tPass, p.password);
      } else {
        xgHud("Step 5: Submitting Password...");
        xgBackupClickAction(['[data-testid="LoginForm_Login_Button"]', '[data-testid="ocfEnterTextNextButton"]'], ["continue", "next", "sign up"]);
      }
      window.__XGRID_LAST_ACTION = now;
    }
    return;
  }

  // STEP 6: Username Step (#/s/signup_username) + 15x Word+Digit Retry
  if (url.indexOf("signup_username") !== -1 || xgIsVisible(userInp)) {
    var tUser = userInp || document.querySelector('input[type="text"]');
    if (xgIsVisible(tUser)) {
      var hasErr = bodyTxt.indexOf("taken") !== -1 || bodyTxt.indexOf("unavailable") !== -1 ||
                   bodyTxt.indexOf("invalid") !== -1 || bodyTxt.indexOf("already") !== -1 ||
                   bodyTxt.indexOf("try another") !== -1 || bodyTxt.indexOf("not available") !== -1;

      if (!tUser.value || hasErr || (now - window.__XGRID_LAST_ACTION > 3000 && window.__XGRID_USER_TRIES < 15)) {
        var cand = p.username;
        if (window.__XGRID_USER_TRIES > 0) {
          var rootWord = p.username.replace(/[^a-zA-Z]/g, "").substring(0, 8);
          if (rootWord.length < 3) rootWord = "alex";
          var extraW = EXTRA_WORDS[Math.floor(Math.random() * EXTRA_WORDS.length)];
          var extraNum = Math.floor(10 + Math.random() * 9899);
          cand = (rootWord + extraW + extraNum).substring(0, 15);
          p.username = cand;
        }
        xgHud("Step 6: Setting @" + cand);
        xgNuclearFill(tUser, cand);
        window.__XGRID_USER_TRIES++;
        window.__XGRID_LAST_ACTION = now;
        setTimeout(function() {
          xgBackupClickAction(['[data-testid="ocfEnterTextNextButton"]'], ["continue", "next", "skip for now"]);
        }, 700);
      } else {
        xgBackupClickAction(['[data-testid="ocfEnterTextNextButton"]'], ["continue", "next", "skip for now"]);
        window.__XGRID_LAST_ACTION = now;
      }
    }
    return;
  }

  // STEP 7: Post-Signup Prompts (Topics, Avatar, Bio, Notifications)
  if (bodyTxt.indexOf("what do you want to see") !== -1 || bodyTxt.indexOf("follow 3") !== -1 || bodyTxt.indexOf("choose your interests") !== -1) {
    xgHud("Step 7: Selecting Topics...");
    var chips = document.querySelectorAll('[role="button"], button');
    var tapped = 0;
    for (var c = 0; c < chips.length && tapped < 3; c++) {
      var ct = (chips[c].innerText || "").trim();
      if (ct.length > 2 && ct.length < 22 && ct.toLowerCase() !== "next" && ct.toLowerCase() !== "continue" && ct.toLowerCase() !== "skip for now") {
        if (xgNuclearClick(chips[c])) tapped++;
      }
    }
    setTimeout(function() { xgBackupClickAction(['[data-testid="ocfSettingsListNextButton"]'], ["next", "continue"]); }, 600);
    window.__XGRID_LAST_ACTION = now;
    return;
  }

  if (bodyTxt.indexOf("customize your experience") !== -1 ||
      bodyTxt.indexOf("pick a profile picture") !== -1 ||
      bodyTxt.indexOf("turn on notifications") !== -1 ||
      bodyTxt.indexOf("describe yourself") !== -1 ||
      bodyTxt.indexOf("which languages") !== -1) {
    xgHud("Step 7: Skipping Prompt...");
    xgBackupClickAction(['[data-testid="ocfSettingsListNextButton"]'], ["skip for now", "not now", "next", "continue"]);
    window.__XGRID_LAST_ACTION = now;
    return;
  }

  if (document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]') || document.querySelector('[data-testid="primaryColumn"]')) {
    xgHud("✅ Account Ready! Auto-Saved U:P:T");
  }
}, 1750);

window.__XGRID_SMART_BACK = function() {
  var backArrow = document.querySelector('[data-testid="app-bar-back"], [aria-label="Back"]');
  if (backArrow && xgIsVisible(backArrow)) {
    xgNuclearClick(backArrow);
    return;
  }
  window.history.back();
};

window.__XGRID_RUN_WARMUP = function(cfg) {
  if (window.__XGRID_WARMUP_TIMER) clearInterval(window.__XGRID_WARMUP_TIMER);
  var dL = 0, dF = 0, dC = 0, dP = 0, ticks = 0;
  xgHud("Warmup Running...");
  window.__XGRID_WARMUP_TIMER = setInterval(function() {
    ticks++;
    var stepPx = 220 + Math.floor(Math.random() * 260);
    window.scrollBy({ top: stepPx, behavior: 'smooth' });
    var scrollers = document.querySelectorAll('div[data-testid="primaryColumn"], main, section');
    for (var s = 0; s < scrollers.length; s++) {
      if (scrollers[s].scrollHeight > scrollers[s].clientHeight) scrollers[s].scrollTop += stepPx;
    }
    if (dL < cfg.likes) {
      var likes = document.querySelectorAll('[data-testid="like"]');
      if (likes.length > 0 && xgNuclearClick(likes[0])) { dL++; xgHud("Liked " + dL + "/" + cfg.likes); }
    }
    if (dF < cfg.follows && ticks % 2 === 0) {
      if (xgBackupClickAction(null, ["follow"])) { dF++; xgHud("Followed " + dF + "/" + cfg.follows); }
    }
    if (dP < cfg.posts && ticks === 3) {
      var comp = document.querySelector('a[href="/compose/post"], a[data-testid="SideNav_NewTweet_Button"]');
      if (comp && xgNuclearClick(comp)) {
        dP++;
        setTimeout(function() {
          var box = document.querySelector('[data-testid="tweetTextarea_0"], div[role="textbox"]');
          if (box) {
            box.focus();
            document.execCommand('insertText', false, cfg.postText);
            setTimeout(function() { xgBackupClickAction(['[data-testid="tweetButton"]'], ["post"]); }, 700);
          }
        }, 1100);
      }
    }
    if (dC < cfg.comments && ticks === 6) {
      var reps = document.querySelectorAll('[data-testid="reply"]');
      if (reps.length > 0 && xgNuclearClick(reps[0])) {
        dC++;
        setTimeout(function() {
          var box = document.querySelector('[data-testid="tweetTextarea_0"], div[role="textbox"]');
          if (box) {
            box.focus();
            document.execCommand('insertText', false, cfg.replyText);
            setTimeout(function() { xgBackupClickAction(['[data-testid="tweetButton"]'], ["reply"]); }, 700);
          }
        }, 1100);
      }
    }
    if (ticks >= 15) { clearInterval(window.__XGRID_WARMUP_TIMER); xgHud("✅ Warmup Done!"); }
  }, 2400 + Math.floor(Math.random() * 900));
};

window.__XGRID_STOP_ALL = function() {
  if (window.__XGRID_NUCLEAR_LOOP) clearInterval(window.__XGRID_NUCLEAR_LOOP);
  if (window.__XGRID_WARMUP_TIMER) clearInterval(window.__XGRID_WARMUP_TIMER);
};

window.__XGRID_SCRAPE_HANDLE = function() {
  var h = "";
  try {
    var sw = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
    if (sw) {
      var m = sw.innerText.match(/@([A-Za-z0-9_]{1,15})/);
      if (m) h = m[1];
    }
    if (!h) {
      var links = document.querySelectorAll('a[role="link"][href^="/"]');
      for (var i = 0; i < links.length; i++) {
        var href = links[i].getAttribute('href');
        if (href && /^\/[A-Za-z0-9_]{3,15}$/.test(href) && !['/home','/explore','/notifications','/messages','/settings','/compose'].includes(href)) {
          h = href.substring(1);
          break;
        }
      }
    }
    if (!h && window.__XGRID_PROFILE && window.__XGRID_PROFILE.username) h = window.__XGRID_PROFILE.username;
  } catch (e) {}
  return h;
};

window.__XGRID_WIPE_STORAGE = function() {
  try { localStorage.clear(); } catch(e) {}
  try { sessionStorage.clear(); } catch(e) {}
};

window.__XGRID_SET_ZOOM(40);

// === X BULK v1 // GOPAL BHAR TURBO GECKO AUTOMATION LAYER ===
(function() {
  if (window.__XBULK_V1_READY) return;
  window.__XBULK_V1_READY = true;
  window.__XBULK_LOGS = ["[INIT] Gecko Engine Hooked"];
  window.__XBULK_STOP = false;

  function logStep(msg) {
    const t = new Date().toTimeString().split(" ")[0];
    window.__XBULK_LOGS.push("[" + t + "] " + msg);
    if (window.__XBULK_LOGS.length > 40) window.__XBULK_LOGS.shift();
  }

  function nativeSetInput(el, val) {
    if (!el || val === undefined || val === null) return false;
    el.focus();
    const proto = el.tagName === "TEXTAREA" ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
    const setter = Object.getOwnPropertyDescriptor(proto, "value").set;
    if (setter) setter.call(el, val);
    else el.value = val;
    el.dispatchEvent(new Event("input", { bubbles: true }));
    el.dispatchEvent(new Event("change", { bubbles: true }));
    return true;
  }

  function humanClick(el) {
    if (!el) return false;
    el.scrollIntoView({ block: "center", behavior: "instant" });
    ["pointerdown", "mousedown", "pointerup", "mouseup", "click"].forEach(ev => {
      el.dispatchEvent(new MouseEvent(ev, { bubbles: true, cancelable: true, view: window }));
    });
    return true;
  }

  window.__XGRID_SET_ZOOM = function(pct) {
    const z = Math.max(20, Math.min(100, pct)) / 100;
    document.documentElement.style.zoom = z;
    logStep("Zoom set to " + pct + "%");
  };

  window.__XGRID_STOP_ALL = function() {
    window.__XBULK_STOP = true;
    logStep("Bot Paused by User");
  };

  window.__XGRID_SCRAPE_HANDLE = function() {
    try {
      const sw = document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if (sw) {
        const m = sw.innerText.match(/@([A-Za-z0-9_]{1,15})/);
        if (m) return m[1];
      }
      const htmlMatch = document.body.innerHTML.match(/"screen_name":"([A-Za-z0-9_]{1,15})"/);
      if (htmlMatch) return htmlMatch[1];
      const prof = document.querySelector('a[data-testid="AppTabBar_Profile_Link"]');
      if (prof) {
        const h = prof.getAttribute("href") || "";
        if (h.startsWith("/") && h.length > 1) return h.slice(1);
      }
    } catch (e) {}
    return "";
  };

  window.__XGRID_GET_DIAG = function() {
    return "URL: " + location.href + "\n" + window.__XBULK_LOGS.join("\n");
  };

  window.__XGRID_START_SIGNUP = async function(prof) {
    if (!prof) return;
    window.__XBULK_STOP = false;
    const fast = prof.fastMode !== false;
    const wait = (ms) => new Promise(r => setTimeout(r, fast ? Math.max(120, ms * 0.45) : ms));
    logStep("Signup Engine Started -> " + (prof.email || "NoMail"));

    for (let step = 0; step < 35 && !window.__XBULK_STOP; step++) {
      // 1. Click "Create account" button on landing
      const btns = Array.from(document.querySelectorAll('[role="button"], button'));
      const createBtn = btns.find(b => /create account|সাইন আপ|অ্যাকাউন্ট তৈরি/i.test(b.innerText));
      if (createBtn && !document.querySelector('input[name="name"]')) {
        humanClick(createBtn);
        logStep("Clicked Create Account");
        await wait(900);
        continue;
      }

      // 2. Switch phone to email if "Use email instead" exists
      const emailToggle = Array.from(document.querySelectorAll('[role="button"], span')).find(
        el => /use email instead|ইমেল ব্যবহার করুন/i.test(el.innerText)
      );
      if (emailToggle) {
        humanClick(emailToggle);
        logStep("Switched to Email Mode");
        await wait(500);
      }

      // 3. Fill Name, Email & DOB
      const nameInp = document.querySelector('input[name="name"]');
      const emailInp = document.querySelector('input[name="email"]');
      if (nameInp && !nameInp.value && prof.name) {
        nativeSetInput(nameInp, prof.name);
        logStep("Filled Name: " + prof.name);
        await wait(300);
      }
      if (emailInp && !emailInp.value && prof.email) {
        nativeSetInput(emailInp, prof.email);
        logStep("Filled Email: " + prof.email);
        await wait(300);
      }

      const selects = document.querySelectorAll("select");
      if (selects.length >= 3) {
        if (!selects[0].value && prof.m) nativeSetInput(selects[0], String(prof.m));
        if (!selects[1].value && prof.d) nativeSetInput(selects[1], String(prof.d));
        if (!selects[2].value && prof.y) nativeSetInput(selects[2], String(prof.y));
        logStep("Set DOB: " + prof.m + "/" + prof.d + "/" + prof.y);
      }

      // 4. Fill Password if on password step
      const passInp = document.querySelector('input[name="password"], input[type="password"]');
      if (passInp && !passInp.value && prof.password) {
        nativeSetInput(passInp, prof.password);
        logStep("Filled Password");
        await wait(400);
      }

      // 5. Fill Username if on username onboarding step
      const userInp = document.querySelector('input[name="username"]');
      if (userInp && prof.username && (!userInp.value || userInp.value.length < 4)) {
        nativeSetInput(userInp, prof.username);
        logStep("Set Username: @" + prof.username);
        await wait(400);
      }

      // 6. Stop & wait if OTP verification input is active and empty
      const otpInp = document.querySelector('input[name="verfication_code"], input[inputmode="numeric"]');
      if (otpInp && !otpInp.value) {
        logStep("WAITING FOR OTP CODE...");
        await wait(1500);
        continue;
      }

      // 7. Click Next / Sign up / Continue / Skip
      const nextBtn = Array.from(document.querySelectorAll('[data-testid="ocfEnterTextNextButton"], [data-testid="ocfSettingsListNextButton"], [data-testid="ocfSignupNextLink"], [role="button"], button')).find(
        b => !b.disabled && b.getAttribute("aria-disabled") !== "true" && /^(next|sign up|continue|skip for now|পরবর্তী|সাইন আপ)$/i.test(b.innerText.trim())
      );
      if (nextBtn) {
        humanClick(nextBtn);
        logStep("Clicked -> " + nextBtn.innerText.trim());
        await wait(1100);
        continue;
      }

      await wait(1000);
    }
  };

  window.__XGRID_RUN_WARMUP = async function(cfg) {
    if (!cfg) return;
    window.__XBULK_STOP = false;
    logStep("Warmup Started (Likes:" + cfg.likes + " Follows:" + cfg.follows + ")");
    let liked = 0, followed = 0;
    for (let i = 0; i < 15 && !window.__XBULK_STOP; i++) {
      window.scrollBy(0, 450);
      await new Promise(r => setTimeout(r, 900));
      if (liked < (cfg.likes || 3)) {
        const likeBtn = document.querySelector('[data-testid="like"]');
        if (likeBtn) {
          humanClick(likeBtn);
          liked++;
          logStep("Liked Post #" + liked);
        }
      }
      if (followed < (cfg.follows || 2)) {
        const folBtn = Array.from(document.querySelectorAll('[role="button"]')).find(b => b.innerText.trim() === "Follow");
        if (folBtn) {
          humanClick(folBtn);
          followed++;
          logStep("Followed User #" + followed);
        }
      }
      if (liked >= (cfg.likes || 3) && followed >= (cfg.follows || 2)) break;
    }
    logStep("Warmup Completed!");
  };
})();
