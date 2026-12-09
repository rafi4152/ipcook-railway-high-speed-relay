package com.xmaker.v1;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int MAX_SLOTS = 8;
    private static final String[] DJ_NEON = {
        "#00FF9D", "#FF007F", "#FFD700", "#00E5FF", "#D500F9", "#FF3D00", "#76FF03"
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
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LinearLayout rootLayout;
    private LinearLayout headerBar;
    private LinearLayout actionStrip;
    private TextView motiveBanner;
    private TextView statusLine;
    private GridLayout gridContainer;

    private final GeckoView[] geckoViews = new GeckoView[MAX_SLOTS];
    private final GeckoSession[] sessions = new GeckoSession[MAX_SLOTS];
    private final WebExtension.Port[] slotPorts = new WebExtension.Port[MAX_SLOTS];
    private WebExtension.Port bgPort;
    private final FrameLayout[] slotCards = new FrameLayout[MAX_SLOTS];
    private final TextView[] slotBadges = new TextView[MAX_SLOTS];
    private final List<TextView>[] slotActionBtns = new ArrayList[MAX_SLOTS];

    private final String[] slotEmails = new String[MAX_SLOTS];
    private final PersonaHardwareEngine.ProfileSpec[] slotProfiles = new PersonaHardwareEngine.ProfileSpec[MAX_SLOTS];
    private final boolean[] slotSaved = new boolean[MAX_SLOTS];
    private final boolean[] slotBotOn = new boolean[MAX_SLOTS];
    private final boolean[] slotRecording = new boolean[MAX_SLOTS];
    private final int[] slotCaptchaTries = new int[MAX_SLOTS];
    private final String[] lastDiag = new String[MAX_SLOTS];

    private WebExtension bridgeExt;
    private int activeGrid = 4;
    private int activeSlot = 0;
    private int focusedSlot = -1;
    private int zoomPercent = 44;
    private int slotBtnHeightDp = 28;
    private int minDelayMs = 850;
    private int maxDelayMs = 1750;
    private int djSpeedMs = 450;
    private int djGlowLevel = 85;
    private int hapticLevel = 80;
    private boolean soundEnabled = true;
    private boolean batteryLite = true;
    private boolean pulseEnabled = true;
    private boolean legacy0000 = false;
    private String startupUrl = "https://x.com/i/flow/signup";
    private int djStep = 0;

    // 36-Band Master Equalizer Values (-50..+50, 0..100, -50..+150)
    private final int[] eqValues = new int[36];

    @SuppressWarnings("unchecked")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        try { toneGen = new ToneGenerator(AudioManager.STREAM_SYSTEM, 55); } catch (Exception ignored) {}

        vault = new VaultSyncManager(this);
        initEqDefaults();
        applyParsedConfig();
        initGeckoRuntime();

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackground(make3dDjBorder("#050811", DJ_NEON[0], DJ_NEON[1], 2, 0));

        // 1. 3D DJ Lighting Header Bar
        headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(dp(5), dp(4), dp(5), dp(4));
        headerBar.setElevation(dp(6));
        headerBar.setBackground(make3dDjBorder("#0B1120", DJ_NEON[0], DJ_NEON[2], 2, 8));

        TextView brand = new TextView(this);
        brand.setText("💵 X1.0");
        brand.setTextColor(Color.BLACK);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        brand.setTypeface(null, 1);
        brand.setPadding(dp(6), dp(3), dp(6), dp(3));
        brand.setBackground(pill("#FFD700", 6));
        headerBar.addView(brand);

        motiveBanner = new TextView(this);
        motiveBanner.setText(PersonaHardwareEngine.nextMotivation());
        motiveBanner.setTextColor(Color.parseColor("#F8FAFC"));
        motiveBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        motiveBanner.setSingleLine(true);
        motiveBanner.setEllipsize(TextUtils.TruncateAt.END);
        motiveBanner.setPadding(dp(5), 0, dp(4), 0);
        motiveBanner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        motiveBanner.setOnClickListener(v -> {
            feedbackTap(true);
            motiveBanner.setText(PersonaHardwareEngine.nextMotivation());
        });
        headerBar.addView(motiveBanner);

        headerBar.addView(slimBtn("📜 Scripts", "#38BDF8", Color.BLACK, v -> showScriptsDialog()));
        headerBar.addView(slimBtn("🎛️ EQ36", "#00FF9D", Color.BLACK, v -> showEqualizer36Dialog()));
        headerBar.addView(slimBtn("⚙️ JSON", "#FFD700", Color.BLACK, v -> showJsonSettingsDialog(0)));
        rootLayout.addView(headerBar);

        // 2. Slim Action Strip
        actionStrip = new LinearLayout(this);
        actionStrip.setOrientation(LinearLayout.HORIZONTAL);
        actionStrip.setBackgroundColor(Color.parseColor("#0D1526"));
        actionStrip.setPadding(dp(3), dp(2), dp(3), dp(2));

        actionStrip.addView(stripChip("✉️ Mails", "#10B981", Color.BLACK, 1.15f, v -> showMailsDialog()));
        actionStrip.addView(stripChip("▶️ Play", "#38BDF8", Color.BLACK, 1.0f, v -> playMacroAll()));
        actionStrip.addView(stripChip("📦 U:P:T", "#A855F7", Color.WHITE, 1.0f, v -> copyAll(true)));
        actionStrip.addView(stripChip("📊 Vault", "#EC4899", Color.WHITE, 1.05f, v -> showSheetVaultDialog()));
        actionStrip.addView(stripChip("2G", "#1E293B", Color.WHITE, 0.6f, v -> { focusedSlot = -1; setGrid(2); }));
        actionStrip.addView(stripChip("4G", "#1E293B", Color.WHITE, 0.6f, v -> { focusedSlot = -1; setGrid(4); }));
        actionStrip.addView(stripChip("♻️ Wipe", "#DC2626", Color.WHITE, 0.95f, v -> {
            for (int i = 0; i < activeGrid; i++) {
                slotCaptchaTries[i] = 0;
                wipeSlot(i, false);
            }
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

        // 4. 4-Grid Workspace
        FrameLayout center = new FrameLayout(this);
        center.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        gridContainer = new GridLayout(this);
        gridContainer.setBackgroundColor(Color.parseColor("#02040A"));
        center.addView(gridContainer, new FrameLayout.LayoutParams(-1, -1));

        Button btnLog = slimBtn("🐞 Logs", "#DC2626", Color.WHITE, v -> showLogsDialog());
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
            lastDiag[i] = "Slot ready.";
            slotActionBtns[i] = new ArrayList<>();
            createSlotCard(i);
        }

        setGrid(activeGrid);
        start3dDjLightingLoop();
    }

    private void initEqDefaults() {
        int[] defs = {
            44, 28, 4, 0, 0, 10,     // 0..5: Display & Geometry
            85, 50, 100, 80, 55, 1,  // 6..11: 3D DJ Lighting & Audio
            35, 70, 5, 55, 5, 10,    // 12..17: Automation, Captcha & Follow
            0, 0, 0, 0, 0, 0,        // 18..23: Viewport Fine Offsets (-50..+50)
            50, 50, 50, 50, 50, 50,  // 24..29: Timing & Jitter Curves (0..100)
            50, 50, 50, 50, 50, 50   // 30..35: Boost & Network Tuning (-50..+150)
        };
        System.arraycopy(defs, 0, eqValues, 0, 36);
    }

    private void applyParsedConfig() {
        try {
            JSONObject cfg = new JSONObject(vault.getJson("config.json"));
            activeGrid = Math.max(1, Math.min(MAX_SLOTS, cfg.optInt("gridCount", 4)));
            zoomPercent = Math.max(25, Math.min(100, cfg.optInt("zoomPercent", 44)));
            slotBtnHeightDp = Math.max(20, Math.min(44, cfg.optInt("slotBtnHeightDp", 28)));
            minDelayMs = Math.max(300, cfg.optInt("minDelayMs", 850));
            maxDelayMs = Math.max(minDelayMs + 200, cfg.optInt("maxDelayMs", 1750));
            djSpeedMs = Math.max(150, Math.min(2000, cfg.optInt("djSpeedMs", 450)));
            djGlowLevel = Math.max(0, Math.min(100, cfg.optInt("djGlowLevel", 85)));
            hapticLevel = Math.max(0, Math.min(100, cfg.optInt("hapticLevel", 80)));
            soundEnabled = cfg.optBoolean("soundEnabled", true);
            batteryLite = cfg.optBoolean("batteryLiteMode", true);
            pulseEnabled = cfg.optBoolean("pulseEnabled", true);
            legacy0000 = cfg.optBoolean("exportLegacy0000", false);
            startupUrl = cfg.optString("startupUrl", "https://x.com/i/flow/signup");
        } catch (Exception ignored) {}
    }

    private void initGeckoRuntime() {
        if (sRuntime == null) {
            GeckoRuntimeSettings settings = new GeckoRuntimeSettings.Builder()
                    .javaScriptEnabled(true)
                    .consoleOutput(false)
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

        if ("USERNAME_LOCKED".equals(type)) {
            String exactU = json.optString("username").trim();
            if (!exactU.isEmpty()) {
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
                feedbackSuccess();
                toast("❌ S" + (slot + 1) + ": ভুল OTP মুছে দেওয়া হয়েছে—সঠিক কোড বসাও!");
            });
        } else if ("MACRO_RECORDED".equals(type)) {
            JSONArray steps = json.optJSONArray("steps");
            if (steps != null && steps.length() > 0) {
                try {
                    JSONObject macroObj = new JSONObject();
                    macroObj.put("macroName", "recorded_x_flow");
                    macroObj.put("steps", steps);
                    vault.saveJsonValidated("macro_flow.json", macroObj.toString(2));
                    handler.post(() -> {
                        feedbackSuccess();
                        toast("✅ Recorded " + steps.length() + " Steps -> Saved to macro_flow.json!");
                    });
                } catch (Exception ignored) {}
            }
        } else if ("COOKIES_CAPTURED".equals(type)) {
            String tok = json.optString("auth_token").trim();
            String ct0 = json.optString("ct0").trim();
            String uid = parseTwid(json.optString("twid").trim());
            String scraped = json.optString("username").trim();
            boolean manual = json.optBoolean("manual", false);

            PersonaHardwareEngine.ProfileSpec p = slotProfiles[slot];
            String finalUser = (!scraped.isEmpty() && !scraped.equals("null")) ? scraped : p.username;
            p.username = finalUser;
            String finalPass = legacy0000 ? "0000" : p.password;

            if (tok.length() >= 20 && (!slotSaved[slot] || manual)) {
                slotSaved[slot] = true;
                slotCaptchaTries[slot] = 0;
                int total = saveAccount(slot, finalUser, p.password, tok, ct0, uid, slotEmails[slot]);
                handler.post(() -> {
                    feedbackSuccess();
                    slotBadges[slot].setText("✅S" + (slot + 1) + ":" + finalUser);
                    if (slot == activeSlot) updateStatus();
                    if (manual) {
                        copyText(finalUser + ":" + finalPass + ":" + tok);
                        toast("📋 Exact Saved & Copied -> " + finalUser);
                    } else {
                        toast("💰 Auto-Saved #" + total + " -> @" + finalUser);
                    }
                });
            }
        } else if ("NO_TOKEN_YET".equals(type)) {
            handler.post(() -> toast("⚠️ S" + (slot + 1) + ": auth_token এখনো তৈরি হয়নি!"));
        } else if ("DIAG_REPORT".equals(type)) {
            lastDiag[activeSlot] = json.optString("diag");
            handler.post(() -> showDiagDialog(activeSlot, lastDiag[activeSlot]));
        }
    }

    // 5x Auto-Wipe Captcha Retry + Interactive Popup Prompt
    private void handleCaptchaAutoRetry(final int slot) {
        if (!slotBotOn[slot] || slotEmails[slot].isEmpty()) return;
        int maxTries = Math.max(1, eqValues[16]); // Default 5
        slotCaptchaTries[slot]++;
        if (slotCaptchaTries[slot] <= maxTries) {
            toast("🔄 S" + (slot + 1) + " Face Captcha! Auto-Reset Retry (" + slotCaptchaTries[slot] + "/" + maxTries + ")...");
            wipeSlot(slot, false);
        } else {
            feedbackSuccess();
            new AlertDialog.Builder(this)
                .setTitle("🚨 S" + (slot + 1) + " — টানা " + maxTries + " বার Face Captcha আসছে!")
                .setMessage("কোড সেন্ড হওয়ার আগেই S" + (slot + 1) + "-এ " + maxTries + " বার Face Captcha/Block ধরা পড়ছে।\n\nআরও " + maxTries + " বার অটো-রিসেট মেরে ট্রাই করতে থাকবো?")
                .setCancelable(false)
                .setPositiveButton("🔄 হ্যাঁ, আরও ট্রাই করো", (d, w) -> {
                    slotCaptchaTries[slot] = 1;
                    wipeSlot(slot, false);
                })
                .setNegativeButton("⏹ না, আপাতত থামাও", (d, w) -> {
                    slotBotOn[slot] = false;
                    sendCmd(slot, "STOP_ALL", null);
                })
                .show();
        }
    }

    private void createSlotCard(final int i) {
        FrameLayout card = new FrameLayout(this);
        card.setElevation(dp(4));
        card.setBackground(make3dDjBorder("#060913", i == activeSlot ? DJ_NEON[0] : "#1E293B", DJ_NEON[2], i == activeSlot ? 2 : 1, 6));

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
        badge.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.15f));
        badge.setOnClickListener(v -> { feedbackTap(true); selectSlot(i); });
        bar.addView(badge);

        // 1. Bot ON/OFF
        bar.addView(slotBtn(i, "🤖", "#064E3B", "#00FF9D", 0.85f, v -> {
            selectSlot(i);
            slotBotOn[i] = !slotBotOn[i];
            TextView tv = (TextView) v;
            if (slotBotOn[i]) {
                tv.setText("🤖");
                tv.setBackground(pill("#064E3B", 5));
                playMacroSlot(i, false);
                toast("🤖 S" + (i + 1) + " Bot ON");
            } else {
                tv.setText("⏸");
                tv.setBackground(pill("#334155", 5));
                sendCmd(i, "STOP_ALL", null);
                toast("⏸ S" + (i + 1) + " Bot OFF");
            }
        }));

        // 2. Macro Recorder
        bar.addView(slotBtn(i, "🔴", "#450A0A", "#FCA5A5", 0.85f, v -> {
            selectSlot(i);
            TextView tv = (TextView) v;
            if (!slotRecording[i]) {
                slotRecording[i] = true;
                tv.setText("⏹");
                tv.setBackground(pill("#7F1D1D", 5));
                sendCmd(i, "START_REC", null);
                toast("🔴 S" + (i + 1) + " Recording! হাত দিয়ে অ্যাকাউন্ট খোলো, শেষে ⏹ চাপো।");
            } else {
                slotRecording[i] = false;
                tv.setText("🔴");
                tv.setBackground(pill("#450A0A", 5));
                sendCmd(i, "STOP_REC", null);
            }
        }));

        // 3. Play Auto-Fill
        bar.addView(slotBtn(i, "▶️", "#0C4A6E", "#38BDF8", 0.85f, v -> {
            selectSlot(i);
            slotCaptchaTries[i] = 0;
            playMacroSlot(i, true);
        }));

        // 4. Manual Cookie Save & Copy Exact U:P:T
        bar.addView(slotBtn(i, "📋", "#3B0764", "#D8B4FE", 0.85f, v -> {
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

        // 5. Refresh Page
        bar.addView(slotBtn(i, "🔄", "#1E293B", "#E2E8F0", 0.85f, v -> {
            selectSlot(i);
            if (sessions[i] != null) sessions[i].reload();
            toast("🔄 S" + (i + 1) + " Reloading...");
        }));

        // 6. Deep Clear Data / Wipe Slot
        bar.addView(slotBtn(i, "♻️", "#7F1D1D", "#FCA5A5", 0.85f, v -> {
            slotCaptchaTries[i] = 0;
            wipeSlot(i, true);
        }));

        // 7. Fullscreen Toggle
        bar.addView(slotBtn(i, "⛶", "#713F12", "#FDE047", 0.85f, v -> {
            selectSlot(i);
            focusedSlot = (focusedSlot == i) ? -1 : i;
            setGrid(activeGrid);
        }));

        col.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        GeckoView gv = new GeckoView(this);
        gv.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN && activeSlot != i) selectSlot(i);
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
        GeckoSessionSettings settings = new GeckoSessionSettings.Builder()
                .contextId("xmaker_slot_" + i)
                .userAgentOverride(p.userAgent)
                .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP)
                .useTrackingProtection(false)
                .build();

        GeckoSession s = new GeckoSession(settings);
        s.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession session, LoadRequest request) {
                String u = request.uri != null ? request.uri.toLowerCase(Locale.US) : "";
                if (u.startsWith("intent:") || u.startsWith("twitter:") || u.startsWith("market:") || u.contains("play.google.com")) {
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW);
            }
        });
        s.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onPageStop(GeckoSession session, boolean success) {
                pushStateToSlot(i);
                if (!slotEmails[i].isEmpty() && !slotSaved[i] && slotBotOn[i]) {
                    playMacroSlot(i, false);
                }
            }
        });
        s.open(sRuntime);
        geckoViews[i].setSession(s);
        sessions[i] = s;
        bindSessionExt(i);
        s.loadUri(startupUrl);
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
        // Deep Clear: Clear both isolated container data AND full storage flags
        sRuntime.getStorageController().clearDataForSessionContext("xmaker_slot_" + i);
        sRuntime.getStorageController().clearData(StorageController.ClearFlags.ALL);

        ensureSession(i);
        String tag = slotEmails[i].isEmpty() ? "" : ":" + slotEmails[i].split("@")[0];
        slotBadges[i].setText("S" + (i + 1) + tag);
        updateStatus();
        if (notify) toast("♻️ S" + (i + 1) + " Deep-Cleared + New Persona!");
    }

    private void pushStateToSlot(int i) {
        try {
            JSONObject msg = new JSONObject();
            msg.put("profile", buildProfileJson(i));
            msg.put("zoomPct", zoomPercent);
            msg.put("botOn", slotBotOn[i]);
            msg.put("rules", new JSONObject(vault.getJson("rules.json")));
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
            if (notify) toast("⚠️ S" + (i + 1) + "-এ মেইল নেই! আগে ✉️ Mails দাও।");
            return;
        }
        try {
            JSONObject cfg = new JSONObject();
            cfg.put("minDelayMs", minDelayMs);
            cfg.put("maxDelayMs", maxDelayMs);

            JSONObject msg = new JSONObject();
            msg.put("profile", buildProfileJson(i));
            msg.put("zoomPct", zoomPercent);
            msg.put("botOn", slotBotOn[i]);
            msg.put("cfg", cfg);
            msg.put("rules", new JSONObject(vault.getJson("rules.json")));
            sendCmd(i, "PLAY_MACRO", msg);
            if (notify) toast("▶️ S" + (i + 1) + " Auto-Fill Started!");
        } catch (Exception ignored) {}
    }

    private void playMacroAll() {
        int c = 0;
        for (int i = 0; i < activeGrid; i++) {
            if (!slotEmails[i].isEmpty() && slotBotOn[i]) {
                slotCaptchaTries[i] = 0;
                final int idx = i;
                handler.postDelayed(() -> playMacroSlot(idx, false), (long) (c * (850 + Math.random() * 1050)));
                c++;
            }
        }
        toast(c == 0 ? "⚠️ আগে ✉️ Mails বাটনে ইমেইল বসাও!" : "▶️ Auto-Filling " + c + " slots!");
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

    private int saveAccount(int slot, String u, String p, String tok, String ct0, String uid, String mail) {
        JSONArray arr = vault.getAccounts();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && tok.equals(o.optString("auth_token"))) {
                    o.put("username", u);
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
            item.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()));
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
    // CUSTOM BOOKMARKLET & SCRIPT RUNNER / MANAGER (📜 Scripts)
    // =========================================================================
    private void showScriptsDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView head = new TextView(this);
        head.setText("📜 CUSTOM BOOKMARKLETS & EXTENSION SCRIPTS");
        head.setTextColor(Color.parseColor("#38BDF8"));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        head.setTypeface(null, 1);
        box.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding(0, dp(6), 0, dp(6));

        try {
            JSONObject rootObj = new JSONObject(vault.getJson("scripts.json"));
            JSONArray scripts = rootObj.optJSONArray("scripts");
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

                    TextView tvName = new TextView(this);
                    tvName.setText(sc.optString("name"));
                    tvName.setTextColor(Color.WHITE);
                    tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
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
                        toast("🚀 Ran Script on All " + activeGrid + " Slots!");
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
    private void showEqualizer36Dialog() {
        final String[] names = {
            "01. X Interface Zoom (%)", "02. Slot Button Height (dp)", "03. Active Grid Count", "04. Card Corner Radius", "05. Border Glow Width", "06. Top Bar Compactness",
            "07. 3D DJ Glow Intensity", "08. DJ Color Cycle Speed", "09. Sound Volume Level", "10. Haptic Vibration Power", "11. 3D Card Elevation", "12. Neon Corner Shift",
            "13. Min Step Delay (x25ms)", "14. Max Step Delay (x25ms)", "15. Min Topics Target", "16. Max Follow Target", "17. Captcha Max Retries", "18. Max Topics Random",
            "19. Viewport X-Offset", "20. Viewport Y-Offset", "21. Font Scale Bias", "22. Touch Tap X-Jitter", "23. Touch Tap Y-Jitter", "24. Scroll Momentum Bias",
            "25. Pre-Send Wait Curve", "26. OTP Poll Frequency", "27. Topic Tap Rhythm", "28. Follow Burst Cadence", "29. Cookie Harvest Rate", "30. Battery Throttle Guard",
            "31. Auto-Resume Aggression", "32. DOM Mutation Sensitivity", "33. React Input Dispatch Gain", "34. Scroll Step Amplitude", "35. Anti-Stall Watchdog", "36. Turbo Parallel Offset"
        };
        // Mode: 0 = 0..100, 1 = -50..+50, 2 = -50..+150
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
        title.setText("🎛️ 36-BAND 3D MASTER EQUALIZER (-50..+150)");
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
                cfg.put("djGlowLevel", djGlowLevel);
                cfg.put("djSpeedMs", djSpeedMs);
                cfg.put("hapticLevel", hapticLevel);
                cfg.put("minDelayMs", minDelayMs);
                cfg.put("maxDelayMs", maxDelayMs);
                vault.saveJsonValidated("config.json", cfg.toString(2));

                JSONObject rules = new JSONObject(vault.getJson("rules.json"));
                rules.put("minTopics", Math.max(3, eqValues[14]));
                rules.put("maxTopics", Math.max(5, eqValues[17]));
                rules.put("followTarget", Math.max(10, eqValues[15]));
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
            zoomPercent = Math.max(25, Math.min(100, val));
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
        } else if (idx == 6) {
            djGlowLevel = Math.max(0, Math.min(100, val));
        } else if (idx == 7) {
            djSpeedMs = Math.max(150, 1200 - (val * 10));
        } else if (idx == 8) {
            soundEnabled = val > 0;
        } else if (idx == 9) {
            hapticLevel = Math.max(0, Math.min(100, val));
        } else if (idx == 12) {
            minDelayMs = Math.max(300, val * 25);
        } else if (idx == 13) {
            maxDelayMs = Math.max(minDelayMs + 200, val * 25);
        }
    }

    private void applySlotButtonSizeLive() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (slotActionBtns[i] == null) continue;
            for (TextView tv : slotActionBtns[i]) {
                tv.setMinHeight(dp(slotBtnHeightDp));
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(9f, slotBtnHeightDp * 0.38f));
            }
        }
    }

    // =========================================================================
    // GOOGLE SHEETS-STYLE MULTI-SELECT VAULT TABLE (📊 Vault)
    // =========================================================================
    private void showSheetVaultDialog() {
        final JSONArray arr = vault.getAccounts();
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("📊 Google Sheets Vault (" + arr.length() + " Exact Accounts)");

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
        final String[] files = {"config.json", "macro_flow.json", "rules.json", "scripts.json"};
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(10), dp(10), dp(10), dp(10));

        TextView title = new TextView(this);
        title.setText("⚙️ LIVE 4-JSON ENGINE (/Download/XMaker_Vault/)");
        title.setTextColor(Color.parseColor("#FFD700"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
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
                    tBtns[k].setBackground(pill(k == idx ? "#FFD700" : "#1E293B", 8));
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
                toast("✅ " + targetFile + " Validated & Synced Live!");
            } else {
                feedbackSuccess();
                toast("❌ JSON Syntax Error in " + targetFile + "! আগের সেটিংস সুরক্ষিত আছে।");
            }
        });
        b.setNeutralButton("♻️ Reset Default", (d, w) -> {
            String targetFile = files[curTab[0]];
            String def = "config.json".equals(targetFile) ? VaultSyncManager.defaultConfigJson()
                    : ("macro_flow.json".equals(targetFile) ? VaultSyncManager.defaultMacroJson()
                    : ("scripts.json".equals(targetFile) ? VaultSyncManager.defaultScriptsJson() : VaultSyncManager.defaultRulesJson()));
            vault.saveJsonValidated(targetFile, def);
            applyParsedConfig();
            toast("♻️ " + targetFile + " Reset to Safe Default!");
        });
        b.setNegativeButton("Close", null);
        b.show();
    }

    private void showMailsDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("✉️ Bulk Emails (1 per line)");
        EditText et = new EditText(this);
        et.setMinLines(4);
        StringBuilder sb = new StringBuilder();
        for (String e : slotEmails) if (!e.isEmpty()) sb.append(e).append("\n");
        et.setText(sb.toString().trim());
        b.setView(et);
        b.setPositiveButton("🚀 Save & Play All", (d, w) -> {
            int idx = 0;
            for (String line : et.getText().toString().split("\\r?\\n")) {
                String m = line.trim();
                if (m.contains("@") && idx < MAX_SLOTS) {
                    slotEmails[idx] = m;
                    slotSaved[idx] = false;
                    slotCaptchaTries[idx] = 0;
                    slotProfiles[idx] = PersonaHardwareEngine.nextUnique();
                    slotBadges[idx].setText("S" + (idx + 1) + ":" + m.split("@")[0]);
                    idx++;
                }
            }
            updateStatus();
            if (idx > 0) playMacroAll();
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void showLogsDialog() {
        sendCmd(activeSlot, "REQUEST_DIAG", null);
        handler.postDelayed(() -> showDiagDialog(activeSlot, lastDiag[activeSlot]), 250);
    }

    private void showDiagDialog(int slot, String body) {
        PersonaHardwareEngine.ProfileSpec p = slotProfiles[slot];
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("🐞 S" + (slot + 1) + " Logs (" + p.deviceModel + ")");
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setPadding(dp(12), dp(12), dp(12), dp(12));
        tv.setText("Exact User: " + p.username + ":" + p.password + "\nMail: " + slotEmails[slot] + "\n\n" + body);
        sv.addView(tv);
        b.setView(sv);
        b.setPositiveButton("▶️ Play Slot", (d, w) -> playMacroSlot(slot, true));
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
        for (int k = 0; k < MAX_SLOTS; k++) {
            if (slotCards[k] != null) {
                slotCards[k].setBackground(make3dDjBorder("#060913", k == activeSlot ? DJ_NEON[0] : "#1E293B", DJ_NEON[2], k == activeSlot ? 2 : 1, 6));
            }
            sendCmd(k, "SYNC_STATE", null);
        }
        updateStatus();
    }

    private void updateStatus() {
        PersonaHardwareEngine.ProfileSpec p = slotProfiles[activeSlot];
        String m = slotEmails[activeSlot].isEmpty() ? "NoMail" : slotEmails[activeSlot];
        statusLine.setText("S" + (activeSlot + 1) + " | @" + p.username + ":" + p.password + " | " + p.deviceModel + " | " + m);
    }

    // 3D Modern Corner-to-Corner Wedding DJ Lighting Engine
    private void start3dDjLightingLoop() {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (pulseEnabled && djGlowLevel > 0) {
                    djStep++;
                    String c1 = DJ_NEON[djStep % DJ_NEON.length];
                    String c2 = DJ_NEON[(djStep + 2) % DJ_NEON.length];
                    String c3 = DJ_NEON[(djStep + 4) % DJ_NEON.length];
                    int cornerIdx = djStep % DJ_CORNERS.length;

                    rootLayout.setBackground(make3dDjBorder("#050811", c1, c2, 2, cornerIdx));
                    headerBar.setBackground(make3dDjBorder("#0B1120", c2, c3, 2, (cornerIdx + 1) % 4));
                    statusLine.setTextColor(Color.parseColor(c1));
                    if (slotCards[activeSlot] != null) {
                        slotCards[activeSlot].setBackground(make3dDjBorder("#060913", c1, c3, 2, (cornerIdx + 2) % 4));
                    }
                }
                handler.postDelayed(this, Math.max(150L, (long) djSpeedMs));
            }
        }, 450L);
    }

    private void feedbackTap(boolean withSound) {
        try {
            if (hapticLevel > 0 && vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(18, Math.max(20, (hapticLevel * 255) / 100)));
            }
            if (withSound && soundEnabled && toneGen != null) {
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 35);
            }
        } catch (Exception ignored) {}
    }

    private void feedbackSuccess() {
        try {
            if (hapticLevel > 0 && vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 45, 65, 55}, -1));
            }
            if (soundEnabled && toneGen != null) {
                toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 85);
            }
        } catch (Exception ignored) {}
    }

    private void attach3dAnim(View v) {
        v.setElevation(dp(4));
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.91f).scaleY(0.91f).translationZ(dp(1)).setDuration(70).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).translationZ(dp(4)).setDuration(110).start();
            }
            return false;
        });
    }

    private Button stripChip(String txt, String bg, int fg, float weight, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setPadding(dp(3), dp(2), dp(3), dp(2));
        b.setMinimumHeight(0);
        b.setMinHeight(dp(28));
        b.setBackground(pill(bg, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, weight);
        lp.setMargins(dp(1), 0, dp(1), 0);
        b.setLayoutParams(lp);
        attach3dAnim(b);
        b.setOnClickListener(v -> { feedbackTap(true); l.onClick(v); });
        return b;
    }

    private Button slimBtn(String txt, String bg, int fg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        b.setAllCaps(false);
        b.setPadding(dp(6), dp(3), dp(6), dp(3));
        b.setMinimumHeight(0);
        b.setMinHeight(dp(28));
        b.setBackground(pill(bg, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(2), 0, dp(2), 0);
        b.setLayoutParams(lp);
        attach3dAnim(b);
        b.setOnClickListener(v -> { feedbackTap(true); l.onClick(v); });
        return b;
    }

    private TextView slotBtn(int slotIdx, String txt, String bg, String fg, float w, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor(fg));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(9f, slotBtnHeightDp * 0.38f));
        tv.setTypeface(null, 1);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(2), dp(2), dp(2), dp(2));
        tv.setMinHeight(dp(slotBtnHeightDp));
        tv.setBackground(pill(bg, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, w);
        lp.setMargins(dp(1), 0, dp(1), 0);
        tv.setLayoutParams(lp);
        attach3dAnim(tv);
        tv.setOnClickListener(v -> { feedbackTap(true); l.onClick(v); });
        slotActionBtns[slotIdx].add(tv);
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

    private GradientDrawable pill(String hex, int r) {
        int base = Color.parseColor(hex);
        int hi = Color.argb(255, Math.min(255, Color.red(base) + 25), Math.min(255, Color.green(base) + 25), Math.min(255, Color.blue(base) + 25));
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{hi, base});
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
