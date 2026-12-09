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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
import java.util.Date;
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

    private final String[] slotEmails = new String[MAX_SLOTS];
    private final PersonaHardwareEngine.ProfileSpec[] slotProfiles = new PersonaHardwareEngine.ProfileSpec[MAX_SLOTS];
    private final boolean[] slotSaved = new boolean[MAX_SLOTS];
    private final boolean[] slotRecording = new boolean[MAX_SLOTS];
    private final String[] lastDiag = new String[MAX_SLOTS];

    private WebExtension bridgeExt;
    private int activeGrid = 4;
    private int activeSlot = 0;
    private int focusedSlot = -1;
    private int minDelayMs = 1000;
    private int maxDelayMs = 2100;
    private boolean batteryLite = true;
    private boolean legacy0000 = false;
    private String startupUrl = "https://x.com/i/flow/signup";
    private int pulseIdx = 0;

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

        // 1. Header Bar
        headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(dp(8), dp(6), dp(8), dp(6));
        headerBar.setBackground(borderBox("#0B1120", NEON[0], 2));

        TextView brand = new TextView(this);
        brand.setText("💵 X Maker 1.0");
        brand.setTextColor(Color.BLACK);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        brand.setTypeface(null, 1);
        brand.setPadding(dp(8), dp(5), dp(8), dp(5));
        brand.setBackground(pill("#FFD700", 8));
        headerBar.addView(brand);

        motiveBanner = new TextView(this);
        motiveBanner.setText(PersonaHardwareEngine.nextMotivation());
        motiveBanner.setTextColor(Color.parseColor("#F8FAFC"));
        motiveBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        motiveBanner.setPadding(dp(8), 0, dp(6), 0);
        motiveBanner.setMaxLines(2);
        motiveBanner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        motiveBanner.setOnClickListener(v -> {
            tick();
            motiveBanner.setText(PersonaHardwareEngine.nextMotivation());
        });
        headerBar.addView(motiveBanner);

        headerBar.addView(bigChip("⚙️ JSON SETTINGS", "#FFD700", Color.BLACK, v -> showJsonSettingsDialog(0)));
        root.addView(headerBar);

        // 2. Ergonomic Big-Button Action Bar
        HorizontalScrollView barScroll = new HorizontalScrollView(this);
        barScroll.setHorizontalScrollBarEnabled(false);
        barScroll.setBackgroundColor(Color.parseColor("#0F172A"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(6), dp(5), dp(6), dp(5));

        row.addView(bigChip("✉️ Mails", "#10B981", Color.BLACK, v -> showMailsDialog()));
        row.addView(bigChip("▶️ Play All", "#38BDF8", Color.BLACK, v -> playMacroAll()));
        row.addView(bigChip("📦 Copy U:P:T", "#A855F7", Color.WHITE, v -> copyAll(true)));
        row.addView(bigChip("📊 Vault", "#EC4899", Color.WHITE, v -> showVaultDialog()));
        row.addView(bigChip("2G", "#1E293B", Color.WHITE, v -> { focusedSlot = -1; setGrid(2); }));
        row.addView(bigChip("4G", "#1E293B", Color.WHITE, v -> { focusedSlot = -1; setGrid(4); }));
        row.addView(bigChip("♻️ Wipe All", "#DC2626", Color.WHITE, v -> {
            for (int i = 0; i < activeGrid; i++) wipeSlot(i, false);
            toast("♻️ Active Slots Wiped & New Personas Ready!");
        }));

        barScroll.addView(row);
        root.addView(barScroll);

        // 3. Status Telemetry Line
        statusLine = new TextView(this);
        statusLine.setTextColor(Color.parseColor("#00FF9D"));
        statusLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        statusLine.setPadding(dp(8), dp(3), dp(8), dp(3));
        statusLine.setBackgroundColor(Color.parseColor("#080D18"));
        root.addView(statusLine);

        // 4. Multi-Slot Grid + Logs Button
        FrameLayout center = new FrameLayout(this);
        center.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        gridContainer = new GridLayout(this);
        gridContainer.setBackgroundColor(Color.parseColor("#02040A"));
        center.addView(gridContainer, new FrameLayout.LayoutParams(-1, -1));

        Button btnLog = bigChip("🐞 Logs", "#DC2626", Color.WHITE, v -> showLogsDialog());
        FrameLayout.LayoutParams logLp = new FrameLayout.LayoutParams(-2, -2);
        logLp.gravity = Gravity.BOTTOM | Gravity.END;
        logLp.setMargins(0, 0, dp(8), dp(8));
        center.addView(btnLog, logLp);

        root.addView(center);
        setContentView(root);

        for (int i = 0; i < MAX_SLOTS; i++) {
            slotEmails[i] = "";
            slotProfiles[i] = PersonaHardwareEngine.nextUnique();
            lastDiag[i] = "Slot ready.";
            createSlotCard(i);
        }

        setGrid(activeGrid);
        startCalmPulse();
    }

    private void applyParsedConfig() {
        try {
            JSONObject cfg = new JSONObject(vault.getJson("config.json"));
            activeGrid = Math.max(1, Math.min(MAX_SLOTS, cfg.optInt("gridCount", 4)));
            minDelayMs = Math.max(300, cfg.optInt("minDelayMs", 1000));
            maxDelayMs = Math.max(minDelayMs + 200, cfg.optInt("maxDelayMs", 2100));
            batteryLite = cfg.optBoolean("batteryLiteMode", true);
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
                        toast("📋 Copied U:P:T -> " + finalUser);
                    } else {
                        toast("💰 Saved #" + total + " -> " + finalUser);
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

        // Big, Comfortable Slot Toolbar (36dp height buttons -> zero mis-taps!)
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.parseColor("#0B1120"));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        bar.setGravity(Gravity.CENTER_VERTICAL);

        TextView badge = new TextView(this);
        badge.setText("S" + (i + 1));
        badge.setTextColor(Color.parseColor("#00FF9D"));
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        badge.setTypeface(null, 1);
        badge.setSingleLine(true);
        badge.setEllipsize(TextUtils.TruncateAt.END);
        badge.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.3f));
        badge.setOnClickListener(v -> { tick(); selectSlot(i); });
        bar.addView(badge);

        // Large Record / Save Macro Button
        bar.addView(slotBtn("🔴", "#450A0A", "#FCA5A5", 0.9f, v -> {
            selectSlot(i);
            TextView tv = (TextView) v;
            if (!slotRecording[i]) {
                slotRecording[i] = true;
                tv.setText("⏹");
                tv.setBackground(pill("#7F1D1D", 6));
                sendCmd(i, "START_REC", null);
                toast("🔴 S" + (i + 1) + " Recording! এবার হাত দিয়ে ১টা অ্যাকাউন্ট খোলো, শেষে ⏹ চাপো।");
            } else {
                slotRecording[i] = false;
                tv.setText("🔴");
                tv.setBackground(pill("#450A0A", 6));
                sendCmd(i, "STOP_REC", null);
            }
        }));

        // Large Play Macro Button
        bar.addView(slotBtn("▶️", "#0C4A6E", "#38BDF8", 0.9f, v -> {
            selectSlot(i);
            playMacroSlot(i, true);
        }));

        // Large Copy U:P:T Button
        bar.addView(slotBtn("📋", "#3B0764", "#D8B4FE", 0.9f, v -> {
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

        // Large Wipe Button
        bar.addView(slotBtn("♻️", "#7F1D1D", "#FCA5A5", 0.9f, v -> wipeSlot(i, true)));

        // Large Fullscreen Toggle Button
        bar.addView(slotBtn("⛶", "#713F12", "#FDE047", 0.9f, v -> {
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
                .useTrackingProtection(false)
                .build();

        GeckoSession s = new GeckoSession(settings);
        // Deep-Link Blocker: Blocks twitter:// & intent:// so X never opens the installed Twitter app!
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
        if (notify) toast("♻️ S" + (i + 1) + " Wiped + New Persona Ready!");
    }

    private void pushStateToSlot(int i) {
        try {
            JSONObject msg = new JSONObject();
            msg.put("profile", buildProfileJson(i));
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
            JSONObject macroObj = new JSONObject(vault.getJson("macro_flow.json"));
            JSONArray steps = macroObj.optJSONArray("steps");
            JSONObject cfg = new JSONObject();
            cfg.put("minDelayMs", minDelayMs);
            cfg.put("maxDelayMs", maxDelayMs);

            JSONObject msg = new JSONObject();
            msg.put("steps", steps);
            msg.put("profile", buildProfileJson(i));
            msg.put("cfg", cfg);
            msg.put("rules", new JSONObject(vault.getJson("rules.json")));
            sendCmd(i, "PLAY_MACRO", msg);
            if (notify) toast("▶️ S" + (i + 1) + " Macro Started!");
        } catch (Exception e) {
            toast("⚠️ Invalid macro_flow.json syntax!");
        }
    }

    private void playMacroAll() {
        int c = 0;
        for (int i = 0; i < activeGrid; i++) {
            if (!slotEmails[i].isEmpty()) {
                final int idx = i;
                handler.postDelayed(() -> playMacroSlot(idx, false), (long) (c * (900 + Math.random() * 1100)));
                c++;
            }
        }
        toast(c == 0 ? "⚠️ আগে ✉️ Mails বাটনে ইমেইল বসাও!" : "▶️ Playing Macro on " + c + " slots!");
    }

    private void sendCmd(int i, String cmd, JSONObject extra) {
        try {
            if (slotPorts[i] != null) {
                JSONObject p = extra != null ? extra : new JSONObject();
                p.put("cmd", cmd);
                p.put("slotIdx", i);
                p.put("isActive", i == activeSlot);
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
    // 3-JSON LIVE CUSTOMIZATION EDITOR (config.json, macro_flow.json, rules.json)
    // =========================================================================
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
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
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
            Button btn = bigChip(files[i], i == tab ? "#FFD700" : "#1E293B", i == tab ? Color.BLACK : Color.WHITE, v -> {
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

    private void showVaultDialog() {
        JSONArray arr = vault.getAccounts();
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("💰 X Maker 1.0 Vault (" + arr.length() + " Accounts)");
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setPadding(dp(12), dp(12), dp(12), dp(12));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        StringBuilder sb = new StringBuilder();
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) {
                String p = legacy0000 ? "0000" : o.optString("password");
                sb.append("#").append(i + 1).append(" [").append(o.optString("slot")).append("] ")
                  .append(o.optString("username")).append(":").append(p).append(":").append(o.optString("auth_token")).append("\n\n");
            }
        }
        tv.setText(sb.length() == 0 ? "No accounts saved yet." : sb.toString());
        sv.addView(tv);
        b.setView(sv);
        b.setPositiveButton("📋 Copy All U:P:T", (d, w) -> copyAll(true));
        b.setNegativeButton("Close", null);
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
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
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

    // Calm 850ms pulse (zero battery drain / thermal throttling on Realme C55 & Note 50)
    private void startCalmPulse() {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                pulseIdx++;
                String c = NEON[pulseIdx % NEON.length];
                headerBar.setBackground(borderBox("#0B1120", c, 2));
                statusLine.setTextColor(Color.parseColor(c));
                handler.postDelayed(this, 850L);
            }
        }, 850L);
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

    private Button bigChip(String txt, String bg, int fg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        b.setAllCaps(false);
        b.setPadding(dp(11), dp(6), dp(11), dp(6));
        b.setMinimumHeight(0);
        b.setMinHeight(dp(36));
        b.setBackground(pill(bg, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(3), dp(2), dp(3), dp(2));
        b.setLayoutParams(lp);
        attachAnim(b);
        b.setOnClickListener(v -> { tick(); l.onClick(v); });
        return b;
    }

    private TextView slotBtn(String txt, String bg, String fg, float w, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor(fg));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(null, 1);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(4), dp(6), dp(4), dp(6));
        tv.setMinHeight(dp(34));
        tv.setBackground(pill(bg, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, w);
        lp.setMargins(dp(2), 0, dp(2), 0);
        tv.setLayoutParams(lp);
        attachAnim(tv);
        tv.setOnClickListener(v -> { tick(); l.onClick(v); });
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
