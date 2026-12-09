package com.xmaker.v1;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
import org.mozilla.geckoview.WebExtension;

import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int MAX_SLOTS = 8;
    private static final String[] NEON = {"#00FF9D", "#FFD700", "#38BDF8", "#C084FC"};
    private static GeckoRuntime sRuntime;

    private VaultSyncManager vault;
    private Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LinearLayout headerBar;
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
    private final String[] lastDiag = new String[MAX_SLOTS];

    private WebExtension bridgeExt;
    private int activeGrid = 4;
    private int activeSlot = 0;
    private int focusedSlot = -1;
    private int zoomPercent = 44;
    private int slotBtnHeightDp = 28;
    private int minDelayMs = 850;
    private int maxDelayMs = 1750;
    private boolean batteryLite = true;
    private boolean pulseEnabled = true;
    private boolean legacy0000 = false;
    private String startupUrl = "https://x.com/i/flow/signup";
    private int pulseIdx = 0;

    @SuppressWarnings("unchecked")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        vault = new VaultSyncManager(this);
        applyParsedConfig();
        initGeckoRuntime();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#060913"));

        // 1. Ultra-Slim Header Bar (Gives ~88% screen height to the 4 X Grids!)
        headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(dp(5), dp(3), dp(5), dp(3));
        headerBar.setBackground(borderBox("#0B1120", NEON[0], 1));

        TextView brand = new TextView(this);
        brand.setText("💵 X1.0");
        brand.setTextColor(Color.BLACK);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        brand.setTypeface(null, 1);
        brand.setPadding(dp(5), dp(3), dp(5), dp(3));
        brand.setBackground(pill("#FFD700", 6));
        headerBar.addView(brand);

        motiveBanner = new TextView(this);
        motiveBanner.setText(PersonaHardwareEngine.nextMotivation());
        motiveBanner.setTextColor(Color.parseColor("#E2E8F0"));
        motiveBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        motiveBanner.setSingleLine(true);
        motiveBanner.setEllipsize(TextUtils.TruncateAt.END);
        motiveBanner.setPadding(dp(5), 0, dp(4), 0);
        motiveBanner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        motiveBanner.setOnClickListener(v -> {
            tick();
            motiveBanner.setText(PersonaHardwareEngine.nextMotivation());
        });
        headerBar.addView(motiveBanner);

        // Mobile Equalizer UI Settings + JSON Editor side-by-side
        headerBar.addView(slimBtn("🎛️ EQ", "#00FF9D", Color.BLACK, v -> showEqualizerDialog()));
        headerBar.addView(slimBtn("⚙️ JSON", "#FFD700", Color.BLACK, v -> showJsonSettingsDialog(0)));
        root.addView(headerBar);

        // 2. Single Compact Action Strip (Maximizes 4-Grid Workspace!)
        LinearLayout actionStrip = new LinearLayout(this);
        actionStrip.setOrientation(LinearLayout.HORIZONTAL);
        actionStrip.setBackgroundColor(Color.parseColor("#0F172A"));
        actionStrip.setPadding(dp(3), dp(2), dp(3), dp(2));

        actionStrip.addView(stripChip("✉️ Mails", "#10B981", Color.BLACK, 1.15f, v -> showMailsDialog()));
        actionStrip.addView(stripChip("▶️ Play", "#38BDF8", Color.BLACK, 1.05f, v -> playMacroAll()));
        actionStrip.addView(stripChip("📦 U:P:T", "#A855F7", Color.WHITE, 1.0f, v -> copyAll(true)));
        actionStrip.addView(stripChip("📊 Vault", "#EC4899", Color.WHITE, 1.05f, v -> showSheetVaultDialog()));
        actionStrip.addView(stripChip("2G", "#1E293B", Color.WHITE, 0.65f, v -> { focusedSlot = -1; setGrid(2); }));
        actionStrip.addView(stripChip("4G", "#1E293B", Color.WHITE, 0.65f, v -> { focusedSlot = -1; setGrid(4); }));
        actionStrip.addView(stripChip("♻️ Wipe", "#DC2626", Color.WHITE, 0.95f, v -> {
            for (int i = 0; i < activeGrid; i++) wipeSlot(i, false);
            toast("♻️ Active Slots Wiped!");
        }));
        root.addView(actionStrip);

        // 3. Slim Status Line
        statusLine = new TextView(this);
        statusLine.setTextColor(Color.parseColor("#00FF9D"));
        statusLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        statusLine.setSingleLine(true);
        statusLine.setPadding(dp(6), dp(1), dp(6), dp(1));
        statusLine.setBackgroundColor(Color.parseColor("#080D18"));
        root.addView(statusLine);

        // 4. Large 4-Grid X Workspace + Floating Logs Button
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

        root.addView(center);
        setContentView(root);

        for (int i = 0; i < MAX_SLOTS; i++) {
            slotEmails[i] = "";
            slotProfiles[i] = PersonaHardwareEngine.nextUnique();
            slotBotOn[i] = true;
            lastDiag[i] = "Slot ready.";
            slotActionBtns[i] = new ArrayList<>();
            createSlotCard(i);
        }

        setGrid(activeGrid);
        startCalmPulse();
    }

    private void applyParsedConfig() {
        try {
            JSONObject cfg = new JSONObject(vault.getJson("config.json"));
            activeGrid = Math.max(1, Math.min(MAX_SLOTS, cfg.optInt("gridCount", 4)));
            zoomPercent = Math.max(25, Math.min(100, cfg.optInt("zoomPercent", 44)));
            slotBtnHeightDp = Math.max(20, Math.min(44, cfg.optInt("slotBtnHeightDp", 28)));
            minDelayMs = Math.max(300, cfg.optInt("minDelayMs", 850));
            maxDelayMs = Math.max(minDelayMs + 200, cfg.optInt("maxDelayMs", 1750));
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
        int sIdx = json.optInt("slotIdx", activeSlot);
        if (sIdx < 0 || sIdx >= MAX_SLOTS) sIdx = activeSlot;
        final int slot = sIdx;

        if ("OTP_CLEARED".equals(type)) {
            handler.post(() -> {
                doubleTick();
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
                        doubleTick();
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
            String finalPass = legacy0000 ? "0000" : p.password;

            if (tok.length() >= 20 && (!slotSaved[slot] || manual)) {
                slotSaved[slot] = true;
                int total = saveAccount(slot, finalUser, p.password, tok, ct0, uid, slotEmails[slot]);
                handler.post(() -> {
                    doubleTick();
                    slotBadges[slot].setText("✅S" + (slot + 1) + ":" + finalUser);
                    if (manual) {
                        copyText(finalUser + ":" + finalPass + ":" + tok);
                        toast("📋 Saved & Copied U:P:T -> " + finalUser);
                    } else {
                        toast("💰 Auto-Saved #" + total + " -> " + finalUser);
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

    private void createSlotCard(final int i) {
        FrameLayout card = new FrameLayout(this);
        card.setBackground(borderBox("#060913", i == activeSlot ? NEON[0] : "#1E293B", i == activeSlot ? 2 : 1));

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
        badge.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.1f));
        badge.setOnClickListener(v -> { tick(); selectSlot(i); });
        bar.addView(badge);

        // 1. Bot ON/OFF Toggle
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

        // 2. Record / Save Macro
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
            playMacroSlot(i, true);
        }));

        // 4. Manual Cookie Save & Copy U:P:T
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

        // 6. Clear Data / Wipe Slot
        bar.addView(slotBtn(i, "♻️", "#7F1D1D", "#FCA5A5", 0.85f, v -> wipeSlot(i, true)));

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
        if (sessions[i] != null) {
            try { sessions[i].close(); } catch (Exception ignored) {}
            sessions[i] = null;
        }
        sRuntime.getStorageController().clearDataForSessionContext("xmaker_slot_" + i);
        ensureSession(i);
        String tag = slotEmails[i].isEmpty() ? "" : ":" + slotEmails[i].split("@")[0];
        slotBadges[i].setText("S" + (i + 1) + tag);
        updateStatus();
        if (notify) toast("♻️ S" + (i + 1) + " Data Cleared + New Persona!");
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
                if (o != null && tok.equals(o.optString("auth_token"))) return arr.length();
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
        toast("📦 Copied " + arr.length() + " accounts!");
    }

    // =========================================================================
    // MOBILE EQUALIZER-STYLE UI SETTINGS PANEL (🎛️ EQ)
    // =========================================================================
    private void showEqualizerDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView head = new TextView(this);
        head.setText("🎛️ MOBILE UI EQUALIZER (Live Real-Time Control)");
        head.setTextColor(Color.parseColor("#00FF9D"));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        head.setTypeface(null, 1);
        box.addView(head);

        // Slider 1: X Interface Zoom (25% - 100%)
        final TextView lblZoom = makeEqLabel("🔍 X Interface Zoom: " + zoomPercent + "%");
        box.addView(lblZoom);
        SeekBar sbZoom = new SeekBar(this);
        sbZoom.setMax(75); // 25..100
        sbZoom.setProgress(zoomPercent - 25);
        sbZoom.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                zoomPercent = 25 + progress;
                lblZoom.setText("🔍 X Interface Zoom: " + zoomPercent + "%");
                for (int i = 0; i < activeGrid; i++) {
                    try {
                        JSONObject m = new JSONObject();
                        m.put("zoomPct", zoomPercent);
                        sendCmd(i, "SET_ZOOM", m);
                    } catch (Exception ignored) {}
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(sbZoom);

        // Slider 2: Slot Button Size (20dp - 44dp)
        final TextView lblBtn = makeEqLabel("🔘 Slot Button Height: " + slotBtnHeightDp + "dp");
        box.addView(lblBtn);
        SeekBar sbBtn = new SeekBar(this);
        sbBtn.setMax(24); // 20..44
        sbBtn.setProgress(slotBtnHeightDp - 20);
        sbBtn.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                slotBtnHeightDp = 20 + progress;
                lblBtn.setText("🔘 Slot Button Height: " + slotBtnHeightDp + "dp");
                applySlotButtonSizeLive();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(sbBtn);

        // Slider 3: Grid Screen Count (1, 2, 4, 6, 8)
        final int[] grids = {1, 2, 4, 6, 8};
        int curGIdx = 2;
        for (int k = 0; k < grids.length; k++) if (grids[k] == activeGrid) curGIdx = k;
        final TextView lblGrid = makeEqLabel("🧩 Active Grid Screens: " + activeGrid + "-Grid");
        box.addView(lblGrid);
        SeekBar sbGrid = new SeekBar(this);
        sbGrid.setMax(4);
        sbGrid.setProgress(curGIdx);
        sbGrid.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int g = grids[progress];
                lblGrid.setText("🧩 Active Grid Screens: " + g + "-Grid");
                focusedSlot = -1;
                setGrid(g);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(sbGrid);

        // Slider 4: Auto-Fill Step Delay (400ms - 3000ms)
        final TextView lblSpd = makeEqLabel("⚡ Step Delay Speed: " + minDelayMs + "ms - " + maxDelayMs + "ms");
        box.addView(lblSpd);
        SeekBar sbSpd = new SeekBar(this);
        sbSpd.setMax(26); // 400..3000
        sbSpd.setProgress(Math.max(0, (minDelayMs - 400) / 100));
        sbSpd.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                minDelayMs = 400 + (progress * 100);
                maxDelayMs = minDelayMs + 800;
                lblSpd.setText("⚡ Step Delay Speed: " + minDelayMs + "ms - " + maxDelayMs + "ms");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(sbSpd);

        sv.addView(box);
        b.setView(sv);
        b.setPositiveButton("💾 Save to JSON & Vault", (d, w) -> {
            try {
                JSONObject cfg = new JSONObject(vault.getJson("config.json"));
                cfg.put("gridCount", activeGrid);
                cfg.put("zoomPercent", zoomPercent);
                cfg.put("slotBtnHeightDp", slotBtnHeightDp);
                cfg.put("minDelayMs", minDelayMs);
                cfg.put("maxDelayMs", maxDelayMs);
                vault.saveJsonValidated("config.json", cfg.toString(2));
                toast("✅ Equalizer Settings Saved Live to config.json!");
            } catch (Exception ignored) {}
        });
        b.setNegativeButton("Close", null);
        b.show();
    }

    private TextView makeEqLabel(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor("#FFD700"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(null, 1);
        tv.setPadding(0, dp(10), 0, dp(4));
        return tv;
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
        b.setTitle("📊 Google Sheets Vault (" + arr.length() + " Accounts)");

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#090D16"));
        container.setPadding(dp(8), dp(8), dp(8), dp(8));

        final List<CheckBox> rowChecks = new ArrayList<>();

        // Top Sheet Toolbar: Select All + Delete Selected + Copy Selected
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
                if (i < rowChecks.size() && rowChecks.get(i).isChecked()) {
                    removed++;
                } else {
                    nextArr.put(arr.optJSONObject(i));
                }
            }
            if (removed == 0) {
                toast("⚠️ ডিলিট করার জন্য বাম পাশের চেকবক্স সিলেক্ট করো!");
                return;
            }
            vault.saveAccounts(nextArr, legacy0000);
            toast("🗑️ Deleted " + removed + " selected rows!");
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
            if (cnt == 0) {
                copyAll(true);
            } else {
                copyText(sb.toString().trim());
                toast("📋 Copied " + cnt + " selected U:P:T!");
            }
        }));
        container.addView(sheetBar);

        ScrollView sv = new ScrollView(this);
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout table = new LinearLayout(this);
        table.setOrientation(LinearLayout.VERTICAL);

        // Header Row
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setBackgroundColor(Color.parseColor("#1E293B"));
        hdr.setPadding(dp(4), dp(6), dp(4), dp(6));
        hdr.addView(cell("Sel", 36, true));
        hdr.addView(cell("#", 30, true));
        hdr.addView(cell("Username:Password:auth_token", 260, true));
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
            TextView tvUpt = cell(upt, 260, false);
            tvUpt.setTextColor(Color.parseColor("#00FF9D"));
            tvUpt.setOnClickListener(v -> {
                copyText(upt);
                toast("📋 Copied -> " + o.optString("username"));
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
        final String[] files = {"config.json", "macro_flow.json", "rules.json"};
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView title = new TextView(this);
        title.setText("⚙️ LIVE 3-JSON ENGINE (/Download/XMaker_Vault/)");
        title.setTextColor(Color.parseColor("#FFD700"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        title.setTypeface(null, 1);
        box.addView(title);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(0, dp(6), 0, dp(6));

        final EditText editor = new EditText(this);
        editor.setTextColor(Color.parseColor("#00FF9D"));
        editor.setBackgroundColor(Color.parseColor("#060913"));
        editor.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        editor.setMinLines(10);
        editor.setMaxLines(14);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setText(vault.getJson(files[tab]));

        final int[] curTab = {tab};
        final Button[] tBtns = new Button[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button btn = stripChip(files[i], i == tab ? "#FFD700" : "#1E293B", i == tab ? Color.BLACK : Color.WHITE, 1f, v -> {
                curTab[0] = idx;
                for (int k = 0; k < 3; k++) {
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
                doubleTick();
                toast("❌ JSON Syntax Error in " + targetFile + "! আগের সেটিংস সুরক্ষিত আছে।");
            }
        });
        b.setNeutralButton("♻️ Reset Default", (d, w) -> {
            String targetFile = files[curTab[0]];
            String def = "config.json".equals(targetFile) ? VaultSyncManager.defaultConfigJson()
                    : ("macro_flow.json".equals(targetFile) ? VaultSyncManager.defaultMacroJson() : VaultSyncManager.defaultRulesJson());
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
        tv.setText("User: " + p.username + ":" + p.password + "\nMail: " + slotEmails[slot] + "\n\n" + body);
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
            lp.setMargins(dp(1), dp(1), dp(1), dp(1));
            gridContainer.addView(c, lp);
        }
        updateStatus();
    }

    private void selectSlot(int i) {
        activeSlot = i;
        for (int k = 0; k < MAX_SLOTS; k++) {
            if (slotCards[k] != null) slotCards[k].setBackground(borderBox("#060913", k == activeSlot ? NEON[0] : "#1E293B", k == activeSlot ? 2 : 1));
            sendCmd(k, "SYNC_STATE", null);
        }
        updateStatus();
    }

    private void updateStatus() {
        PersonaHardwareEngine.ProfileSpec p = slotProfiles[activeSlot];
        String m = slotEmails[activeSlot].isEmpty() ? "NoMail" : slotEmails[activeSlot];
        statusLine.setText("S" + (activeSlot + 1) + " | " + p.username + ":" + p.password + " | " + p.deviceModel + " | " + m);
    }

    private void startCalmPulse() {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (pulseEnabled) {
                    pulseIdx++;
                    String c = NEON[pulseIdx % NEON.length];
                    headerBar.setBackground(borderBox("#0B1120", c, 1));
                    statusLine.setTextColor(Color.parseColor(c));
                }
                handler.postDelayed(this, 900L);
            }
        }, 900L);
    }

    private void tick() {
        try { if (vibrator != null && vibrator.hasVibrator()) vibrator.vibrate(VibrationEffect.createOneShot(18, 80)); }
        catch (Exception ignored) {}
    }

    private void doubleTick() {
        try { if (vibrator != null && vibrator.hasVibrator()) vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 45, 70, 50}, -1)); }
        catch (Exception ignored) {}
    }

    private void attachAnim(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) view.animate().scaleX(0.93f).scaleY(0.93f).setDuration(75).start();
            else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) view.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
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
        b.setBackground(pill(bg, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, weight);
        lp.setMargins(dp(1), 0, dp(1), 0);
        b.setLayoutParams(lp);
        attachAnim(b);
        b.setOnClickListener(v -> { tick(); l.onClick(v); });
        return b;
    }

    private Button slimBtn(String txt, String bg, int fg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        b.setAllCaps(false);
        b.setPadding(dp(7), dp(3), dp(7), dp(3));
        b.setMinimumHeight(0);
        b.setMinHeight(dp(28));
        b.setBackground(pill(bg, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(2), 0, dp(2), 0);
        b.setLayoutParams(lp);
        attachAnim(b);
        b.setOnClickListener(v -> { tick(); l.onClick(v); });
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
        tv.setBackground(pill(bg, 5));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, w);
        lp.setMargins(dp(1), 0, dp(1), 0);
        tv.setLayoutParams(lp);
        attachAnim(tv);
        tv.setOnClickListener(v -> { tick(); l.onClick(v); });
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
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(hex));
        gd.setCornerRadius(dp(r));
        return gd;
    }

    private GradientDrawable borderBox(String bg, String st, int w) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bg));
        gd.setStroke(dp(w), Color.parseColor(st));
        return gd;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (sessions[i] != null) try { sessions[i].close(); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }
}
