package com.xbulk.v1;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.WebExtension;

import java.io.File;
import java.io.FileOutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int MAX_SLOTS = 16;
    private static final String[] NEON_PALETTE = {"#00FF9D", "#FFD700", "#00E5FF", "#FF007F", "#C084FC", "#38BDF8"};
    private static GeckoRuntime sRuntime;

    private SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private LinearLayout headerBar;
    private TextView motiveBanner;
    private TextView statusLine;
    private GridLayout gridContainer;

    private final GeckoView[] geckoViews = new GeckoView[MAX_SLOTS];
    private final GeckoSession[] sessions = new GeckoSession[MAX_SLOTS];
    private final WebExtension.Port[] slotPorts = new WebExtension.Port[MAX_SLOTS];
    private WebExtension.Port backgroundPort;
    private final FrameLayout[] slotContainers = new FrameLayout[MAX_SLOTS];
    private final TextView[] slotBadges = new TextView[MAX_SLOTS];

    private final String[] slotEmails = new String[MAX_SLOTS];
    private final String[] slotPasses = new String[MAX_SLOTS];
    private final String[] slotNames = new String[MAX_SLOTS];
    private final String[] slotUsernames = new String[MAX_SLOTS];
    private final int[] slotMonth = new int[MAX_SLOTS];
    private final int[] slotDay = new int[MAX_SLOTS];
    private final int[] slotYear = new int[MAX_SLOTS];
    private final AuthenticFingerprintEngine.FingerprintSpec[] slotFPs = new AuthenticFingerprintEngine.FingerprintSpec[MAX_SLOTS];
    private final boolean[] slotBotEnabled = new boolean[MAX_SLOTS];
    private final boolean[] slotAutoSaved = new boolean[MAX_SLOTS];
    private final String[] lastDiagReport = new String[MAX_SLOTS];

    private WebExtension bridgeExtension;

    private int activeGridCount = 4;
    private int activeSlot = 0;
    private int focusedSingleSlot = -1;
    private int zoomPercent = 48;
    private int djMode = 1;
    private int djTick = 0;
    private int staggerDelayMs = 1200;
    private int cfgLikes = 4;
    private int cfgFollows = 3;
    private boolean fastGopalMode = true;
    private boolean blockHeavyAssets = true;
    private boolean batch4AlertEnabled = true;
    private boolean exportOldFormat = false;
    private String startupUrl = "https://x.com/i/flow/signup";
    private int lastWarnedBatch = 0;
    private int pendingLogoAlias = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = getSharedPreferences("xbulk_v2_vault", MODE_PRIVATE);
        loadSettingsState();
        initGeckoRuntime();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#060913"));

        // 1. Top Gold Dollar & Motivation Header
        headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(dp(8), dp(5), dp(8), dp(5));
        headerBar.setBackground(makeBorderBox("#0B1120", NEON_PALETTE[0], 2));

        TextView brandBadge = new TextView(this);
        brandBadge.setText("💵 X BULK v2");
        brandBadge.setTextColor(Color.BLACK);
        brandBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        brandBadge.setTypeface(null, 1);
        brandBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        brandBadge.setBackground(makePill("#FFD700", 8));
        headerBar.addView(brandBadge);

        motiveBanner = new TextView(this);
        motiveBanner.setText(InfiniteIdentityEngine.nextMotivation());
        motiveBanner.setTextColor(Color.parseColor("#F8FAFC"));
        motiveBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        motiveBanner.setPadding(dp(8), 0, dp(6), 0);
        motiveBanner.setMaxLines(2);
        motiveBanner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        motiveBanner.setOnClickListener(v -> motiveBanner.setText(InfiniteIdentityEngine.nextMotivation()));
        headerBar.addView(motiveBanner);

        headerBar.addView(makeChip("⚙️ SETTINGS", "#FFD700", Color.BLACK, v -> showMasterSettingsPanel(0)));
        root.addView(headerBar);

        // 2. Primary Action Bar with Checker & Custom URL Panel
        HorizontalScrollView barScroll = new HorizontalScrollView(this);
        barScroll.setHorizontalScrollBarEnabled(false);
        barScroll.setBackgroundColor(Color.parseColor("#0F172A"));
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(dp(5), dp(4), dp(5), dp(4));

        actionRow.addView(makeChip("✉️ Mails", "#10B981", Color.BLACK, v -> showMailsDialog()));
        actionRow.addView(makeChip("🚀 Fill All", "#38BDF8", Color.BLACK, v -> triggerFillAll()));
        actionRow.addView(makeChip("🧪 Checkers", "#00FF9D", Color.BLACK, v -> showCheckerAndUrlDialog()));
        actionRow.addView(makeChip("🤖 Warm All", "#F59E0B", Color.BLACK, v -> triggerWarmAll()));
        actionRow.addView(makeChip("📦 Copy U:P:T", "#A855F7", Color.WHITE, v -> copyAllSaved(true)));
        actionRow.addView(makeChip("📊 Sheet", "#EC4899", Color.WHITE, v -> showVaultSheetDialog()));
        actionRow.addView(makeChip("2G", "#1E293B", Color.WHITE, v -> { focusedSingleSlot = -1; applyGrid(2); }));
        actionRow.addView(makeChip("4G", "#1E293B", Color.WHITE, v -> { focusedSingleSlot = -1; applyGrid(4); }));
        actionRow.addView(makeChip("6G", "#1E293B", Color.WHITE, v -> { focusedSingleSlot = -1; applyGrid(6); }));
        actionRow.addView(makeChip("8G", "#1E293B", Color.WHITE, v -> { focusedSingleSlot = -1; applyGrid(8); }));
        actionRow.addView(makeChip("♻️ Reset All", "#DC2626", Color.WHITE, v -> {
            for (int i = 0; i < activeGridCount; i++) resetSlot(i, false);
            toast("♻️ Active Gecko Contexts Wiped & Rotated!");
        }));

        barScroll.addView(actionRow);
        root.addView(barScroll);

        // 3. Telemetry Line
        statusLine = new TextView(this);
        statusLine.setTextColor(Color.parseColor("#00FF9D"));
        statusLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        statusLine.setPadding(dp(8), dp(2), dp(8), dp(2));
        statusLine.setBackgroundColor(Color.parseColor("#080D18"));
        root.addView(statusLine);

        // 4. Multi-Slot Grid + Floating Logs Button
        FrameLayout centerFrame = new FrameLayout(this);
        centerFrame.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        gridContainer = new GridLayout(this);
        gridContainer.setBackgroundColor(Color.parseColor("#02040A"));
        centerFrame.addView(gridContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        Button btnLogs = new Button(this);
        btnLogs.setText("🐞 Logs");
        btnLogs.setTextColor(Color.WHITE);
        btnLogs.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        btnLogs.setAllCaps(false);
        btnLogs.setPadding(dp(12), dp(5), dp(12), dp(5));
        btnLogs.setBackground(makePill("#DC2626", 20));
        FrameLayout.LayoutParams logLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        logLp.gravity = Gravity.BOTTOM | Gravity.END;
        logLp.setMargins(0, 0, dp(12), dp(18));
        btnLogs.setOnClickListener(v -> showSlotLogsDialog());
        centerFrame.addView(btnLogs, logLp);

        root.addView(centerFrame);
        setContentView(root);

        for (int i = 0; i < MAX_SLOTS; i++) {
            slotBotEnabled[i] = true;
            slotAutoSaved[i] = false;
            slotEmails[i] = "";
            lastDiagReport[i] = "Gecko slot initialized.";
            assignUniqueIdentity(i);
            createSlotCard(i);
        }

        applyGrid(activeGridCount);
        startNeonLoop();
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
                .ensureBuiltIn("resource://android/assets/xbulk_bridge/", "xbulk@engine.v1")
                .accept(ext -> {
                    bridgeExtension = ext;
                    if (ext != null) {
                        // Official GeckoView 161.0 Background Script Delegate on WebExtension instance
                        ext.setMessageDelegate(new WebExtension.MessageDelegate() {
                            @Override
                            public void onConnect(WebExtension.Port port) {
                                backgroundPort = port;
                                syncAssetBlockerSetting();
                                port.setDelegate(new WebExtension.PortDelegate() {
                                    @Override
                                    public void onPortMessage(Object message, WebExtension.Port p) {
                                        if (message instanceof JSONObject) {
                                            handleExtensionJson((JSONObject) message);
                                        }
                                    }
                                    @Override
                                    public void onDisconnect(WebExtension.Port p) {
                                        if (backgroundPort == p) backgroundPort = null;
                                    }
                                });
                            }

                            @Override
                            public GeckoResult<Object> onMessage(String nativeApp, Object message, WebExtension.MessageSender sender) {
                                if (message instanceof JSONObject) {
                                    handleExtensionJson((JSONObject) message);
                                }
                                return null;
                            }
                        }, "browser");

                        for (int i = 0; i < MAX_SLOTS; i++) {
                            if (sessions[i] != null) bindSessionExtension(i);
                        }
                    }
                });
    }

    private void bindSessionExtension(final int slotIdx) {
        if (bridgeExtension == null || sessions[slotIdx] == null) return;
        sessions[slotIdx].getWebExtensionController().setMessageDelegate(bridgeExtension, new WebExtension.MessageDelegate() {
            @Override
            public void onConnect(WebExtension.Port port) {
                slotPorts[slotIdx] = port;
                port.setDelegate(new WebExtension.PortDelegate() {
                    @Override
                    public void onPortMessage(Object message, WebExtension.Port p) {
                        if (message instanceof JSONObject) {
                            handleExtensionJson((JSONObject) message);
                        }
                    }
                    @Override
                    public void onDisconnect(WebExtension.Port p) {
                        if (slotPorts[slotIdx] == p) slotPorts[slotIdx] = null;
                    }
                });
                sendInitToSlot(slotIdx);
            }
        }, "browser");
    }

    private void handleExtensionJson(JSONObject json) {
        String type = json.optString("type");
        if ("COOKIES_CAPTURED".equals(type)) {
            int sIdx = json.optInt("slotIdx", activeSlot);
            if (sIdx < 0 || sIdx >= MAX_SLOTS) sIdx = activeSlot;
            String tok = json.optString("auth_token").trim();
            String ct0 = json.optString("ct0").trim();
            String twid = parseTwid(json.optString("twid").trim());
            String scrapedUser = json.optString("username").trim();
            boolean manual = json.optBoolean("manual", false);

            if (!scrapedUser.isEmpty() && !scrapedUser.equals("null")) {
                slotUsernames[sIdx] = scrapedUser;
            }
            if (tok.length() >= 20 && (!slotAutoSaved[sIdx] || manual)) {
                slotAutoSaved[sIdx] = true;
                String finalUser = slotUsernames[sIdx];
                String finalPass = exportOldFormat ? "0000" : slotPasses[sIdx];
                int total = saveAccountToVault(sIdx, finalUser, twid, slotEmails[sIdx], finalPass, tok, ct0);
                final int uiIdx = sIdx;
                mainHandler.post(() -> {
                    slotBadges[uiIdx].setText("✅S" + (uiIdx + 1) + ":" + finalUser);
                    updateStatusLine();
                    if (manual) {
                        copyText(finalUser + ":" + finalPass + ":" + tok);
                        toast("📋 Copied U:P:T -> " + finalUser + ":" + finalPass + ":" + tok.substring(0, 8) + "...");
                    } else {
                        toast("💰 Auto-Captured #" + total + " -> " + finalUser);
                    }
                });
            }
        } else if ("NO_TOKEN_YET".equals(type)) {
            int sIdx = json.optInt("slotIdx", activeSlot);
            mainHandler.post(() -> toast("⚠️ Slot #" + (sIdx + 1) + ": auth_token not ready yet!"));
        } else if ("DIAG_REPORT".equals(type)) {
            lastDiagReport[activeSlot] = json.optString("diag");
            mainHandler.post(() -> showDiagAlert(activeSlot, lastDiagReport[activeSlot]));
        }
    }

    private void createSlotCard(final int i) {
        FrameLayout card = new FrameLayout(this);
        card.setBackground(makeSlotBorder(i == activeSlot, NEON_PALETTE[0]));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        card.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.parseColor("#0B1120"));
        bar.setPadding(dp(4), dp(2), dp(4), dp(2));
        bar.setGravity(Gravity.CENTER_VERTICAL);

        TextView badge = new TextView(this);
        badge.setText("🦎S" + (i + 1));
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        badge.setTypeface(null, 1);
        badge.setSingleLine(true);
        badge.setEllipsize(TextUtils.TruncateAt.END);
        badge.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        badge.setOnClickListener(v -> selectSlot(i));
        bar.addView(badge);

        TextView botBtn = new TextView(this);
        botBtn.setText("🤖ON");
        botBtn.setTextColor(Color.parseColor("#00FF9D"));
        botBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        botBtn.setTypeface(null, 1);
        botBtn.setPadding(dp(3), 0, dp(3), 0);
        botBtn.setOnClickListener(v -> {
            slotBotEnabled[i] = !slotBotEnabled[i];
            if (slotBotEnabled[i]) {
                botBtn.setText("🤖ON");
                botBtn.setTextColor(Color.parseColor("#00FF9D"));
                triggerFillSlot(i, false);
            } else {
                botBtn.setText("⏸️OFF");
                botBtn.setTextColor(Color.parseColor("#94A3B8"));
                sendPortCmd(i, "STOP_ALL", null);
            }
        });
        bar.addView(botBtn);

        bar.addView(makeMiniBtn("⚡", "#38BDF8", v -> { selectSlot(i); triggerFillSlot(i, true); }));
        bar.addView(makeMiniBtn("📋", "#C084FC", v -> { selectSlot(i); triggerManualHarvest(i); }));
        bar.addView(makeMiniBtn("♻️", "#F87171", v -> resetSlot(i, true)));
        bar.addView(makeMiniBtn("⛶", "#FFD700", v -> {
            selectSlot(i);
            if (focusedSingleSlot != i) {
                focusedSingleSlot = i;
                applyGrid(1);
            } else {
                focusedSingleSlot = -1;
                applyGrid(activeGridCount);
            }
        }));

        col.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        GeckoView gv = new GeckoView(this);
        gv.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN && activeSlot != i) {
                selectSlot(i);
            }
            return false;
        });
        col.addView(gv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        slotContainers[i] = card;
        geckoViews[i] = gv;
        slotBadges[i] = badge;

        if (i < activeGridCount) {
            mainHandler.postDelayed(() -> openIsolatedSession(i, startupUrl), i * 250L);
        }
    }

    private void ensureSlotOpened(int i) {
        if (sessions[i] == null) {
            openIsolatedSession(i, startupUrl);
        }
    }

    private void openIsolatedSession(final int i, final String urlToLoad) {
        if (sessions[i] != null) {
            try { sessions[i].close(); } catch (Exception ignored) {}
        }
        String ua = slotFPs[i] != null ? slotFPs[i].userAgent : "Mozilla/5.0 (Android 14; Mobile; RMX3834; rv:161.0) Gecko/161.0 Firefox/161.0";
        GeckoSessionSettings sSettings = new GeckoSessionSettings.Builder()
                .contextId("xbulk_slot_" + i)
                .userAgentOverride(ua)
                .useTrackingProtection(false)
                .build();
        GeckoSession session = new GeckoSession(sSettings);
        session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onPageStop(GeckoSession s, boolean success) {
                sendInitToSlot(i);
            }
        });
        session.open(sRuntime);
        geckoViews[i].setSession(session);
        sessions[i] = session;
        bindSessionExtension(i);
        session.loadUri(urlToLoad);
    }

    private void resetSlot(int i, boolean notify) {
        slotAutoSaved[i] = false;
        slotPorts[i] = null;
        assignUniqueIdentity(i);
        if (sessions[i] != null) {
            try { sessions[i].close(); } catch (Exception ignored) {}
            sessions[i] = null;
        }
        sRuntime.getStorageController().clearDataForSessionContext("xbulk_slot_" + i);
        openIsolatedSession(i, startupUrl);
        String tag = slotEmails[i].isEmpty() ? "" : ":" + slotEmails[i].split("@")[0];
        slotBadges[i].setText("🦎S" + (i + 1) + tag);
        updateStatusLine();
        if (notify) toast("♻️ Slot #" + (i + 1) + " Reset + New FP#" + slotFPs[i].fpId);
    }

    private void triggerManualHarvest(int i) {
        sendPortCmd(i, "REQUEST_HARVEST", null);
        try {
            if (backgroundPort != null) {
                JSONObject msg = new JSONObject();
                msg.put("cmd", "HARVEST_NOW");
                msg.put("targetSlot", i);
                backgroundPort.postMessage(msg);
            }
        } catch (Exception ignored) {}
    }

    private void syncAssetBlockerSetting() {
        try {
            if (backgroundPort != null) {
                JSONObject msg = new JSONObject();
                msg.put("cmd", "SET_BLOCK_ASSETS");
                msg.put("enabled", blockHeavyAssets);
                backgroundPort.postMessage(msg);
            }
        } catch (Exception ignored) {}
    }

    private void sendPortCmd(int i, String cmd, JSONObject extra) {
        try {
            if (slotPorts[i] != null) {
                JSONObject payload = extra != null ? extra : new JSONObject();
                payload.put("cmd", cmd);
                payload.put("slotIdx", i);
                slotPorts[i].postMessage(payload);
            }
        } catch (Exception ignored) {}
    }

    private void sendInitToSlot(int i) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("zoom", zoomPercent);
            if (slotFPs[i] != null) {
                JSONObject fp = new JSONObject();
                fp.put("cores", slotFPs[i].cores);
                fp.put("mem", slotFPs[i].memoryGb);
                obj.put("fp", fp);
            }
            sendPortCmd(i, "INIT_SLOT", obj);
        } catch (Exception ignored) {}
    }

    private void triggerFillSlot(int i, boolean notify) {
        ensureSlotOpened(i);
        if (slotEmails[i].isEmpty()) {
            if (notify) toast("⚠️ Slot #" + (i + 1) + " has no email! Open ✉️ Mails first.");
            return;
        }
        try {
            JSONObject prof = new JSONObject();
            prof.put("name", slotNames[i]);
            prof.put("email", slotEmails[i]);
            prof.put("username", slotUsernames[i]);
            prof.put("password", slotPasses[i]);
            prof.put("m", slotMonth[i]);
            prof.put("d", slotDay[i]);
            prof.put("y", slotYear[i]);
            prof.put("fastMode", fastGopalMode);

            JSONObject msg = new JSONObject();
            msg.put("profile", prof);
            msg.put("zoom", zoomPercent);
            sendPortCmd(i, "START_SIGNUP", msg);
            if (notify) toast("⚡ Slot #" + (i + 1) + " Auto-Signup Started!");
        } catch (Exception ignored) {}
    }

    private void triggerFillAll() {
        int count = 0;
        for (int i = 0; i < activeGridCount; i++) {
            final int idx = i;
            if (!slotEmails[idx].isEmpty() && slotBotEnabled[idx]) {
                mainHandler.postDelayed(() -> triggerFillSlot(idx, false), count * (long) staggerDelayMs);
                count++;
            }
        }
        if (count == 0) toast("⚠️ Add emails in ✉️ Mails first!");
        else toast("🚀 Staggered Gecko Fill running on " + count + " slots!");
    }

    private void triggerWarmAll() {
        int count = 0;
        for (int i = 0; i < activeGridCount; i++) {
            final int idx = i;
            if (slotBotEnabled[idx]) {
                mainHandler.postDelayed(() -> {
                    try {
                        JSONObject cfg = new JSONObject();
                        cfg.put("likes", cfgLikes);
                        cfg.put("follows", cfgFollows);
                        JSONObject msg = new JSONObject();
                        msg.put("cfg", cfg);
                        sendPortCmd(idx, "RUN_WARMUP", msg);
                    } catch (Exception ignored) {}
                }, count * (long) staggerDelayMs);
                count++;
            }
        }
        toast("🤖 Warmup active on " + count + " Gecko slots!");
    }

    private void showCheckerAndUrlDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1120"));
        box.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView title = new TextView(this);
        title.setText("🧪 Fingerprint Checker & Custom URL Loader");
        title.setTextColor(Color.parseColor("#00FF9D"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        title.setTypeface(null, 1);
        box.addView(title);

        TextView sub = makeInfoText("Active Slot: S" + (activeSlot + 1) + " -> FP#" + slotFPs[activeSlot].fpId + " (" + slotFPs[activeSlot].model + " / Gecko " + slotFPs[activeSlot].geckoVer + ")");
        box.addView(sub);

        final EditText edCustom = new EditText(this);
        edCustom.setHint("https://pixelscan.net");
        edCustom.setText("https://pixelscan.net");
        edCustom.setTextColor(Color.WHITE);
        box.addView(edCustom);

        LinearLayout runRow = new LinearLayout(this);
        runRow.setOrientation(LinearLayout.HORIZONTAL);
        runRow.addView(makeChip("▶️ Load Active Slot (S" + (activeSlot + 1) + ")", "#00FF9D", Color.BLACK, v -> {
            String u = normalizeUrl(edCustom.getText().toString());
            ensureSlotOpened(activeSlot);
            sessions[activeSlot].loadUri(u);
            toast("🧪 Loading " + u + " in S" + (activeSlot + 1));
        }));
        runRow.addView(makeChip("🚀 Load ALL Active Slots", "#38BDF8", Color.BLACK, v -> {
            String u = normalizeUrl(edCustom.getText().toString());
            for (int i = 0; i < activeGridCount; i++) {
                ensureSlotOpened(i);
                sessions[i].loadUri(u);
            }
            toast("🧪 Loading " + u + " across " + activeGridCount + " slots!");
        }));
        box.addView(runRow);

        box.addView(makeSectionLabel("⚡ 1-TAP SECURITY & LEAK CHECKERS"));
        String[][] presets = {
            {"🔍 Pixelscan.net (Bot/FP Check)", "https://pixelscan.net"},
            {"🛡️ Iphey.com (Trust Score)", "https://iphey.com"},
            {"🧬 CreepJS (Deep Fingerprint)", "https://abrahamjuliot.github.io/creepjs/"},
            {"🌐 BrowserLeaks WebRTC", "https://browserleaks.com/webrtc"},
            {"📡 IPLeak.net (IP & DNS)", "https://ipleak.net"},
            {"🐦 X Signup Flow", "https://x.com/i/flow/signup"},
            {"🔑 X Login Flow", "https://x.com/i/flow/login"}
        };

        for (final String[] p : presets) {
            box.addView(makeChip(p[0], "#1E293B", Color.WHITE, v -> {
                edCustom.setText(p[1]);
                ensureSlotOpened(activeSlot);
                sessions[activeSlot].loadUri(p[1]);
                toast("🧪 Testing " + p[1] + " in S" + (activeSlot + 1));
            }));
        }

        b.setView(box);
        b.setNegativeButton("Close", null);
        b.show();
    }

    private String normalizeUrl(String raw) {
        String u = raw.trim();
        if (u.isEmpty()) return "https://pixelscan.net";
        if (!u.startsWith("http://") && !u.startsWith("https://")) return "https://" + u;
        return u;
    }

    private void showMasterSettingsPanel(final int initialTab) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#0B1120"));
        container.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView title = new TextView(this);
        title.setText("⚙️ X BULK v2 // MASTER CONTROL CENTER");
        title.setTextColor(Color.parseColor("#FFD700"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setTypeface(null, 1);
        title.setPadding(0, 0, 0, dp(8));
        container.addView(title);

        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(0, 0, 0, dp(8));

        final ScrollView bodyScroll = new ScrollView(this);
        bodyScroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(330)));
        final LinearLayout tabContent = new LinearLayout(this);
        tabContent.setOrientation(LinearLayout.VERTICAL);
        bodyScroll.addView(tabContent);

        final Button[] tabBtns = new Button[4];
        String[] tabNames = {"🦎 Engine", "⚡ Speed", "📐 Grid/Zoom", "💰 Vault/$$$"};

        final EditText edUrl = new EditText(this);
        edUrl.setText(startupUrl);
        edUrl.setTextColor(Color.WHITE);

        final CheckBox cbBlockAssets = new CheckBox(this);
        cbBlockAssets.setText("Turbo Lite Blocker (Block Heavy Images/Fonts/Media for <2s Load)");
        cbBlockAssets.setTextColor(Color.parseColor("#00FF9D"));
        cbBlockAssets.setChecked(blockHeavyAssets);

        final CheckBox cbBatch4 = new CheckBox(this);
        cbBatch4.setText("Vibrate & Alert every 4 Accounts (Airplane Mode IP Rotation)");
        cbBatch4.setTextColor(Color.WHITE);
        cbBatch4.setChecked(batch4AlertEnabled);

        final CheckBox cbFast = new CheckBox(this);
        cbFast.setText("Gopal Bhar Turbo Auto-Fill Speed (2.5x Faster)");
        cbFast.setTextColor(Color.parseColor("#00FF9D"));
        cbFast.setChecked(fastGopalMode);

        final EditText edStagger = new EditText(this);
        edStagger.setInputType(2);
        edStagger.setText(String.valueOf(staggerDelayMs));
        edStagger.setTextColor(Color.WHITE);

        final EditText edLikes = new EditText(this);
        edLikes.setInputType(2);
        edLikes.setText(String.valueOf(cfgLikes));
        edLikes.setTextColor(Color.WHITE);

        final EditText edFollows = new EditText(this);
        edFollows.setInputType(2);
        edFollows.setText(String.valueOf(cfgFollows));
        edFollows.setTextColor(Color.WHITE);

        final CheckBox cbOldFmt = new CheckBox(this);
        cbOldFmt.setText("Export Old Account Format (Username:0000:token)");
        cbOldFmt.setTextColor(Color.WHITE);
        cbOldFmt.setChecked(exportOldFormat);

        for (int t = 0; t < 4; t++) {
            final int tabIndex = t;
            Button b = makeChip(tabNames[t], t == initialTab ? "#FFD700" : "#1E293B", t == initialTab ? Color.BLACK : Color.WHITE, v -> {
                for (int k = 0; k < 4; k++) {
                    tabBtns[k].setBackground(makePill(k == tabIndex ? "#FFD700" : "#1E293B", 6));
                    tabBtns[k].setTextColor(k == tabIndex ? Color.BLACK : Color.WHITE);
                }
                tabContent.removeAllViews();
                if (tabIndex == 0) {
                    tabContent.addView(makeSectionLabel("🦎 GECKO ENGINE & TURBO LOADER"));
                    tabContent.addView(makeInfoText("• Engine: Mozilla GeckoView 161.0 (arm64-v8a)\n• Fingerprint Pool: 162,201,600+ Real Hardware Specs\n• Identity Pool: 480,000,000+ Unique Profiles"));
                    tabContent.addView(cbBlockAssets);
                    tabContent.addView(cbBatch4);
                    tabContent.addView(makeFieldLabel("Default Startup URL:"));
                    tabContent.addView(edUrl);
                } else if (tabIndex == 1) {
                    tabContent.addView(makeSectionLabel("⚡ AUTOMATION & WARMUP SPEED"));
                    tabContent.addView(cbFast);
                    tabContent.addView(makeFieldLabel("Stagger Delay Between Slots (ms):"));
                    tabContent.addView(edStagger);
                    tabContent.addView(makeFieldLabel("Warmup Likes per Account:"));
                    tabContent.addView(edLikes);
                    tabContent.addView(makeFieldLabel("Warmup Follows per Account:"));
                    tabContent.addView(edFollows);
                } else if (tabIndex == 2) {
                    tabContent.addView(makeSectionLabel("📐 FULL-VIEWPORT GRID & ZOOM"));
                    LinearLayout gRow = new LinearLayout(this);
                    gRow.setOrientation(LinearLayout.HORIZONTAL);
                    for (int g : new int[]{1, 2, 4, 6, 8, 12, 16}) {
                        final int gvCount = g;
                        gRow.addView(makeChip(g + "G", "#0EA5E9", Color.BLACK, x -> {
                            focusedSingleSlot = -1;
                            applyGrid(gvCount);
                        }));
                    }
                    tabContent.addView(gRow);

                    final TextView zLbl = makeFieldLabel("Full-Fit Viewport Zoom: " + zoomPercent + "%");
                    tabContent.addView(zLbl);
                    SeekBar sb = new SeekBar(this);
                    sb.setMax(75);
                    sb.setProgress(zoomPercent - 25);
                    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                        @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                            zoomPercent = p + 25;
                            zLbl.setText("Full-Fit Viewport Zoom: " + zoomPercent + "%");
                            for (int idx = 0; idx < activeGridCount; idx++) sendInitToSlot(idx);
                        }
                        @Override public void onStartTrackingTouch(SeekBar s) {}
                        @Override public void onStopTrackingTouch(SeekBar s) {}
                    });
                    tabContent.addView(sb);
                } else {
                    tabContent.addView(makeSectionLabel("💰 VAULT EXPORT & DOLLAR ICONS"));
                    tabContent.addView(cbOldFmt);
                    tabContent.addView(makeInfoText("Auto-Saved Files in /sdcard/Download/:\n• XBulk_v1_Accounts.txt\n• XBulk_v1_Accounts.csv & .json"));
                    String[] iconNames = {"$10L Goal", "Money Rain", "PC Vault", "Dollar King", "Barakah $$$"};
                    for (int ic = 1; ic <= 5; ic++) {
                        final int aliasId = ic;
                        tabContent.addView(makeChip("💵 Icon #" + ic + ": " + iconNames[ic - 1], "#FFD700", Color.BLACK, x -> activateDollarIcon(aliasId)));
                    }
                }
            });
            tabBtns[t] = b;
            tabBar.addView(b);
        }

        container.addView(tabBar);
        container.addView(bodyScroll);
        tabBtns[initialTab].performClick();

        builder.setView(container);
        builder.setPositiveButton("💾 Save & Apply", (d, w) -> {
            startupUrl = normalizeUrl(edUrl.getText().toString());
            blockHeavyAssets = cbBlockAssets.isChecked();
            batch4AlertEnabled = cbBatch4.isChecked();
            fastGopalMode = cbFast.isChecked();
            exportOldFormat = cbOldFmt.isChecked();
            staggerDelayMs = parseIntSafe(edStagger.getText().toString(), 1200);
            cfgLikes = parseIntSafe(edLikes.getText().toString(), 4);
            cfgFollows = parseIntSafe(edFollows.getText().toString(), 3);
            saveSettingsState();
            syncAssetBlockerSetting();
            toast("✅ Settings Saved & Synced!");
        });
        builder.setNegativeButton("Close", null);
        builder.show();
    }

    private void showMailsDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("✉️ Bulk Emails (1 per line, up to 16)");
        final EditText et = new EditText(this);
        et.setHint("mail1@gmail.com\nmail2@gmail.com\nmail3@gmail.com\nmail4@gmail.com");
        et.setMinLines(5);
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (!slotEmails[i].isEmpty()) cur.append(slotEmails[i]).append("\n");
        }
        et.setText(cur.toString().trim());
        b.setView(et);
        b.setPositiveButton("🚀 Save & Start Fill All", (d, w) -> {
            int assigned = 0;
            for (String line : et.getText().toString().split("\\r?\\n")) {
                String m = line.trim();
                if (m.contains("@") && assigned < MAX_SLOTS) {
                    slotEmails[assigned] = m;
                    slotAutoSaved[assigned] = false;
                    assignUniqueIdentity(assigned);
                    slotBadges[assigned].setText("🦎S" + (assigned + 1) + ":" + m.split("@")[0]);
                    assigned++;
                }
            }
            updateStatusLine();
            if (assigned > 0) triggerFillAll();
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void showVaultSheetDialog() {
        try {
            JSONArray arr = new JSONArray(prefs.getString("vault_accounts_json", "[]"));
            AlertDialog.Builder b = new AlertDialog.Builder(this);
            b.setTitle("💰 X Bulk v2 Vault (" + arr.length() + " Accounts)");
            ScrollView sv = new ScrollView(this);
            TextView tv = new TextView(this);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            tv.setPadding(dp(12), dp(12), dp(12), dp(12));
            StringBuilder sb = new StringBuilder();
            if (arr.length() == 0) {
                sb.append("No accounts captured yet. Complete signup/login in any Gecko slot—auth_token saves automatically!");
            } else {
                for (int i = arr.length() - 1; i >= 0; i--) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) {
                        sb.append("#").append(i + 1).append(" [").append(o.optString("slot")).append("] ")
                          .append(o.optString("username")).append(":").append(o.optString("password")).append(":")
                          .append(o.optString("auth_token")).append("\n\n");
                    }
                }
            }
            tv.setText(sb.toString());
            sv.addView(tv);
            b.setView(sv);
            b.setPositiveButton("📋 Copy All U:P:T", (d, w) -> copyAllSaved(true));
            b.setNeutralButton("🔑 Copy Tokens", (d, w) -> copyAllSaved(false));
            b.setNegativeButton("Close", null);
            b.show();
        } catch (Exception ignored) {}
    }

    private void showSlotLogsDialog() {
        sendPortCmd(activeSlot, "REQUEST_DIAG", null);
        mainHandler.postDelayed(() -> showDiagAlert(activeSlot, lastDiagReport[activeSlot]), 300);
    }

    private void showDiagAlert(int slotIdx, String body) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("🐞 Gecko Slot #" + (slotIdx + 1) + " Telemetry");
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setText("FP#" + slotFPs[slotIdx].fpId + " | " + slotFPs[slotIdx].model + " (Gecko " + slotFPs[slotIdx].geckoVer + ")\nUser: " + slotUsernames[slotIdx] + ":" + slotPasses[slotIdx] + "\nMail: " + slotEmails[slotIdx] + "\n\n" + body);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setPadding(dp(14), dp(10), dp(14), dp(10));
        sv.addView(tv);
        b.setView(sv);
        b.setPositiveButton("⚡ Force Fill", (d, w) -> triggerFillSlot(slotIdx, true));
        b.setNeutralButton("📋 Harvest Token", (d, w) -> triggerManualHarvest(slotIdx));
        b.setNegativeButton("Close", null);
        b.show();
    }

    private int saveAccountToVault(int slotIdx, String user, String uid, String mail, String pass, String tok, String ct0) {
        try {
            JSONArray arr = new JSONArray(prefs.getString("vault_accounts_json", "[]"));
            boolean updated = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && tok.equals(o.optString("auth_token"))) {
                    o.put("username", user);
                    o.put("password", pass);
                    updated = true;
                    break;
                }
            }
            if (!updated) {
                JSONObject item = new JSONObject();
                item.put("slot", "S" + (slotIdx + 1));
                item.put("username", user);
                item.put("password", pass);
                item.put("auth_token", tok);
                item.put("ct0", ct0);
                item.put("uid", uid.isEmpty() ? "N/A" : uid);
                item.put("email", mail.isEmpty() ? "N/A" : mail);
                item.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
                arr.put(item);
            }
            prefs.edit().putString("vault_accounts_json", arr.toString()).apply();
            exportFilesToDownload(arr);

            int total = arr.length();
            if (!updated && total % 5 == 0) activateDollarIcon(((total / 5) % 5) + 1);
            if (!updated && batch4AlertEnabled && total % 4 == 0 && total != lastWarnedBatch) {
                lastWarnedBatch = total;
                prefs.edit().putInt("last_warned_batch", total).apply();
                triggerBatch4Alert(total);
            }
            return total;
        } catch (Exception e) {
            return 0;
        }
    }

    private void exportFilesToDownload(JSONArray arr) {
        try {
            StringBuilder txt = new StringBuilder();
            StringBuilder csv = new StringBuilder("No,Slot,Username,Password,auth_token,ct0,UID,Email,Time\n");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String u = o.optString("username");
                String p = o.optString("password");
                String tk = o.optString("auth_token");
                txt.append(u).append(":").append(p).append(":").append(tk).append("\n");
                csv.append(i + 1).append(",").append(o.optString("slot")).append(",").append(u).append(",")
                   .append(p).append(",").append(tk).append(",").append(o.optString("ct0")).append(",")
                   .append(o.optString("uid")).append(",").append(o.optString("email")).append(",")
                   .append(o.optString("time")).append("\n");
            }
            writeFile("/sdcard/Download/XBulk_v1_Accounts.txt", txt.toString());
            writeFile("/sdcard/Download/XBulk_v1_Accounts.csv", csv.toString());
            writeFile("/sdcard/Download/XBulk_v1_Backup.json", arr.toString(2));
        } catch (Exception ignored) {}
    }

    private void writeFile(String path, String content) throws Exception {
        FileOutputStream fos = new FileOutputStream(new File(path));
        fos.write(content.getBytes(StandardCharsets.UTF_8));
        fos.close();
    }

    private void copyAllSaved(boolean includeUserPass) {
        try {
            JSONArray arr = new JSONArray(prefs.getString("vault_accounts_json", "[]"));
            if (arr.length() == 0) {
                toast("⚠️ Vault is empty!");
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (includeUserPass) {
                    sb.append(o.optString("username")).append(":").append(o.optString("password")).append(":").append(o.optString("auth_token")).append("\n");
                } else {
                    sb.append(o.optString("auth_token")).append("\n");
                }
            }
            copyText(sb.toString().trim());
            toast("💰 Copied " + arr.length() + (includeUserPass ? " U:P:T lines!" : " Auth Tokens!"));
        } catch (Exception ignored) {}
    }

    private void triggerBatch4Alert(final int count) {
        try {
            Vibrator vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vib != null) vib.vibrate(new long[]{0, 300, 120, 300}, -1);
        } catch (Exception ignored) {}
        mainHandler.post(() -> {
            new AlertDialog.Builder(this)
                    .setTitle("🚨 Batch Complete (" + count + " Accounts!)")
                    .setMessage("🔥 মাশাআল্লাহ! " + count + "টা অ্যাকাউন্ট সেভ হইছে!\n\nএখনই ৩ সেকেন্ড Airplane Mode অন-অফ কইরা IP বদলাইয়া নেও!")
                    .setPositiveButton("📋 Copy All U:P:T", (d, w) -> copyAllSaved(true))
                    .setNegativeButton("Continue", null)
                    .show();
        });
    }

    private void activateDollarIcon(int aliasIdx) {
        pendingLogoAlias = aliasIdx;
        try {
            getPackageManager().setComponentEnabledSetting(
                    new ComponentName(getPackageName(), getPackageName() + ".Alias" + aliasIdx),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
            );
        } catch (Exception ignored) {}
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (pendingLogoAlias >= 1 && pendingLogoAlias <= 5) {
            try {
                PackageManager pm = getPackageManager();
                for (int i = 1; i <= 5; i++) {
                    if (i != pendingLogoAlias) {
                        pm.setComponentEnabledSetting(
                                new ComponentName(getPackageName(), getPackageName() + ".Alias" + i),
                                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP
                        );
                    }
                }
                pendingLogoAlias = -1;
            } catch (Exception ignored) {}
        }
    }

    private void applyGrid(int count) {
        if (focusedSingleSlot == -1) activeGridCount = count;
        gridContainer.removeAllViews();
        int visible = focusedSingleSlot != -1 ? 1 : count;
        int cols = visible == 1 ? 1 : 2;
        int rows = (int) Math.ceil((double) visible / cols);
        gridContainer.setColumnCount(cols);
        gridContainer.setRowCount(rows);

        for (int i = 0; i < visible; i++) {
            int slotIdx = focusedSingleSlot != -1 ? focusedSingleSlot : i;
            ensureSlotOpened(slotIdx);
            FrameLayout card = slotContainers[slotIdx];
            if (card.getParent() != null) ((ViewGroup) card.getParent()).removeView(card);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f)
            );
            lp.width = 0;
            lp.height = 0;
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            gridContainer.addView(card, lp);
        }
        updateStatusLine();
    }

    private void selectSlot(int i) {
        activeSlot = i;
        for (int k = 0; k < MAX_SLOTS; k++) {
            if (slotContainers[k] != null) {
                slotContainers[k].setBackground(makeSlotBorder(k == activeSlot, NEON_PALETTE[0]));
            }
        }
        updateStatusLine();
    }

    private void updateStatusLine() {
        String mail = slotEmails[activeSlot].isEmpty() ? "NoMail" : slotEmails[activeSlot];
        String fpTag = slotFPs[activeSlot] != null ? ("FP#" + slotFPs[activeSlot].fpId + " [" + slotFPs[activeSlot].model + "]") : "Gecko";
        statusLine.setText("🦎 S" + (activeSlot + 1) + " | " + slotUsernames[activeSlot] + ":" + slotPasses[activeSlot] + " | " + fpTag + " | " + mail);
    }

    private void startNeonLoop() {
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (djMode != 0) {
                    djTick++;
                    String c1 = NEON_PALETTE[djTick % NEON_PALETTE.length];
                    String c2 = NEON_PALETTE[(djTick + 1) % NEON_PALETTE.length];
                    headerBar.setBackground(makeBorderBox("#0B1120", c1, 2));
                    statusLine.setTextColor(Color.parseColor(c1));
                    if (slotContainers[activeSlot] != null) {
                        slotContainers[activeSlot].setBackground(makeSlotBorder(true, c2));
                    }
                }
                mainHandler.postDelayed(this, 300L);
            }
        }, 300L);
    }

    private void assignUniqueIdentity(int i) {
        InfiniteIdentityEngine.Identity id = InfiniteIdentityEngine.nextIdentity();
        slotNames[i] = id.fullName;
        slotUsernames[i] = id.username;
        slotPasses[i] = id.password;
        slotMonth[i] = id.month;
        slotDay[i] = id.day;
        slotYear[i] = id.year;
        slotFPs[i] = AuthenticFingerprintEngine.nextUnique();
    }

    private void loadSettingsState() {
        activeGridCount = prefs.getInt("grid_count", 4);
        zoomPercent = prefs.getInt("zoom_pct", 48);
        staggerDelayMs = prefs.getInt("stagger_ms", 1200);
        cfgLikes = prefs.getInt("cfg_likes", 4);
        cfgFollows = prefs.getInt("cfg_follows", 3);
        fastGopalMode = prefs.getBoolean("fast_gopal", true);
        blockHeavyAssets = prefs.getBoolean("block_assets", true);
        batch4AlertEnabled = prefs.getBoolean("batch4_alert", true);
        exportOldFormat = prefs.getBoolean("old_fmt", false);
        startupUrl = prefs.getString("startup_url", "https://x.com/i/flow/signup");
        lastWarnedBatch = prefs.getInt("last_warned_batch", 0);
    }

    private void saveSettingsState() {
        prefs.edit()
                .putInt("grid_count", activeGridCount)
                .putInt("zoom_pct", zoomPercent)
                .putInt("stagger_ms", staggerDelayMs)
                .putInt("cfg_likes", cfgLikes)
                .putInt("cfg_follows", cfgFollows)
                .putBoolean("fast_gopal", fastGopalMode)
                .putBoolean("block_assets", blockHeavyAssets)
                .putBoolean("batch4_alert", batch4AlertEnabled)
                .putBoolean("old_fmt", exportOldFormat)
                .putString("startup_url", startupUrl)
                .apply();
    }

    private String parseTwid(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        try {
            String d = URLDecoder.decode(raw, "UTF-8").replace("\"", "");
            return d.startsWith("u=") ? d.substring(2) : d;
        } catch (Exception e) {
            return raw.replace("u%3D", "").replace("u=", "");
        }
    }

    private void copyText(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("xbulk_v2", s));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int parseIntSafe(String s, int fallback) {
        try { return Math.max(0, Integer.parseInt(s.trim())); } catch (Exception e) { return fallback; }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private Button makeChip(String txt, String bgHex, int fgColor, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(fgColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        b.setAllCaps(false);
        b.setPadding(dp(8), dp(3), dp(8), dp(3));
        b.setMinimumHeight(0);
        b.setMinHeight(dp(26));
        b.setBackground(makePill(bgHex, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private TextView makeMiniBtn(String txt, String colorHex, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(" " + txt + " ");
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tv.setTypeface(null, 1);
        tv.setOnClickListener(l);
        return tv;
    }

    private TextView makeSectionLabel(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor("#00FF9D"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTypeface(null, 1);
        tv.setPadding(0, dp(6), 0, dp(4));
        return tv;
    }

    private TextView makeFieldLabel(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor("#CBD5E1"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setPadding(0, dp(6), 0, dp(2));
        return tv;
    }

    private TextView makeInfoText(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor("#94A3B8"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setPadding(0, dp(2), 0, dp(6));
        return tv;
    }

    private GradientDrawable makePill(String hex, int radDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(hex));
        gd.setCornerRadius(dp(radDp));
        return gd;
    }

    private GradientDrawable makeBorderBox(String bgHex, String strokeHex, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setStroke(dp(strokeDp), Color.parseColor(strokeHex));
        return gd;
    }

    private GradientDrawable makeSlotBorder(boolean active, String activeHex) {
        return makeBorderBox("#060913", active ? activeHex : "#1E293B", active ? 2 : 1);
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (sessions[i] != null) {
                try { sessions[i].close(); } catch (Exception ignored) {}
            }
        }
        super.onDestroy();
    }
}
