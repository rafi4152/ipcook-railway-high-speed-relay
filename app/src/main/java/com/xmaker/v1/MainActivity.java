package com.xmaker.v1;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.StorageController;
import org.mozilla.geckoview.WebExtension;

import java.net.URLDecoder;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int MAX_SLOTS = 8;
    private static final String[][] DJ_THEMES = {
        {"#00FF9D", "#FF007F", "#FFD700", "#00E5FF", "#D500F9"},
        {"#FF3D00", "#FFD600", "#76FF03", "#00B0FF", "#F50057"},
        {"#00E5FF", "#AA00FF", "#FF1744", "#00E676", "#FFEA00"},
        {"#F50057", "#00FF9D", "#3D5AFE", "#FFD700", "#00E5FF"}
    };
    private static final GradientDrawable.Orientation[] DJ_CORNERS = {
        GradientDrawable.Orientation.TL_BR,
        GradientDrawable.Orientation.TR_BL,
        GradientDrawable.Orientation.BR_TL,
        GradientDrawable.Orientation.BL_TR
    };
    private static GeckoRuntime sRuntime;

    private VaultSyncManager vault;
    private Vibrator vibrator;
    private ToneGenerator toneGen;
    private final SecureRandom rng = new SecureRandom();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LinearLayout rootLayout;
    private LinearLayout headerBar;
    private LinearLayout actionStrip;
    private TextView brandBadge;
    private TextView motiveBanner;
    private TextView statusLine;
    private GridLayout gridContainer;
    private Button masterAutoBtn;
    private Button keyLockBtn;

    private final GeckoView[] geckoViews = new GeckoView[MAX_SLOTS];
    private final GeckoSession[] sessions = new GeckoSession[MAX_SLOTS];
    private final WebExtension.Port[] slotPorts = new WebExtension.Port[MAX_SLOTS];
    private WebExtension.Port bgPort;
    private final FrameLayout[] slotCards = new FrameLayout[MAX_SLOTS];
    private final TextView[] slotBadges = new TextView[MAX_SLOTS];
    private final TextView[] slotBotBtns = new TextView[MAX_SLOTS];
    private final List<TextView>[] slotActionBtns = new ArrayList[MAX_SLOTS];
    private final List<TextView> glowingButtons = new ArrayList<>();
    private final List<String> glowingButtonBgs = new ArrayList<>();

    private final String[] slotEmails = new String[MAX_SLOTS];
    private final PersonaHardwareEngine.ProfileSpec[] slotProfiles = new PersonaHardwareEngine.ProfileSpec[MAX_SLOTS];
    private final boolean[] slotSaved = new boolean[MAX_SLOTS];
    private final boolean[] slotBotOn = new boolean[MAX_SLOTS];
    private final int[] slotCaptchaTries = new int[MAX_SLOTS];

    private WebExtension bridgeExt;
    private int activeGrid = 4;
    private int activeSlot = 0;
    private int focusedSlot = -1;
    private int zoomPercent = 88;
    private int slotBtnHeightDp = 28;
    private int minDelayMs = 450;
    private int maxDelayMs = 950;
    private int djSpeedMs = 420;
    private int themeShiftMinutes = 10;
    private int hapticLevel = 90;
    private boolean soundEnabled = true;
    private boolean batteryLite = true;
    private boolean pulseEnabled = true;
    private boolean desktopMode = true;
    private final int[] viewBands = new int[]{20, 35, 0, 80, 75, 85, 70, 0, 15, 50};
    private boolean legacy0000 = false;
    private boolean masterAutoEnabled = true;
    private boolean keyboardLocked = true;
    private boolean isForeground = true;
    private long lastUserTapMs = 0L;
    private String startupUrl = "https://x.com/i/flow/signup";
    private int djStep = 0;
    private int activeThemeIdx = 0;

    private final int[] eqValues = new int[36];

    @SuppressWarnings("unchecked")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        initVibrator();
        try { toneGen = new ToneGenerator(AudioManager.STREAM_SYSTEM, 65); } catch (Exception ignored) {}

        vault = new VaultSyncManager(this);
        LogManager.add("SYS", "BOOT", "X Maker 1.0 Patch 1.7 Initialized (App-Internal Primary Storage)");
        initEqDefaults();
        applyParsedConfig();
        initGeckoRuntime();

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackground(make3dDjBorder("#050811", "#00FF9D", "#FF007F", 2, 0));

        // 1. All-Visible Compact Header Bar (Every button fits cleanly on screen!)
        headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(dp(4), dp(3), dp(4), dp(3));
        headerBar.setBackground(make3dDjBorder("#0B1120", "#00FF9D", "#00E5FF", 2, 1));

        brandBadge = new TextView(this);
        brandBadge.setText("💵X1");
        brandBadge.setTextColor(Color.BLACK);
        brandBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        brandBadge.setTypeface(null, 1);
        brandBadge.setPadding(dp(4), dp(3), dp(4), dp(3));
        brandBadge.setBackground(crispPill("#FFD700", "#FFFFFF", 6));
        brandBadge.setOnClickListener(v -> {
            feedbackTap(true);
            activeThemeIdx = (activeThemeIdx + 1) % DJ_THEMES.length;
            toast("🎨 DJ Theme Shifted!");
        });
        headerBar.addView(brandBadge);

        motiveBanner = new TextView(this);
        motiveBanner.setText(PersonaHardwareEngine.nextMotivation(vault.getXpPoints()));
        motiveBanner.setTextColor(Color.parseColor("#F8FAFC"));
        motiveBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        motiveBanner.setSingleLine(true);
        motiveBanner.setEllipsize(TextUtils.TruncateAt.END);
        motiveBanner.setPadding(dp(4), 0, dp(3), 0);
        motiveBanner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        motiveBanner.setOnClickListener(v -> {
            feedbackTap(true);
            motiveBanner.setText(PersonaHardwareEngine.nextMotivation(vault.getXpPoints()));
        });
        headerBar.addView(motiveBanner);

        // Manual Master Automation Toggle
        masterAutoBtn = slimBtn("🤖ON", "#10B981", Color.BLACK, v -> {
            masterAutoEnabled = !masterAutoEnabled;
            masterAutoBtn.setText(masterAutoEnabled ? "🤖ON" : "⏸OFF");
            String bg = masterAutoEnabled ? "#10B981" : "#475569";
            updateButtonBaseBg(masterAutoBtn, bg);
            masterAutoBtn.setBackground(crispPill(bg, "#FFFFFF", 6));
            masterAutoBtn.setTextColor(masterAutoEnabled ? Color.BLACK : Color.WHITE);
            for (int k = 0; k < MAX_SLOTS; k++) {
                slotBotOn[k] = masterAutoEnabled;
                if (slotBotBtns[k] != null) {
                    slotBotBtns[k].setText(masterAutoEnabled ? "🤖" : "⏸");
                    String sbg = masterAutoEnabled ? "#064E3B" : "#334155";
                    updateButtonBaseBg(slotBotBtns[k], sbg);
                    slotBotBtns[k].setBackground(crispPill(sbg, "#00FF9D", 5));
                }
                if (masterAutoEnabled) playMacroSlot(k, false);
                else sendCmd(k, "STOP_ALL", null);
            }
            LogManager.add("SYS", "USER", "Master Automation -> " + (masterAutoEnabled ? "ON" : "OFF"));
            toast(masterAutoEnabled ? "🤖 Automation ON" : "⏸ Automation OFF (Manual Mode)");
        });
        headerBar.addView(masterAutoBtn);

        keyLockBtn = slimBtn("🔒Key", "#38BDF8", Color.BLACK, v -> {
            keyboardLocked = !keyboardLocked;
            keyLockBtn.setText(keyboardLocked ? "🔒Key" : "⌨️Free");
            String kbg = keyboardLocked ? "#38BDF8" : "#F59E0B";
            updateButtonBaseBg(keyLockBtn, kbg);
            keyLockBtn.setBackground(crispPill(kbg, "#FFFFFF", 6));
            if (keyboardLocked) forceHideKeyboard();
            toast(keyboardLocked ? "🔒 Auto-Keyboard Locked" : "⌨️ Keyboard Unlocked");
        });
        headerBar.addView(keyLockBtn);

        headerBar.addView(slimBtn("🛡️GL", "#C084FC", Color.BLACK, v -> showGoLoginDialog()));
        headerBar.addView(slimBtn("📜Ext", "#0EA5E9", Color.BLACK, v -> showScriptsDialog()));
        headerBar.addView(slimBtn("👁️View", "#FF007F", Color.WHITE, v -> showViewControl10Dialog()));
        headerBar.addView(slimBtn("🎛️EQ", "#00FF9D", Color.BLACK, v -> showEqualizer36Dialog()));
        headerBar.addView(slimBtn("⚙️JSON", "#FFD700", Color.BLACK, v -> showJsonSettingsDialog(0)));
        rootLayout.addView(headerBar);

        // 2. Crisp Action Strip
        actionStrip = new LinearLayout(this);
        actionStrip.setOrientation(LinearLayout.HORIZONTAL);
        actionStrip.setBackgroundColor(Color.parseColor("#0D1526"));
        actionStrip.setPadding(dp(3), dp(2), dp(3), dp(2));

        actionStrip.addView(stripChip("✉️ Mails", "#10B981", Color.BLACK, 1.15f, v -> showMailSheetDialog(0)));
        actionStrip.addView(stripChip("▶️ Play", "#38BDF8", Color.BLACK, 1.0f, v -> assignSerialAndPlayAll()));
        actionStrip.addView(stripChip("📦 U:P:T", "#A855F7", Color.WHITE, 1.0f, v -> copyAll(true)));
        actionStrip.addView(stripChip("📊 Vault", "#EC4899", Color.WHITE, 1.05f, v -> showSheetVaultDialog()));
        actionStrip.addView(stripChip("2G", "#1E293B", Color.WHITE, 0.58f, v -> { focusedSlot = -1; setGrid(2); }));
        actionStrip.addView(stripChip("4G", "#1E293B", Color.WHITE, 0.58f, v -> { focusedSlot = -1; setGrid(4); }));
        actionStrip.addView(stripChip("♻️ Wipe", "#DC2626", Color.WHITE, 0.95f, v -> {
            for (int i = 0; i < activeGrid; i++) {
                slotCaptchaTries[i] = 0;
                wipeSlot(i, false);
            }
            LogManager.add("SYS", "WIPE", "All active grid slots wiped.");
            toast("♻️ All Active Slots Deep-Cleared!");
        }));
        rootLayout.addView(actionStrip);

        // 3. Telemetry Line
        statusLine = new TextView(this);
        statusLine.setTextColor(Color.parseColor("#00FF9D"));
        statusLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        statusLine.setSingleLine(true);
        statusLine.setPadding(dp(6), dp(2), dp(6), dp(2));
        statusLine.setBackgroundColor(Color.parseColor("#080D18"));
        rootLayout.addView(statusLine);

        // 4. 4-Grid Workspace + Professional Logs Button
        FrameLayout center = new FrameLayout(this);
        center.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        gridContainer = new GridLayout(this);
        gridContainer.setBackgroundColor(Color.parseColor("#02040A"));
        center.addView(gridContainer, new FrameLayout.LayoutParams(-1, -1));

        Button btnLog = slimBtn("🐞 Logs", "#DC2626", Color.WHITE, v -> showProLogsDialog("ALL"));
        FrameLayout.LayoutParams logLp = new FrameLayout.LayoutParams(-2, -2);
        logLp.gravity = Gravity.BOTTOM | Gravity.END;
        logLp.setMargins(0, 0, dp(6), dp(6));
        center.addView(btnLog, logLp);

        rootLayout.addView(center);
        setContentView(rootLayout);

        for (int i = 0; i < MAX_SLOTS; i++) {
            slotEmails[i] = "";
            slotProfiles[i] = PersonaHardwareEngine.nextUnique();
            slotBotOn[i] = true;
            slotCaptchaTries[i] = 0;
            slotActionBtns[i] = new ArrayList<>();
            createSlotCard(i);
        }

        assignNextSerialEmails(false);
        setGrid(activeGrid);
        start3dNeonBorderLoop();
        startPeriodicThemeRandomizer();
        startKeyboardGuardLoop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isForeground = true;
    }

    @Override
    protected void onPause() {
        isForeground = false;
        super.onPause();
    }

    private void initVibrator() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) vibrator = vm.getDefaultVibrator();
            }
            if (vibrator == null) vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Exception ignored) {}
    }

    private void initEqDefaults() {
        int[] defs = {
            88, 28, 4, 0, 0, 10,
            95, 70, 100, 90, 55, 1,
            18, 38, 3, 20, 5, 5,
            0, 0, 0, 0, 0, 0,
            50, 50, 50, 50, 50, 50,
            50, 50, 50, 50, 50, 50
        };
        System.arraycopy(defs, 0, eqValues, 0, 36);
    }

    private void applyParsedConfig() {
        try {
            JSONObject cfg = new JSONObject(vault.getJson("config.json"));
            activeGrid = Math.max(1, Math.min(MAX_SLOTS, cfg.optInt("gridCount", 4)));
            zoomPercent = Math.max(50, Math.min(130, cfg.optInt("zoomPercent", 88)));
            slotBtnHeightDp = Math.max(20, Math.min(44, cfg.optInt("slotBtnHeightDp", 28)));
            minDelayMs = Math.max(300, cfg.optInt("minDelayMs", 450));
            maxDelayMs = Math.max(minDelayMs + 150, cfg.optInt("maxDelayMs", 950));
            djSpeedMs = Math.max(250, Math.min(2500, cfg.optInt("djSpeedMs", 420)));
            themeShiftMinutes = Math.max(1, Math.min(120, cfg.optInt("themeShiftMinutes", 10)));
            hapticLevel = Math.max(0, Math.min(100, cfg.optInt("hapticLevel", 90)));
            soundEnabled = cfg.optBoolean("soundEnabled", true);
            batteryLite = cfg.optBoolean("batteryLiteMode", true);
            pulseEnabled = cfg.optBoolean("pulseEnabled", true);
            desktopMode = cfg.optBoolean("desktopMode", true);
            JSONArray vb = cfg.optJSONArray("viewBands");
            if (vb != null && vb.length() >= 10) {
                for (int k = 0; k < 10; k++) viewBands[k] = Math.max(-50, Math.min(150, vb.optInt(k, viewBands[k])));
            }
            legacy0000 = cfg.optBoolean("exportLegacy0000", false);
            startupUrl = cfg.optString("startupUrl", "https://x.com/i/flow/signup");
        } catch (Exception ignored) {}
    }

    private void forceHideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            View cf = getCurrentFocus() != null ? getCurrentFocus() : rootLayout;
            if (imm != null && cf != null) imm.hideSoftInputFromWindow(cf.getWindowToken(), 0);
        } catch (Exception ignored) {}
    }

    // ONLY hides unintended keyboard popup; NEVER triggers clipboard copy!
    private void startKeyboardGuardLoop() {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (isForeground && keyboardLocked && (System.currentTimeMillis() - lastUserTapMs > 1800L)) {
                    forceHideKeyboard();
                }
                handler.postDelayed(this, 1800L);
            }
        }, 1800L);
    }

    private void initGeckoRuntime() {
        if (sRuntime == null) {
            GeckoRuntimeSettings settings = new GeckoRuntimeSettings.Builder()
                    .javaScriptEnabled(true)
                    .consoleOutput(false)
                    .displayDensityOverride(1.05f)
                    .build();
            sRuntime = GeckoRuntime.create(getApplicationContext(), settings);
        }
        sRuntime.getWebExtensionController()
                .ensureBuiltIn("resource://android/assets/xmaker_bridge/", "xmaker@core.v1")
                .accept(ext -> {
                    bridgeExt = ext;
                    if (ext != null) {
                        ext.setMessageDelegate(new WebExtension.MessageDelegate() {
                            @Override
                            public void onConnect(WebExtension.Port port) {
                                bgPort = port;
                                syncBatteryMode();
                                port.setDelegate(new WebExtension.PortDelegate() {
                                    @Override public void onPortMessage(Object msg, WebExtension.Port p) {
                                        if (msg instanceof JSONObject) handleExtMessage((JSONObject) msg);
                                    }
                                    @Override public void onDisconnect(WebExtension.Port p) {
                                        if (bgPort == p) bgPort = null;
                                    }
                                });
                            }
                            @Override
                            public GeckoResult<Object> onMessage(String app, Object msg, WebExtension.MessageSender s) {
                                if (msg instanceof JSONObject) handleExtMessage((JSONObject) msg);
                                return null;
                            }
                        }, "browser");
                        for (int i = 0; i < MAX_SLOTS; i++) {
                            if (sessions[i] != null) bindSessionExt(i);
                        }
                    }
                });
    }

    private void bindSessionExt(final int idx) {
        if (bridgeExt == null || sessions[idx] == null) return;
        sessions[idx].getWebExtensionController().setMessageDelegate(bridgeExt, new WebExtension.MessageDelegate() {
            @Override
            public void onConnect(WebExtension.Port port) {
                slotPorts[idx] = port;
                port.setDelegate(new WebExtension.PortDelegate() {
                    @Override public void onPortMessage(Object msg, WebExtension.Port p) {
                        if (msg instanceof JSONObject) handleExtMessage((JSONObject) msg);
                    }
                    @Override public void onDisconnect(WebExtension.Port p) {
                        if (slotPorts[idx] == p) slotPorts[idx] = null;
                    }
                });
                pushStateToSlot(idx);
            }
        }, "browser");
    }

    private void handleExtMessage(JSONObject json) {
        String type = json.optString("type");
        int sIdx = json.optInt("slotIdx", -1);
        if (sIdx < 0 || sIdx >= MAX_SLOTS) return;
        final int slot = sIdx;

        if ("TRACE_LOG".equals(type)) {
            LogManager.add("S" + (slot + 1), json.optString("level", "INFO"), json.optString("msg"));
        } else if ("USER_TAPPED_SLOT".equals(type)) {
            lastUserTapMs = System.currentTimeMillis();
        } else if ("USERNAME_LOCKED".equals(type)) {
            String exactU = json.optString("username").trim();
            if (!exactU.isEmpty() && !exactU.contains("@")) {
                slotProfiles[slot].username = exactU;
                PersonaHardwareEngine.registerExistingUsername(exactU);
                handler.post(() -> {
                    if (!slotSaved[slot]) slotBadges[slot].setText("S" + (slot + 1) + ":" + exactU);
                    if (slot == activeSlot) updateStatus();
                });
            }
        } else if ("CAPTCHA_DETECTED".equals(type)) {
            handler.post(() -> handleCaptchaAutoRetry(slot));
        } else if ("OTP_CLEARED".equals(type)) {
            handler.post(() -> {
                if (isForeground) {
                    feedbackSuccess();
                    toast("❌ S" + (slot + 1) + ": ভুল OTP মুছে দেওয়া হয়েছে—সঠিক কোড বসাও!");
                }
            });
        } else if ("COOKIES_CAPTURED".equals(type)) {
            String tok = json.optString("auth_token").trim();
            String ct0 = json.optString("ct0").trim();
            String uid = parseTwid(json.optString("twid").trim());
            String scraped = json.optString("username").trim();
            boolean manual = json.optBoolean("manual", false);

            PersonaHardwareEngine.ProfileSpec p = slotProfiles[slot];
            String finalUser = (!scraped.isEmpty() && !scraped.equals("null") && !scraped.contains("@")) ? scraped : p.username;
            p.username = finalUser;
            String finalPass = legacy0000 ? "0000" : p.password;
            String usedEmail = slotEmails[slot];

            boolean hasRealSession = tok.length() >= 20 && (!ct0.isEmpty() || !uid.isEmpty()) && finalUser.length() >= 3 && !finalUser.contains("@");
            if (hasRealSession) {
                boolean isBrandNew = !slotSaved[slot];
                slotSaved[slot] = true;
                slotCaptchaTries[slot] = 0;
                String nowStr = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
                int total = saveAccount(slot, finalUser, p.password, tok, ct0, uid, usedEmail, nowStr);
                if (!usedEmail.isEmpty() && total > 0) {
                    vault.markEmailCreated(usedEmail, finalUser, nowStr);
                }
                final int newXp = isBrandNew ? vault.addXpPoints(100) : vault.getXpPoints();
                if (isBrandNew) {
                    LogManager.add("S" + (slot + 1), "VAULT", "Saved #" + total + " -> @" + finalUser + " | Mail=" + usedEmail);
                }

                handler.post(() -> {
                    slotBadges[slot].setText("✅S" + (slot + 1) + ":" + finalUser);
                    motiveBanner.setText(PersonaHardwareEngine.nextMotivation(newXp));
                    if (slot == activeSlot) updateStatus();
                    // Copy to clipboard ONLY when user explicitly pressed manual Copy button!
                    if (manual && isForeground) {
                        feedbackSuccess();
                        copyText(finalUser + ":" + finalPass + ":" + tok);
                        toast("📋 Copied Exact -> " + finalUser);
                    } else if (isBrandNew && isForeground) {
                        feedbackSuccess();
                        toast("🏆 +100 XP! Saved #" + total + " -> @" + finalUser);
                    }
                });
            }
        } else if ("NO_TOKEN_YET".equals(type)) {
            handler.post(() -> {
                if (isForeground) toast("⚠️ S" + (slot + 1) + ": auth_token এখনো তৈরি হয়নি!");
            });
        }
    }

    private void handleCaptchaAutoRetry(final int slot) {
        if (!slotBotOn[slot] || !masterAutoEnabled || slotEmails[slot].isEmpty()) return;
        int maxTries = Math.max(1, eqValues[16]);
        slotCaptchaTries[slot]++;
        LogManager.add("S" + (slot + 1), "RETRY", "Auto-Wipe Retry " + slotCaptchaTries[slot] + "/" + maxTries);
        if (slotCaptchaTries[slot] <= maxTries) {
            if (isForeground) toast("🔄 S" + (slot + 1) + " Block/Captcha! Auto-Reset (" + slotCaptchaTries[slot] + "/" + maxTries + ")...");
            wipeSlot(slot, false);
        } else if (isForeground) {
            feedbackSuccess();
            new AlertDialog.Builder(this)
                .setTitle("🚨 S" + (slot + 1) + " — টানা " + maxTries + " বার Captcha / Block আসছে!")
                .setMessage("কোড সেন্ড হওয়ার আগেই S" + (slot + 1) + "-এ " + maxTries + " বার ব্লক ধরা পড়ছে।\n\nআরও " + maxTries + " বার অটো-রিসেট মেরে ট্রাই করতে থাকবো?")
                .setCancelable(false)
                .setPositiveButton("🔄 হ্যাঁ, আরও ট্রাই করো", (d, w) -> {
                    slotCaptchaTries[slot] = 1;
                    wipeSlot(slot, false);
                })
                .setNegativeButton("⏹ না, আপাতত থামাও", (d, w) -> {
                    slotBotOn[slot] = false;
                    if (slotBotBtns[slot] != null) slotBotBtns[slot].setText("⏸");
                    sendCmd(slot, "STOP_ALL", null);
                })
                .show();
        }
    }

    private void createSlotCard(final int i) {
        FrameLayout card = new FrameLayout(this);
        card.setBackground(make3dDjBorder("#060913", i == activeSlot ? "#00FF9D" : "#1E293B", "#00E5FF", i == activeSlot ? 2 : 1, 0));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        card.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.parseColor("#0B1120"));
        bar.setPadding(dp(3), dp(2), dp(3), dp(2));
        bar.setGravity(Gravity.CENTER_VERTICAL);

        TextView badge = new TextView(this);
        badge.setText("S" + (i + 1));
        badge.setTextColor(Color.parseColor("#00FF9D"));
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        badge.setTypeface(null, 1);
        badge.setSingleLine(true);
        badge.setEllipsize(TextUtils.TruncateAt.END);
        badge.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.25f));
        badge.setOnClickListener(v -> { feedbackTap(true); selectSlot(i); });
        bar.addView(badge);

        // 1. Per-Slot Manual Bot ON/OFF
        TextView botBtn = slotBtn(i, "🤖", "#064E3B", "#00FF9D", 0.9f, v -> {
            selectSlot(i);
            slotBotOn[i] = !slotBotOn[i];
            TextView tv = (TextView) v;
            if (slotBotOn[i]) {
                tv.setText("🤖");
                updateButtonBaseBg(tv, "#064E3B");
                tv.setBackground(crispPill("#064E3B", "#00FF9D", 5));
                playMacroSlot(i, false);
                toast("🤖 S" + (i + 1) + " Bot ON");
            } else {
                tv.setText("⏸");
                updateButtonBaseBg(tv, "#334155");
                tv.setBackground(crispPill("#334155", "#94A3B8", 5));
                sendCmd(i, "STOP_ALL", null);
                toast("⏸ S" + (i + 1) + " Bot OFF");
            }
        });
        slotBotBtns[i] = botBtn;
        bar.addView(botBtn);

        // 2. Play Auto-Fill
        bar.addView(slotBtn(i, "▶️", "#0C4A6E", "#38BDF8", 0.9f, v -> {
            selectSlot(i);
            slotCaptchaTries[i] = 0;
            playMacroSlot(i, true);
        }));

        // 3. Explicit Manual Copy U:P:T
        bar.addView(slotBtn(i, "📋", "#3B0764", "#D8B4FE", 0.9f, v -> {
            selectSlot(i);
            sendCmd(i, "REQUEST_HARVEST", null);
            try {
                if (bgPort != null) {
                    JSONObject m = new JSONObject();
                    m.put("cmd", "HARVEST_NOW");
                    m.put("targetSlot", i);
                    bgPort.postMessage(m);
                }
            } catch (Exception ignored) {}
        }));

        // 4. Refresh Page
        bar.addView(slotBtn(i, "🔄", "#1E293B", "#E2E8F0", 0.9f, v -> {
            selectSlot(i);
            if (sessions[i] != null) sessions[i].reload();
            LogManager.add("S" + (i + 1), "NAV", "Manual Reload triggered.");
            toast("🔄 S" + (i + 1) + " Reloading...");
        }));

        // 5. Deep Clear Data + Next Serial Unused Email
        bar.addView(slotBtn(i, "♻️", "#7F1D1D", "#FCA5A5", 0.9f, v -> {
            slotCaptchaTries[i] = 0;
            if (slotSaved[i]) {
                slotEmails[i] = "";
                assignNextSerialEmails(false);
            }
            wipeSlot(i, true);
        }));

        // 6. Fullscreen Toggle
        bar.addView(slotBtn(i, "⛶", "#713F12", "#FDE047", 0.9f, v -> {
            selectSlot(i);
            focusedSlot = (focusedSlot == i) ? -1 : i;
            setGrid(activeGrid);
        }));

        col.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        GeckoView gv = new GeckoView(this);
        gv.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                lastUserTapMs = System.currentTimeMillis();
                if (activeSlot != i) selectSlot(i);
            }
            return false;
        });
        col.addView(gv, new LinearLayout.LayoutParams(-1, 0, 1f));

        slotCards[i] = card;
        geckoViews[i] = gv;
        slotBadges[i] = badge;
    }

    private void ensureSession(final int i) {
        if (sessions[i] != null) return;
        PersonaHardwareEngine.ProfileSpec p = slotProfiles[i];
        // VIEWPORT_MODE_MOBILE + 1.30f density makes X signup full-width & large before account creation!
        GeckoSessionSettings settings = new GeckoSessionSettings.Builder()
                .contextId("xmaker_slot_" + i)
                .userAgentOverride(p.userAgent)
                .viewportMode(desktopMode ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
                .useTrackingProtection(false)
                .build();

        GeckoSession s = new GeckoSession(settings);
        s.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession session, LoadRequest request) {
                String u = request.uri != null ? request.uri.toLowerCase(Locale.US) : "";
                if (u.startsWith("intent:") || u.startsWith("twitter:") || u.startsWith("market:") || u.contains("play.google.com")) {
                    LogManager.add("S" + (i + 1), "BLOCK", "Blocked external app redirect: " + u);
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW);
            }
        });
        s.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onPageStop(GeckoSession session, boolean success) {
                pushStateToSlot(i);
                if (!slotEmails[i].isEmpty() && !slotSaved[i] && slotBotOn[i] && masterAutoEnabled) {
                    playMacroSlot(i, false);
                }
            }
        });
        s.open(sRuntime);
        geckoViews[i].setSession(s);
        sessions[i] = s;
        bindSessionExt(i);
        s.loadUri(startupUrl);
        LogManager.add("S" + (i + 1), "NAV", "Loaded " + startupUrl + " (" + p.deviceModel + ")");
    }

    private void wipeSlot(int i, boolean notify) {
        slotSaved[i] = false;
        slotPorts[i] = null;
        slotProfiles[i] = PersonaHardwareEngine.nextUnique();
        try {
            if (bgPort != null) {
                JSONObject clr = new JSONObject();
                clr.put("cmd", "CLEAR_STORE_MAP");
                clr.put("targetSlot", i);
                bgPort.postMessage(clr);
            }
        } catch (Exception ignored) {}

        if (sessions[i] != null) {
            try { sessions[i].close(); } catch (Exception ignored) {}
            sessions[i] = null;
        }
        sRuntime.getStorageController().clearDataForSessionContext("xmaker_slot_" + i);
        sRuntime.getStorageController().clearData(StorageController.ClearFlags.ALL);

        ensureSession(i);
        String tag = slotEmails[i].isEmpty() ? "" : ":" + slotEmails[i].split("@")[0];
        slotBadges[i].setText("S" + (i + 1) + tag);
        updateStatus();
        LogManager.add("S" + (i + 1), "WIPE", "Deep-cleared storage & generated @" + slotProfiles[i].username);
        if (notify) toast("♻️ S" + (i + 1) + " Deep-Cleared + New Persona!");
    }

    private void pushStateToSlot(int i) {
        try {
            JSONArray autoScripts = new JSONObject(vault.getJson("scripts.json")).optJSONArray("scripts");
            JSONObject msg = new JSONObject();
            msg.put("profile", buildProfileJson(i));
            msg.put("zoomPct", zoomPercent);
            JSONArray vbArr = new JSONArray();
            for (int v : viewBands) vbArr.put(v);
            msg.put("viewBands", vbArr);
            msg.put("botOn", slotBotOn[i] && masterAutoEnabled);
            msg.put("rules", new JSONObject(vault.getJson("rules.json")));
            msg.put("gologin", new JSONObject(vault.getJson("gologin_config.json")));
            if (autoScripts != null) msg.put("autoScripts", autoScripts);
            sendCmd(i, "SYNC_STATE", msg);
        } catch (Exception ignored) {}
    }

    private JSONObject buildProfileJson(int i) throws Exception {
        PersonaHardwareEngine.ProfileSpec p = slotProfiles[i];
        JSONObject o = new JSONObject();
        o.put("name", p.fullName);
        o.put("email", slotEmails[i]);
        o.put("username", p.username);
        o.put("password", p.password);
        o.put("m", p.month);
        o.put("d", p.day);
        o.put("y", p.year);
        return o;
    }

    private void playMacroSlot(int i, boolean notify) {
        ensureSession(i);
        if (slotEmails[i].isEmpty()) {
            if (notify) toast("⚠️ S" + (i + 1) + "-এ মেইল নেই! ✉️ Mails থেকে ক্লিপবোর্ড পেস্ট করো।");
            return;
        }
        try {
            JSONArray autoScripts = new JSONObject(vault.getJson("scripts.json")).optJSONArray("scripts");
            JSONObject cfg = new JSONObject();
            cfg.put("minDelayMs", minDelayMs);
            cfg.put("maxDelayMs", maxDelayMs);

            JSONObject msg = new JSONObject();
            msg.put("profile", buildProfileJson(i));
            msg.put("zoomPct", zoomPercent);
            JSONArray vbArr = new JSONArray();
            for (int v : viewBands) vbArr.put(v);
            msg.put("viewBands", vbArr);
            msg.put("botOn", slotBotOn[i] && masterAutoEnabled);
            msg.put("cfg", cfg);
            msg.put("rules", new JSONObject(vault.getJson("rules.json")));
            msg.put("gologin", new JSONObject(vault.getJson("gologin_config.json")));
            if (autoScripts != null) msg.put("autoScripts", autoScripts);
            sendCmd(i, "PLAY_MACRO", msg);
            if (notify) toast("▶️ S" + (i + 1) + " 5x Auto-Fill Started!");
        } catch (Exception ignored) {}
    }

    private int assignNextSerialEmails(boolean forceReplaceCompleted) {
        Set<String> used = vault.getAllUsedEmailsSet();
        Set<String> activeSet = new HashSet<>();
        for (int i = 0; i < activeGrid; i++) {
            String cur = slotEmails[i].toLowerCase().trim();
            if (!cur.isEmpty() && !used.contains(cur) && (!slotSaved[i] || !forceReplaceCompleted)) {
                activeSet.add(cur);
            } else {
                slotEmails[i] = "";
            }
        }
        int assigned = 0;
        for (int i = 0; i < activeGrid; i++) {
            if (slotEmails[i].isEmpty()) {
                String nextEm = vault.popNextUnusedEmail(activeSet);
                if (!nextEm.isEmpty()) {
                    slotEmails[i] = nextEm;
                    slotSaved[i] = false;
                    slotCaptchaTries[i] = 0;
                    slotProfiles[i] = PersonaHardwareEngine.nextUnique();
                    activeSet.add(nextEm.toLowerCase());
                    if (slotBadges[i] != null) slotBadges[i].setText("S" + (i + 1) + ":" + nextEm.split("@")[0]);
                    assigned++;
                }
            } else {
                assigned++;
            }
        }
        if (statusLine != null) updateStatus();
        return assigned;
    }

    private void assignSerialAndPlayAll() {
        assignNextSerialEmails(true);
        int c = 0;
        for (int i = 0; i < activeGrid; i++) {
            if (!slotEmails[i].isEmpty() && slotBotOn[i] && masterAutoEnabled) {
                slotCaptchaTries[i] = 0;
                final int idx = i;
                handler.postDelayed(() -> playMacroSlot(idx, false), (long) (c * (550 + Math.random() * 650)));
                c++;
            }
        }
        LogManager.add("SYS", "BATCH", "Started parallel batch across " + c + " slots.");
        toast(c == 0 ? "⚠️ Pending Queue খালি অথবা Auto OFF!" : "▶️ Serial Batch Running (" + c + " slots)!");
    }

    private void sendCmd(int i, String cmd, JSONObject extra) {
        try {
            if (slotPorts[i] != null) {
                JSONObject p = extra != null ? extra : new JSONObject();
                p.put("cmd", cmd);
                p.put("slotIdx", i);
                slotPorts[i].postMessage(p);
            }
        } catch (Exception ignored) {}
    }

    private void syncBatteryMode() {
        try {
            if (bgPort != null) {
                JSONObject m = new JSONObject();
                m.put("cmd", "SET_BATTERY_LITE");
                m.put("enabled", batteryLite);
                bgPort.postMessage(m);
            }
        } catch (Exception ignored) {}
    }

    private synchronized int saveAccount(int slot, String u, String p, String tok, String ct0, String uid, String mail, String timeStr) {
        JSONArray arr = vault.getAccounts();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && tok.equals(o.optString("auth_token"))) {
                    if (u != null && u.length() >= 3 && !u.contains("@")) {
                        o.put("username", u);
                    }
                    vault.saveAccounts(arr, legacy0000);
                    return arr.length();
                }
            }
            JSONObject item = new JSONObject();
            item.put("slot", "S" + (slot + 1));
            item.put("username", u);
            item.put("password", p);
            item.put("auth_token", tok);
            item.put("ct0", ct0);
            item.put("uid", uid.isEmpty() ? "N/A" : uid);
            item.put("email", mail.isEmpty() ? "N/A" : mail);
            item.put("time", timeStr);
            arr.put(item);
            vault.saveAccounts(arr, legacy0000);
            PersonaHardwareEngine.registerExistingUsername(u);
        } catch (Exception ignored) {}
        return arr.length();
    }

    private void copyAll(boolean upt) {
        JSONArray arr = vault.getAccounts();
        if (arr.length() == 0) {
            toast("⚠️ Vault খালি!");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String p = legacy0000 ? "0000" : o.optString("password");
            sb.append(upt ? (o.optString("username") + ":" + p + ":" + o.optString("auth_token")) : o.optString("auth_token")).append("\n");
        }
        copyText(sb.toString().trim());
        toast("📦 Copied " + arr.length() + " exact accounts!");
    }

    // =========================================================================
    // PROFESSIONAL FULL-TRACE LOG CONSOLE (🐞 Logs)
    // =========================================================================
    private void showProLogsDialog(final String filterTag) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#050811"));
        box.setPadding(dp(10), dp(10), dp(10), dp(10));

        TextView head = new TextView(this);
        head.setText("🐞 PRO EXECUTION LOGS (" + LogManager.count() + " Lines | Filter: " + filterTag + ")");
        head.setTextColor(Color.parseColor("#00FF9D"));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        head.setTypeface(null, 1);
        box.addView(head);

        // Filter Bar: ALL | S1 | S2 | S3 | S4 | ERR
        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, dp(6), 0, dp(6));
        String[] tags = {"ALL", "S1", "S2", "S3", "S4", "ERR"};
        for (String tg : tags) {
            final String curT = tg;
            filterRow.addView(stripChip(tg, tg.equals(filterTag) ? "#FFD700" : "#1E293B", tg.equals(filterTag) ? Color.BLACK : Color.WHITE, 1f, v -> showProLogsDialog(curT)));
        }
        box.addView(filterRow);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(330)));
        sv.setBackgroundColor(Color.parseColor("#0B1120"));
        TextView tvLogs = new TextView(this);
        tvLogs.setTextColor(Color.parseColor("#E2E8F0"));
        tvLogs.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tvLogs.setPadding(dp(8), dp(8), dp(8), dp(8));
        tvLogs.setTextIsSelectable(true);
        final String fullLogText = LogManager.getFiltered(filterTag);
        tvLogs.setText(fullLogText);
        sv.addView(tvLogs);
        box.addView(sv);

        // Bottom Controls: Copy All | Export .txt | Clear Logs
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dp(6), 0, 0);
        btnRow.addView(stripChip("📋 Copy Logs", "#38BDF8", Color.BLACK, 1f, v -> {
            copyText(fullLogText);
            toast("📋 Full Logs Copied!");
        }));
        btnRow.addView(stripChip("📤 Export .txt", "#10B981", Color.BLACK, 1f, v -> {
            String path = LogManager.exportToDownload();
            toast(path.isEmpty() ? "⚠️ Export Failed" : "✅ Exported -> " + path);
        }));
        btnRow.addView(stripChip("🗑️ Clear", "#DC2626", Color.WHITE, 0.85f, v -> {
            LogManager.clear();
            showProLogsDialog(filterTag);
        }));
        box.addView(btnRow);

        b.setView(box);
        b.setNegativeButton("Close", null);
        b.show();
    }

    // =========================================================================
    // GOOGLE SHEETS-STYLE 500+ BULK EMAIL QUEUE (PENDING vs CREATED COLUMNS)
    // =========================================================================
    private void showMailSheetDialog(final int tab) {
        JSONArray pendingArr = vault.getPendingMails();
        JSONArray createdArr = vault.getCreatedMails();

        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(10), dp(10), dp(10), dp(10));

        TextView head = new TextView(this);
        head.setText("✉️ GOOGLE SHEETS EMAIL MANAGER (500+ Queue)");
        head.setTextColor(Color.parseColor("#00FF9D"));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        head.setTypeface(null, 1);
        box.addView(head);

        LinearLayout pasteRow = new LinearLayout(this);
        pasteRow.setOrientation(LinearLayout.HORIZONTAL);
        pasteRow.setPadding(0, dp(6), 0, dp(6));

        pasteRow.addView(stripChip("📋 Paste Clipboard", "#00FF9D", Color.BLACK, 1.2f, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence txt = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                int added = vault.addBulkMailsDeduplicated(txt != null ? txt.toString() : "");
                assignNextSerialEmails(false);
                LogManager.add("MAIL", "ADD", "Pasted " + added + " unique emails from clipboard.");
                toast("✅ Clipboard থেকে " + added + "টি ইউনিক মেইল যোগ হয়েছে!");
                showMailSheetDialog(0);
            } else {
                toast("⚠️ ক্লিপবোর্ড খালি!");
            }
        }));

        pasteRow.addView(stripChip("✏️ Type / Paste", "#38BDF8", Color.BLACK, 1.0f, v -> {
            AlertDialog.Builder ib = new AlertDialog.Builder(this);
            ib.setTitle("✉️ Paste 100-500+ Emails");
            EditText et = new EditText(this);
            et.setHint("mail1@gmail.com\nmail2@gmail.com\n...");
            et.setMinLines(6);
            ib.setView(et);
            ib.setPositiveButton("Add to Sheet", (d2, w2) -> {
                int added = vault.addBulkMailsDeduplicated(et.getText().toString());
                assignNextSerialEmails(false);
                toast("✅ " + added + "টি ইউনিক মেইল যোগ হয়েছে!");
                showMailSheetDialog(0);
            });
            ib.setNegativeButton("Cancel", null);
            ib.show();
        }));

        pasteRow.addView(stripChip("🗑️ Clear", "#DC2626", Color.WHITE, 0.8f, v -> {
            vault.clearPendingMails();
            toast("🗑️ Pending Queue Cleared!");
            showMailSheetDialog(0);
        }));
        box.addView(pasteRow);

        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(0, 0, 0, dp(6));
        tabRow.addView(stripChip("⏳ Pending (" + pendingArr.length() + ")", tab == 0 ? "#FFD700" : "#1E293B", tab == 0 ? Color.BLACK : Color.WHITE, 1f, v -> showMailSheetDialog(0)));
        tabRow.addView(stripChip("✅ Created (" + createdArr.length() + ")", tab == 1 ? "#10B981" : "#1E293B", tab == 1 ? Color.BLACK : Color.WHITE, 1f, v -> showMailSheetDialog(1)));
        box.addView(tabRow);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(290)));
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout table = new LinearLayout(this);
        table.setOrientation(LinearLayout.VERTICAL);

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setBackgroundColor(Color.parseColor("#1E293B"));
        hdr.setPadding(dp(4), dp(6), dp(4), dp(6));
        hdr.addView(cell("No#", 38, true));
        hdr.addView(cell("Email Address", 190, true));
        hdr.addView(cell(tab == 0 ? "Queue Status" : "Created @Username", 135, true));
        hdr.addView(cell("Time", 105, true));
        table.addView(hdr);

        if (tab == 0) {
            for (int i = 0; i < pendingArr.length(); i++) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setBackgroundColor(Color.parseColor(i % 2 == 0 ? "#0F172A" : "#131C31"));
                row.setPadding(dp(4), dp(5), dp(4), dp(5));
                row.addView(cell(String.valueOf(i + 1), 38, false));
                row.addView(cell(pendingArr.optString(i), 190, false));
                TextView st = cell(i < activeGrid ? "ACTIVE BATCH" : "IN QUEUE #" + (i + 1), 135, false);
                st.setTextColor(Color.parseColor(i < activeGrid ? "#00FF9D" : "#38BDF8"));
                row.addView(st);
                row.addView(cell("Serial Ready", 105, false));
                table.addView(row);
            }
        } else {
            for (int i = createdArr.length() - 1; i >= 0; i--) {
                JSONObject o = createdArr.optJSONObject(i);
                if (o == null) continue;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setBackgroundColor(Color.parseColor(i % 2 == 0 ? "#062E24" : "#0B3B2E"));
                row.setPadding(dp(4), dp(5), dp(4), dp(5));
                row.addView(cell(String.valueOf(i + 1), 38, false));
                row.addView(cell(o.optString("email"), 190, false));
                TextView uTv = cell("@" + o.optString("username"), 135, false);
                uTv.setTextColor(Color.parseColor("#FFD700"));
                row.addView(uTv);
                row.addView(cell(o.optString("time"), 105, false));
                table.addView(row);
            }
        }

        hsv.addView(table);
        sv.addView(hsv);
        box.addView(sv);

        b.setView(box);
        b.setPositiveButton("🚀 Assign Next 4 & Play All", (d, w) -> assignSerialAndPlayAll());
        b.setNegativeButton("Close", null);
        b.show();
    }

    // =========================================================================
    // GOLOGIN ANTI-DETECT + OPTIONAL FOLDER BACKUP PANEL (🛡️ GL)
    // =========================================================================
    private void showGoLoginDialog() {
        try {
            final JSONObject gl = new JSONObject(vault.getJson("gologin_config.json"));
            AlertDialog.Builder b = new AlertDialog.Builder(this);
            b.setTitle("🛡️ Security, GoLogin & Optional Backup");

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(Color.parseColor("#0B1120"));
            box.setPadding(dp(14), dp(12), dp(14), dp(12));

            final CheckBox cbWebRtc = makeGlCheck("🔒 Block WebRTC IP Leak (Recommended)", gl.optBoolean("blockWebRtc", true));
            final CheckBox cbWebdriver = makeGlCheck("🧹 Hide navigator.webdriver Flag", gl.optBoolean("cleanWebdriver", true));
            final CheckBox cbCanvas = makeGlCheck("🎨 Subtle Canvas Micro-Noise (Optional)", gl.optBoolean("canvasNoise", false));
            final CheckBox cbAudio = makeGlCheck("🔊 AudioContext Micro-Noise (Optional)", gl.optBoolean("audioNoise", false));
            final CheckBox cbFolderBackup = makeGlCheck("📁 Optional Download Folder Auto-Backup (App runs fine even if deleted)", vault.isFolderBackupEnabled());

            box.addView(cbWebRtc);
            box.addView(cbWebdriver);
            box.addView(cbCanvas);
            box.addView(cbAudio);
            box.addView(cbFolderBackup);

            b.setView(box);
            b.setPositiveButton("💾 Save & Apply Live", (d, w) -> {
                try {
                    gl.put("blockWebRtc", cbWebRtc.isChecked());
                    gl.put("cleanWebdriver", cbWebdriver.isChecked());
                    gl.put("canvasNoise", cbCanvas.isChecked());
                    gl.put("audioNoise", cbAudio.isChecked());
                    vault.saveJsonValidated("gologin_config.json", gl.toString(2));
                    vault.setFolderBackupEnabled(cbFolderBackup.isChecked());
                    for (int i = 0; i < activeGrid; i++) pushStateToSlot(i);
                    toast("🛡️ Security & Storage Settings Saved!");
                } catch (Exception ignored) {}
            });
            b.setNeutralButton("📤 Export Backup Now", (d, w) -> {
                vault.exportAllBackupNow();
                toast("📤 Backup Exported to /Download/XMaker_Vault/");
            });
            b.setNegativeButton("Close", null);
            b.show();
        } catch (Exception ignored) {}
    }

    private CheckBox makeGlCheck(String label, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(Color.WHITE);
        cb.setChecked(checked);
        cb.setPadding(dp(4), dp(5), dp(4), dp(5));
        return cb;
    }

    // =========================================================================
    // CUSTOM BOOKMARKLETS & POST-CREATION AUTO-EXTENSIONS (📜 Ext)
    // =========================================================================
    private void showScriptsDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView head = new TextView(this);
        head.setText("📜 CUSTOM EXTENSIONS & POST-CREATE AUTO-SCRIPTS");
        head.setTextColor(Color.parseColor("#38BDF8"));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        head.setTypeface(null, 1);
        box.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding(0, dp(6), 0, dp(6));

        try {
            final JSONObject rootObj = new JSONObject(vault.getJson("scripts.json"));
            final JSONArray scripts = rootObj.optJSONArray("scripts");
            if (scripts != null) {
                for (int i = 0; i < scripts.length(); i++) {
                    final JSONObject sc = scripts.optJSONObject(i);
                    if (sc == null) continue;
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setBackgroundColor(Color.parseColor("#131C31"));
                    row.setPadding(dp(6), dp(6), dp(6), dp(6));
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
                    rlp.setMargins(0, dp(3), 0, dp(3));
                    row.setLayoutParams(rlp);

                    final CheckBox cbAuto = new CheckBox(this);
                    cbAuto.setChecked(sc.optBoolean("autoRunOnCreate", false));
                    cbAuto.setOnCheckedChangeListener((btn, isChecked) -> {
                        try {
                            sc.put("autoRunOnCreate", isChecked);
                            vault.saveJsonValidated("scripts.json", rootObj.toString(2));
                            for (int k = 0; k < activeGrid; k++) pushStateToSlot(k);
                        } catch (Exception ignored) {}
                    });
                    row.addView(cbAuto);

                    TextView tvName = new TextView(this);
                    tvName.setText(sc.optString("name"));
                    tvName.setTextColor(Color.WHITE);
                    tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                    tvName.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
                    row.addView(tvName);

                    final String jsCode = sc.optString("code");
                    row.addView(slimBtn("▶️ S" + (activeSlot + 1), "#10B981", Color.BLACK, v -> {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("code", jsCode);
                            sendCmd(activeSlot, "RUN_CUSTOM_SCRIPT", m);
                            toast("📜 Ran on S" + (activeSlot + 1) + "!");
                        } catch (Exception ignored) {}
                    }));
                    row.addView(slimBtn("🚀 All", "#FFD700", Color.BLACK, v -> {
                        for (int k = 0; k < activeGrid; k++) {
                            try {
                                JSONObject m = new JSONObject();
                                m.put("code", jsCode);
                                sendCmd(k, "RUN_CUSTOM_SCRIPT", m);
                            } catch (Exception ignored) {}
                        }
                        toast("🚀 Ran on All " + activeGrid + " Slots!");
                    }));
                    listCol.addView(row);
                }
            }
        } catch (Exception ignored) {}

        sv.addView(listCol);
        box.addView(sv);

        b.setView(box);
        b.setPositiveButton("✏️ Edit scripts.json", (d, w) -> showJsonSettingsDialog(3));
        b.setNegativeButton("Close", null);
        b.show();
    }

    // =========================================================================
    // 36-BAND MASTER EQUALIZER (-50..+50 | 0..100 | -50..+150)
    // =========================================================================
    
    // =========================================================================
    // DEDICATED 10-SETTING VIEW & MODE CONTROLLER (-50..+150 + DESKTOP/MOBILE)
    // =========================================================================
    private void showViewControl10Dialog() {
        final String[] vNames = {
            "01. Master Screen Zoom (-50..+150)",
            "02. Virtual Width / Button Slimness (-50..+150)",
            "03. Text & Font Scale (-50..+150)",
            "04. Tap-Zoom Lock Guard (>0 = No Zoom on Click)",
            "05. Auto-Keyboard Popup Block (>0 = Blocked)",
            "06. Double-Tap Zoom Blocker (>0 = Blocked)",
            "07. Horizontal Side-Pan Lock (>0 = Centered)",
            "08. Grid Box Inner Margin (-50..+150)",
            "09. X Button Compact Scale (-50..+150)",
            "10. Scroll & Reflow Smoothness (-50..+150)"
        };

        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.parseColor("#0B1120"));
        outer.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView title = new TextView(this);
        title.setText("👁️ VIEW & MODE CONTROLLER (-50 to +150)");
        title.setTextColor(Color.parseColor("#00FF9D"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        title.setTypeface(null, 1);
        outer.addView(title);

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(6), 0, dp(6));
        final Button[] mBtns = new Button[2];
        mBtns[0] = stripChip("🖥️ Desktop View", desktopMode ? "#00FF9D" : "#1E293B", desktopMode ? Color.BLACK : Color.WHITE, 1f, v -> {
            desktopMode = true;
            mBtns[0].setBackground(crispPill("#00FF9D", "#FFFFFF", 6)); mBtns[0].setTextColor(Color.BLACK);
            mBtns[1].setBackground(crispPill("#1E293B", "#00FF9D", 6)); mBtns[1].setTextColor(Color.WHITE);
            applyViewportModeToAllSlots();
            toast("🖥️ Switched to Desktop View Mode");
        });
        mBtns[1] = stripChip("📱 Mobile View", !desktopMode ? "#38BDF8" : "#1E293B", !desktopMode ? Color.BLACK : Color.WHITE, 1f, v -> {
            desktopMode = false;
            mBtns[1].setBackground(crispPill("#38BDF8", "#FFFFFF", 6)); mBtns[1].setTextColor(Color.BLACK);
            mBtns[0].setBackground(crispPill("#1E293B", "#00FF9D", 6)); mBtns[0].setTextColor(Color.WHITE);
            applyViewportModeToAllSlots();
            toast("📱 Switched to Mobile View Mode");
        });
        modeRow.addView(mBtns[0]);
        modeRow.addView(mBtns[1]);
        outer.addView(modeRow);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(350)));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < 10; i++) {
            final int idx = i;
            final TextView lbl = new TextView(this);
            lbl.setText(vNames[i] + " : " + formatEqVal(viewBands[i]));
            lbl.setTextColor(Color.parseColor(i % 2 == 0 ? "#FFD700" : "#38BDF8"));
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            lbl.setTypeface(null, 1);
            lbl.setPadding(0, dp(6), 0, dp(2));
            list.addView(lbl);

            SeekBar sb = new SeekBar(this);
            sb.setMax(200);
            sb.setProgress(Math.max(0, Math.min(200, viewBands[i] + 50)));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    int val = -50 + progress;
                    viewBands[idx] = val;
                    lbl.setText(vNames[idx] + " : " + formatEqVal(val));
                    applyViewBandsLive();
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            list.addView(sb);
        }

        sv.addView(list);
        outer.addView(sv);

        b.setView(outer);
        b.setPositiveButton("💾 Save Permanently", (d, w) -> {
            try {
                JSONObject cfg = new JSONObject(vault.getJson("config.json"));
                cfg.put("desktopMode", desktopMode);
                JSONArray arr = new JSONArray();
                for (int v : viewBands) arr.put(v);
                cfg.put("viewBands", arr);
                vault.saveJsonValidated("config.json", cfg.toString(2));
                applyViewBandsLive();
                toast("✅ View Settings Saved Permanently!");
            } catch (Exception ignored) {}
        });
        b.setNeutralButton("♻️ Reset View", (d, w) -> {
            int[] defV = new int[]{20, 35, 0, 80, 75, 85, 70, 0, 15, 50};
            System.arraycopy(defV, 0, viewBands, 0, 10);
            desktopMode = true;
            applyViewportModeToAllSlots();
            applyViewBandsLive();
            toast("♻️ View Reset to Balanced Default!");
        });
        b.setNegativeButton("Close", null);
        b.show();
    }

    private void applyViewportModeToAllSlots() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (sessions[i] != null) {
                sessions[i].getSettings().setViewportMode(
                    desktopMode ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                );
                sessions[i].reload();
            }
        }
    }

    private void applyViewBandsLive() {
        keyboardLocked = viewBands[4] > 0;
        int padDp = Math.max(0, Math.min(8, (viewBands[7] + 50) / 25));
        if (gridContainer != null) gridContainer.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp));
        try {
            JSONArray arr = new JSONArray();
            for (int v : viewBands) arr.put(v);
            for (int i = 0; i < activeGrid; i++) {
                JSONObject m = new JSONObject();
                m.put("viewBands", arr);
                sendCmd(i, "SET_VIEW_10", m);
            }
        } catch (Exception ignored) {}
    }

    private void showEqualizer36Dialog() {
        final String[] names = {
            "01. Mobile X Zoom (%)", "02. Slot Button Height (dp)", "03. Active Grid Count", "04. Theme Shift Interval (Min)", "05. Neon Border Width", "06. Top Bar Compactness",
            "07. 3D Neon Brightness", "08. Neon Cycle Speed", "09. Sound Volume Level", "10. Haptic Vibration Power", "11. Card Contrast Depth", "12. Corner Accent Shift",
            "13. Min Step Delay (x25ms)", "14. Max Step Delay (x25ms)", "15. Min Topics (1-Shot)", "16. Max Follow Cap (~20)", "17. Captcha Max Retries", "18. Max Topics (1-Shot)",
            "19. Viewport X-Offset", "20. Viewport Y-Offset", "21. Font Scale Bias", "22. Touch Tap X-Jitter", "23. Touch Tap Y-Jitter", "24. Scroll Momentum Bias",
            "25. Pre-Send Wait Curve", "26. OTP Poll Frequency", "27. Topic Tap Rhythm", "28. Follow Burst Cadence", "29. Cookie Harvest Rate", "30. Battery Throttle Guard",
            "31. Auto-Resume Aggression", "32. DOM Mutation Sensitivity", "33. React Input Dispatch Gain", "34. Scroll Step Amplitude", "35. Anti-Stall Watchdog", "36. Turbo Parallel Offset"
        };
        final int[] modes = {
            0, 0, 0, 0, 0, 0,
            0, 0, 0, 0, 0, 0,
            0, 0, 0, 0, 0, 0,
            1, 1, 1, 1, 1, 1,
            0, 0, 0, 0, 0, 0,
            2, 2, 2, 2, 2, 2
        };

        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.parseColor("#0B1120"));
        outer.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView title = new TextView(this);
        title.setText("🎛️ 36-BAND MASTER EQUALIZER (-50..+150)");
        title.setTextColor(Color.parseColor("#00FF9D"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        title.setTypeface(null, 1);
        outer.addView(title);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(380)));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < 36; i++) {
            final int idx = i;
            final int mode = modes[i];
            final int minVal = (mode == 0) ? 0 : -50;
            final int maxRange = (mode == 2) ? 200 : 100;

            final TextView lbl = new TextView(this);
            lbl.setText(names[i] + " : " + formatEqVal(eqValues[i]));
            lbl.setTextColor(Color.parseColor(i % 2 == 0 ? "#FFD700" : "#38BDF8"));
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            lbl.setTypeface(null, 1);
            lbl.setPadding(0, dp(6), 0, dp(2));
            list.addView(lbl);

            SeekBar sb = new SeekBar(this);
            sb.setMax(maxRange);
            sb.setProgress(Math.max(0, Math.min(maxRange, eqValues[i] - minVal)));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    int val = minVal + progress;
                    eqValues[idx] = val;
                    lbl.setText(names[idx] + " : " + formatEqVal(val));
                    applyLiveEqBand(idx, val);
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            list.addView(sb);
        }

        sv.addView(list);
        outer.addView(sv);

        b.setView(outer);
        b.setPositiveButton("💾 Save All 36 Bands", (d, w) -> {
            try {
                JSONObject cfg = new JSONObject(vault.getJson("config.json"));
                cfg.put("gridCount", activeGrid);
                cfg.put("zoomPercent", zoomPercent);
                cfg.put("slotBtnHeightDp", slotBtnHeightDp);
                cfg.put("themeShiftMinutes", themeShiftMinutes);
                cfg.put("djSpeedMs", djSpeedMs);
                cfg.put("hapticLevel", hapticLevel);
                cfg.put("minDelayMs", minDelayMs);
                cfg.put("maxDelayMs", maxDelayMs);
                vault.saveJsonValidated("config.json", cfg.toString(2));

                JSONObject rules = new JSONObject(vault.getJson("rules.json"));
                rules.put("minTopics", Math.max(3, eqValues[14]));
                rules.put("maxTopics", Math.max(3, eqValues[17]));
                rules.put("followTarget", Math.max(5, eqValues[15]));
                vault.saveJsonValidated("rules.json", rules.toString(2));

                toast("✅ All 36 Equalizer Bands Saved Live!");
            } catch (Exception ignored) {}
        });
        b.setNegativeButton("Close", null);
        b.show();
    }

    private String formatEqVal(int v) {
        return v > 0 ? ("+" + v) : String.valueOf(v);
    }

    private void applyLiveEqBand(int idx, int val) {
        if (idx == 0) {
            zoomPercent = Math.max(50, Math.min(130, val + 20));
            for (int i = 0; i < activeGrid; i++) {
                try { JSONObject m = new JSONObject(); m.put("zoomPct", zoomPercent); sendCmd(i, "SET_ZOOM", m); }
                catch (Exception ignored) {}
            }
        } else if (idx == 1) {
            slotBtnHeightDp = Math.max(20, Math.min(44, val));
            applySlotButtonSizeLive();
        } else if (idx == 2) {
            int g = val < 20 ? 1 : (val < 45 ? 2 : (val < 70 ? 4 : (val < 90 ? 6 : 8)));
            if (g != activeGrid) { focusedSlot = -1; setGrid(g); }
        } else if (idx == 3) {
            themeShiftMinutes = Math.max(1, val);
        } else if (idx == 7) {
            djSpeedMs = Math.max(250, 1200 - (val * 9));
        } else if (idx == 8) {
            soundEnabled = val > 0;
        } else if (idx == 9) {
            hapticLevel = Math.max(0, Math.min(100, val));
        } else if (idx == 12) {
            minDelayMs = Math.max(300, val * 25);
        } else if (idx == 13) {
            maxDelayMs = Math.max(minDelayMs + 150, val * 25);
        }
    }

    private void applySlotButtonSizeLive() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (slotActionBtns[i] == null) continue;
            for (TextView tv : slotActionBtns[i]) {
                tv.setMinHeight(dp(slotBtnHeightDp));
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(9.5f, slotBtnHeightDp * 0.38f));
            }
        }
    }

    // =========================================================================
    // GOOGLE SHEETS-STYLE IMMUTABLE VAULT TABLE (📊 Vault)
    // =========================================================================
    private void showSheetVaultDialog() {
        final JSONArray arr = vault.getAccounts();
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("📊 Exact Accounts Vault (" + arr.length() + " Verified Rows)");

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#090D16"));
        container.setPadding(dp(8), dp(8), dp(8), dp(8));

        final List<CheckBox> rowChecks = new ArrayList<>();

        LinearLayout sheetBar = new LinearLayout(this);
        sheetBar.setOrientation(LinearLayout.HORIZONTAL);
        sheetBar.setPadding(0, 0, 0, dp(6));

        final CheckBox cbAll = new CheckBox(this);
        cbAll.setText("All");
        cbAll.setTextColor(Color.WHITE);
        cbAll.setOnCheckedChangeListener((btn, checked) -> {
            for (CheckBox c : rowChecks) c.setChecked(checked);
        });
        sheetBar.addView(cbAll);

        sheetBar.addView(slimBtn("🗑️ Delete Selected", "#DC2626", Color.WHITE, v -> {
            JSONArray nextArr = new JSONArray();
            int removed = 0;
            for (int i = 0; i < arr.length(); i++) {
                if (i < rowChecks.size() && rowChecks.get(i).isChecked()) removed++;
                else nextArr.put(arr.optJSONObject(i));
            }
            if (removed == 0) {
                toast("⚠️ ডিলিট করার জন্য চেকবক্স সিলেক্ট করো!");
                return;
            }
            vault.saveAccounts(nextArr, legacy0000);
            toast("🗑️ Deleted " + removed + " rows!");
            showSheetVaultDialog();
        }));

        sheetBar.addView(slimBtn("📋 Copy Selected", "#A855F7", Color.WHITE, v -> {
            StringBuilder sb = new StringBuilder();
            int cnt = 0;
            for (int i = 0; i < arr.length(); i++) {
                if (i < rowChecks.size() && rowChecks.get(i).isChecked()) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) {
                        String p = legacy0000 ? "0000" : o.optString("password");
                        sb.append(o.optString("username")).append(":").append(p).append(":").append(o.optString("auth_token")).append("\n");
                        cnt++;
                    }
                }
            }
            if (cnt == 0) copyAll(true);
            else {
                copyText(sb.toString().trim());
                toast("📋 Copied " + cnt + " selected U:P:T!");
            }
        }));
        container.addView(sheetBar);

        ScrollView sv = new ScrollView(this);
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout table = new LinearLayout(this);
        table.setOrientation(LinearLayout.VERTICAL);

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setBackgroundColor(Color.parseColor("#1E293B"));
        hdr.setPadding(dp(4), dp(6), dp(4), dp(6));
        hdr.addView(cell("Sel", 36, true));
        hdr.addView(cell("#", 30, true));
        hdr.addView(cell("Username:Password:auth_token", 265, true));
        hdr.addView(cell("Email", 140, true));
        hdr.addView(cell("Time", 110, true));
        table.addView(hdr);

        for (int i = 0; i < arr.length(); i++) {
            final JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(Color.parseColor(i % 2 == 0 ? "#0F172A" : "#131C31"));
            row.setPadding(dp(4), dp(4), dp(4), dp(4));

            CheckBox cb = new CheckBox(this);
            cb.setLayoutParams(new LinearLayout.LayoutParams(dp(36), -2));
            rowChecks.add(cb);
            row.addView(cb);

            row.addView(cell(String.valueOf(i + 1), 30, false));
            String p = legacy0000 ? "0000" : o.optString("password");
            final String upt = o.optString("username") + ":" + p + ":" + o.optString("auth_token");
            TextView tvUpt = cell(upt, 265, false);
            tvUpt.setTextColor(Color.parseColor("#00FF9D"));
            tvUpt.setOnClickListener(v -> {
                copyText(upt);
                toast("📋 Copied Exact -> " + o.optString("username"));
            });
            row.addView(tvUpt);
            row.addView(cell(o.optString("email"), 140, false));
            row.addView(cell(o.optString("time"), 110, false));
            table.addView(row);
        }

        hsv.addView(table);
        sv.addView(hsv);
        container.addView(sv);

        b.setView(container);
        b.setPositiveButton("📦 Copy All U:P:T", (d, w) -> copyAll(true));
        b.setNeutralButton("🔑 Copy All Tokens", (d, w) -> copyAll(false));
        b.setNegativeButton("Close", null);
        b.show();
    }

    private TextView cell(String txt, int wDp, boolean header) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(header ? Color.parseColor("#FFD700") : Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        if (header) tv.setTypeface(null, 1);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(wDp), -2));
        tv.setPadding(dp(3), 0, dp(3), 0);
        return tv;
    }

    private void showJsonSettingsDialog(final int tab) {
        final String[] files = {"config.json", "gologin_config.json", "rules.json", "scripts.json"};
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(10), dp(10), dp(10), dp(10));

        TextView title = new TextView(this);
        title.setText("⚙️ APP-INTERNAL 4-JSON ENGINE (Crash & Delete-Proof)");
        title.setTextColor(Color.parseColor("#FFD700"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        title.setTypeface(null, 1);
        box.addView(title);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(0, dp(6), 0, dp(6));

        final EditText editor = new EditText(this);
        editor.setTextColor(Color.parseColor("#00FF9D"));
        editor.setBackgroundColor(Color.parseColor("#060913"));
        editor.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        editor.setMinLines(10);
        editor.setMaxLines(14);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setText(vault.getJson(files[tab]));

        final int[] curTab = {tab};
        final Button[] tBtns = new Button[4];
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button btn = stripChip(files[i].replace(".json", ""), i == tab ? "#FFD700" : "#1E293B", i == tab ? Color.BLACK : Color.WHITE, 1f, v -> {
                curTab[0] = idx;
                for (int k = 0; k < 4; k++) {
                    tBtns[k].setBackground(crispPill(k == idx ? "#FFD700" : "#1E293B", "#00FF9D", 7));
                    tBtns[k].setTextColor(k == idx ? Color.BLACK : Color.WHITE);
                }
                editor.setText(vault.getJson(files[idx]));
            });
            tBtns[i] = btn;
            tabs.addView(btn);
        }

        box.addView(tabs);
        box.addView(editor);

        b.setView(box);
        b.setPositiveButton("💾 Validate & Save Live", (d, w) -> {
            String raw = editor.getText().toString();
            String targetFile = files[curTab[0]];
            if (vault.saveJsonValidated(targetFile, raw)) {
                applyParsedConfig();
                applySlotButtonSizeLive();
                syncBatteryMode();
                setGrid(activeGrid);
                for (int i = 0; i < activeGrid; i++) pushStateToSlot(i);
                toast("✅ " + targetFile + " Validated & Saved!");
            } else {
                feedbackSuccess();
                toast("❌ JSON Syntax Error in " + targetFile + "!");
            }
        });
        b.setNeutralButton("♻️ Reset Default", (d, w) -> {
            String targetFile = files[curTab[0]];
            String def = "config.json".equals(targetFile) ? VaultSyncManager.defaultConfigJson()
                    : ("gologin_config.json".equals(targetFile) ? VaultSyncManager.defaultGoLoginJson()
                    : ("scripts.json".equals(targetFile) ? VaultSyncManager.defaultScriptsJson() : VaultSyncManager.defaultRulesJson()));
            vault.saveJsonValidated(targetFile, def);
            applyParsedConfig();
            toast("♻️ " + targetFile + " Reset!");
        });
        b.setNegativeButton("Close", null);
        b.show();
    }

    private void setGrid(int count) {
        if (focusedSlot == -1) activeGrid = count;
        gridContainer.removeAllViews();
        int vis = focusedSlot != -1 ? 1 : count;
        int cols = vis == 1 ? 1 : 2;
        gridContainer.setColumnCount(cols);
        gridContainer.setRowCount((int) Math.ceil((double) vis / cols));
        for (int i = 0; i < vis; i++) {
            int idx = focusedSlot != -1 ? focusedSlot : i;
            ensureSession(idx);
            FrameLayout c = slotCards[idx];
            if (c.getParent() != null) ((ViewGroup) c.getParent()).removeView(c);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f)
            );
            lp.width = 0;
            lp.height = 0;
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            gridContainer.addView(c, lp);
        }
        updateStatus();
    }

    private void selectSlot(int i) {
        activeSlot = i;
        String[] pal = DJ_THEMES[activeThemeIdx % DJ_THEMES.length];
        for (int k = 0; k < MAX_SLOTS; k++) {
            if (slotCards[k] != null) {
                slotCards[k].setBackground(make3dDjBorder("#060913", k == activeSlot ? pal[0] : "#1E293B", pal[2], k == activeSlot ? 2 : 1, 0));
            }
            sendCmd(k, "SYNC_STATE", null);
        }
        updateStatus();
    }

    private void updateStatus() {
        PersonaHardwareEngine.ProfileSpec p = slotProfiles[activeSlot];
        String m = slotEmails[activeSlot].isEmpty() ? "Queue:" + vault.getPendingMails().length() : slotEmails[activeSlot];
        statusLine.setText("S" + (activeSlot + 1) + " | @" + p.username + ":" + p.password + " | " + p.deviceModel + " | " + m);
    }

    // Crisp 3D Neon Border Lighting Loop across ALL Cards, Header, and Buttons (Zero pixelation!)
    private void start3dNeonBorderLoop() {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (isForeground && pulseEnabled) {
                    djStep++;
                    String[] pal = DJ_THEMES[activeThemeIdx % DJ_THEMES.length];
                    String c1 = pal[djStep % pal.length];
                    String c2 = pal[(djStep + 1) % pal.length];
                    String c3 = pal[(djStep + 2) % pal.length];
                    int cornerIdx = djStep % DJ_CORNERS.length;

                    rootLayout.setBackground(make3dDjBorder("#050811", c1, c2, 2, cornerIdx));
                    headerBar.setBackground(make3dDjBorder("#0B1120", c2, c3, 2, (cornerIdx + 1) % 4));
                    statusLine.setTextColor(Color.parseColor(c1));

                    for (int s = 0; s < activeGrid; s++) {
                        int idx = focusedSlot != -1 ? focusedSlot : s;
                        if (slotCards[idx] != null) {
                            String sc1 = pal[(djStep + idx) % pal.length];
                            String sc2 = pal[(djStep + idx + 2) % pal.length];
                            slotCards[idx].setBackground(make3dDjBorder("#060913", sc1, sc2, idx == activeSlot ? 2 : 1, (cornerIdx + idx) % 4));
                        }
                    }

                    int bCount = glowingButtons.size();
                    for (int b = 0; b < bCount; b++) {
                        TextView tv = glowingButtons.get(b);
                        String baseBg = glowingButtonBgs.get(b);
                        String strokeCol = pal[(djStep + b) % pal.length];
                        if (tv != null && tv.getVisibility() == View.VISIBLE) {
                            tv.setBackground(crispPill(baseBg, strokeCol, 6));
                        }
                    }
                }
                handler.postDelayed(this, Math.max(250L, (long) djSpeedMs));
            }
        }, 420L);
    }

    private void startPeriodicThemeRandomizer() {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                activeThemeIdx = rng.nextInt(DJ_THEMES.length);
                djStep += 2;
                motiveBanner.setText(PersonaHardwareEngine.nextMotivation(vault.getXpPoints()));
                handler.postDelayed(this, Math.max(1, themeShiftMinutes) * 60000L);
            }
        }, Math.max(1, themeShiftMinutes) * 60000L);
    }

    private void updateButtonBaseBg(TextView tv, String newBg) {
        int idx = glowingButtons.indexOf(tv);
        if (idx >= 0) glowingButtonBgs.set(idx, newBg);
    }

    private void feedbackTap(boolean withSound) {
        try {
            if (hapticLevel > 0 && vibrator != null && vibrator.hasVibrator()) {
                int amp = Math.max(40, Math.min(255, (hapticLevel * 255) / 100));
                vibrator.vibrate(VibrationEffect.createOneShot(22, amp));
            }
            if (withSound && soundEnabled && toneGen != null) {
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 35);
            }
        } catch (Exception ignored) {}
    }

    private void feedbackSuccess() {
        try {
            if (hapticLevel > 0 && vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 45, 55, 60}, -1));
            }
            if (soundEnabled && toneGen != null) {
                toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 85);
            }
        } catch (Exception ignored) {}
    }

    private void attachCrispPress(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) view.setAlpha(0.75f);
            else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) view.setAlpha(1.0f);
            return false;
        });
    }

    private Button stripChip(String txt, String bg, int fg, float weight, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        b.setTypeface(null, 1);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setPadding(dp(2), dp(2), dp(2), dp(2));
        b.setMinimumHeight(0);
        b.setMinHeight(dp(28));
        b.setBackground(crispPill(bg, "#00FF9D", 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, weight);
        lp.setMargins(dp(1), 0, dp(1), 0);
        b.setLayoutParams(lp);
        attachCrispPress(b);
        b.setOnClickListener(v -> { feedbackTap(true); l.onClick(v); });
        glowingButtons.add(b);
        glowingButtonBgs.add(bg);
        return b;
    }

    private Button slimBtn(String txt, String bg, int fg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        b.setTypeface(null, 1);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setPadding(dp(4), dp(2), dp(4), dp(2));
        b.setMinimumHeight(0);
        b.setMinHeight(dp(26));
        b.setBackground(crispPill(bg, "#FFD700", 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(1), 0, dp(1), 0);
        b.setLayoutParams(lp);
        attachCrispPress(b);
        b.setOnClickListener(v -> { feedbackTap(true); l.onClick(v); });
        glowingButtons.add(b);
        glowingButtonBgs.add(bg);
        return b;
    }

    private TextView slotBtn(int slotIdx, String txt, String bg, String fg, float w, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor(fg));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(9.5f, slotBtnHeightDp * 0.38f));
        tv.setTypeface(null, 1);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(2), dp(2), dp(2), dp(2));
        tv.setMinHeight(dp(slotBtnHeightDp));
        tv.setBackground(crispPill(bg, fg, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, w);
        lp.setMargins(dp(1), 0, dp(1), 0);
        tv.setLayoutParams(lp);
        attachCrispPress(tv);
        tv.setOnClickListener(v -> { feedbackTap(true); l.onClick(v); });
        slotActionBtns[slotIdx].add(tv);
        glowingButtons.add(tv);
        glowingButtonBgs.add(bg);
        return tv;
    }

    private String parseTwid(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        try {
            String d = URLDecoder.decode(raw, "UTF-8").replace("\"", "");
            return d.startsWith("u=") ? d.substring(2) : d;
        } catch (Exception e) { return raw.replace("u%3D", "").replace("u=", ""); }
    }

    private void copyText(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("xmaker", s));
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private int dp(int v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    private GradientDrawable crispPill(String bgHex, String strokeHex, int r) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setStroke(dp(1), Color.parseColor(strokeHex));
        gd.setCornerRadius(dp(r));
        return gd;
    }

    private GradientDrawable make3dDjBorder(String bgHex, String c1Hex, String c2Hex, int strokeDp, int cornerIdx) {
        int bg = Color.parseColor(bgHex);
        int c1 = Color.parseColor(c1Hex);
        int c2 = Color.parseColor(c2Hex);
        int tint1 = Color.argb(42, Color.red(c1), Color.green(c1), Color.blue(c1));
        int tint2 = Color.argb(28, Color.red(c2), Color.green(c2), Color.blue(c2));
        GradientDrawable gd = new GradientDrawable(DJ_CORNERS[cornerIdx % DJ_CORNERS.length], new int[]{blend(bg, tint1), bg, blend(bg, tint2)});
        gd.setStroke(dp(strokeDp), c1);
        gd.setCornerRadius(dp(6));
        return gd;
    }

    private int blend(int base, int overlay) {
        float a = Color.alpha(overlay) / 255f;
        int r = (int) (Color.red(base) * (1 - a) + Color.red(overlay) * a);
        int g = (int) (Color.green(base) * (1 - a) + Color.green(overlay) * a);
        int b = (int) (Color.blue(base) * (1 - a) + Color.blue(overlay) * a);
        return Color.rgb(r, g, b);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (toneGen != null) try { toneGen.release(); } catch (Exception ignored) {}
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (sessions[i] != null) try { sessions[i].close(); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }
}
