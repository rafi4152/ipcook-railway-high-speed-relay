package com.xmaker.v1;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * App-Internal Primary Storage + Optional Toggleable Download Folder Backup.
 * Deleting /sdcard/Download/XMaker_Vault/ NEVER affects the running app or settings!
 */
public final class VaultSyncManager {

    public static final String EXT_DIR = "/sdcard/Download/XMaker_Vault";
    private final SharedPreferences prefs;

    public VaultSyncManager(Context ctx) {
        this.prefs = ctx.getSharedPreferences("xmaker_v1_internal_vault", Context.MODE_PRIVATE);
        ensureInternalSeeded();
        JSONArray existing = getAccounts();
        for (int i = 0; i < existing.length(); i++) {
            JSONObject o = existing.optJSONObject(i);
            if (o != null) PersonaHardwareEngine.registerExistingUsername(o.optString("username"));
        }
    }

    public static String defaultConfigJson() {
        return "{\n" +
               "  \"gridCount\": 4,\n" +
               "  \"zoomPercent\": 88,\n" +
               "  \"slotBtnHeightDp\": 28,\n" +
               "  \"minDelayMs\": 450,\n" +
               "  \"maxDelayMs\": 950,\n" +
               "  \"djSpeedMs\": 420,\n" +
               "  \"themeShiftMinutes\": 10,\n" +
               "  \"folderBackupEnabled\": false,\n" +
               "  \"soundEnabled\": true,\n" +
               "  \"hapticLevel\": 90,\n" +
               "  \"batteryLiteMode\": true,\n" +
               "  \"pulseEnabled\": true,\n" +
               "  \"desktopMode\": true,\n" +
               "  \"viewBands\": [20, 35, 0, 80, 75, 85, 70, 0, 15, 50],\n" +
               "  \"exportLegacy0000\": false,\n" +
               "  \"startupUrl\": \"https://x.com/i/flow/signup\"\n" +
               "}";
    }

    public static String defaultGoLoginJson() {
        return "{\n" +
               "  \"blockWebRtc\": true,\n" +
               "  \"canvasNoise\": false,\n" +
               "  \"audioNoise\": false,\n" +
               "  \"cleanWebdriver\": true,\n" +
               "  \"cores\": 8,\n" +
               "  \"memory\": 8\n" +
               "}";
    }

    public static String defaultRulesJson() {
        return "{\n" +
               "  \"autoClearWrongOtp\": true,\n" +
               "  \"otpErrorKeywords\": [\"incorrect\", \"wrong code\", \"invalid code\", \"code is invalid\", \"please try again\", \"expired\"],\n" +
               "  \"minTopics\": 3,\n" +
               "  \"maxTopics\": 5,\n" +
               "  \"followTarget\": 20\n" +
               "}";
    }

    public static String defaultScriptsJson() {
        return "{\n" +
               "  \"scripts\": [\n" +
               "    {\n" +
               "      \"name\": \"🔥 Post-Create Auto-Warmup (Scroll + Like)\",\n" +
               "      \"autoRunOnCreate\": true,\n" +
               "      \"code\": \"(async()=>{for(let i=0;i<3;i++){window.scrollBy(0,420);await new Promise(r=>setTimeout(r,550));const lk=document.querySelector('[data-testid=\\\"like\\\"]');if(lk)lk.click();}})();\"\n" +
               "    },\n" +
               "    {\n" +
               "      \"name\": \"👥 Follow 20+ Until Limit\",\n" +
               "      \"autoRunOnCreate\": false,\n" +
               "      \"code\": \"(async()=>{let c=0;for(let r=0;r<5&&c<20;r++){if(document.body.innerText.toLowerCase().includes('unable to follow'))break;document.querySelectorAll('[role=\\\"button\\\"]').forEach(b=>{if(b.innerText==='Follow'&&c<20){b.click();c++;}});window.scrollBy(0,420);await new Promise(k=>setTimeout(k,450));}})();\"\n" +
               "    },\n" +
               "    {\n" +
               "      \"name\": \"⏭️ Click Continue / Next / Skip\",\n" +
               "      \"autoRunOnCreate\": false,\n" +
               "      \"code\": \"Array.from(document.querySelectorAll('button,[role=\\\"button\\\"]')).forEach(b=>{if(/^(continue|next|skip for now|not now)$/i.test(b.innerText.trim()))b.click();});\"\n" +
               "    }\n" +
               "  ]\n" +
               "}";
    }

    public void ensureInternalSeeded() {
        seedIfMissing("json_config", defaultConfigJson());
        seedIfMissing("json_gologin", defaultGoLoginJson());
        seedIfMissing("json_rules", defaultRulesJson());
        seedIfMissing("json_scripts", defaultScriptsJson());
        if (!prefs.contains("vault_accounts")) prefs.edit().putString("vault_accounts", "[]").apply();
        if (!prefs.contains("pending_mails_json")) prefs.edit().putString("pending_mails_json", "[]").apply();
        if (!prefs.contains("created_mails_json")) prefs.edit().putString("created_mails_json", "[]").apply();
    }

    private void seedIfMissing(String key, String defVal) {
        String cur = prefs.getString(key, "");
        if (cur.isEmpty() || !isValidJsonObject(cur)) {
            prefs.edit().putString(key, defVal).apply();
        }
    }

    public boolean isFolderBackupEnabled() {
        try {
            return new JSONObject(getJson("config.json")).optBoolean("folderBackupEnabled", false);
        } catch (Exception e) {
            return false;
        }
    }

    public void setFolderBackupEnabled(boolean enabled) {
        try {
            JSONObject cfg = new JSONObject(getJson("config.json"));
            cfg.put("folderBackupEnabled", enabled);
            saveJsonValidated("config.json", cfg.toString(2));
            if (enabled) exportAllBackupNow();
        } catch (Exception ignored) {}
    }

    public void exportAllBackupNow() {
        try {
            writeExtFile(new File(EXT_DIR, "config.json"), getJson("config.json"));
            writeExtFile(new File(EXT_DIR, "gologin_config.json"), getJson("gologin_config.json"));
            writeExtFile(new File(EXT_DIR, "rules.json"), getJson("rules.json"));
            writeExtFile(new File(EXT_DIR, "scripts.json"), getJson("scripts.json"));
            JSONArray arr = getAccounts();
            boolean leg = new JSONObject(getJson("config.json")).optBoolean("exportLegacy0000", false);
            writeExtAccountsFiles(arr, leg);
            exportMailSheetCsv();
        } catch (Exception ignored) {}
    }

    public boolean restoreFromDownloadFolderIfPresent() {
        try {
            File fAcc = new File(EXT_DIR, "accounts_vault.json");
            String raw = readExtFile(fAcc);
            if (!raw.isEmpty()) {
                prefs.edit().putString("vault_accounts", raw).apply();
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    public JSONArray getPendingMails() {
        try { return new JSONArray(prefs.getString("pending_mails_json", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    public JSONArray getCreatedMails() {
        try { return new JSONArray(prefs.getString("created_mails_json", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    public Set<String> getAllUsedEmailsSet() {
        Set<String> set = new HashSet<>();
        JSONArray cArr = getCreatedMails();
        for (int i = 0; i < cArr.length(); i++) {
            JSONObject o = cArr.optJSONObject(i);
            if (o != null) set.add(o.optString("email").toLowerCase().trim());
        }
        JSONArray accs = getAccounts();
        for (int i = 0; i < accs.length(); i++) {
            JSONObject o = accs.optJSONObject(i);
            if (o != null) set.add(o.optString("email").toLowerCase().trim());
        }
        return set;
    }

    public int addBulkMailsDeduplicated(String rawText) {
        JSONArray pending = getPendingMails();
        Set<String> known = getAllUsedEmailsSet();
        for (int i = 0; i < pending.length(); i++) {
            known.add(pending.optString(i, "").toLowerCase().trim());
        }
        int added = 0;
        for (String token : rawText.split("[\\r\\n,;\\s]+")) {
            String clean = token.trim();
            if (clean.contains(":")) clean = clean.split(":")[0].trim();
            if (clean.contains("@") && clean.contains(".") && known.add(clean.toLowerCase())) {
                pending.put(clean);
                added++;
            }
        }
        prefs.edit().putString("pending_mails_json", pending.toString()).apply();
        if (isFolderBackupEnabled()) exportMailSheetCsv();
        return added;
    }

    public String popNextUnusedEmail(Set<String> currentlyAssigned) {
        JSONArray pending = getPendingMails();
        Set<String> used = getAllUsedEmailsSet();
        JSONArray keep = new JSONArray();
        String chosen = "";
        for (int i = 0; i < pending.length(); i++) {
            String em = pending.optString(i, "").trim();
            String low = em.toLowerCase();
            if (em.isEmpty() || used.contains(low)) continue;
            if (chosen.isEmpty() && !currentlyAssigned.contains(low)) {
                chosen = em;
            }
            keep.put(em);
        }
        prefs.edit().putString("pending_mails_json", keep.toString()).apply();
        return chosen;
    }

    public void markEmailCreated(String email, String username, String timeStr) {
        if (email == null || !email.contains("@")) return;
        String low = email.toLowerCase().trim();
        JSONArray pending = getPendingMails();
        JSONArray nextPending = new JSONArray();
        for (int i = 0; i < pending.length(); i++) {
            String item = pending.optString(i, "").trim();
            if (!item.equalsIgnoreCase(low)) nextPending.put(item);
        }

        JSONArray created = getCreatedMails();
        boolean updated = false;
        for (int i = 0; i < created.length(); i++) {
            JSONObject o = created.optJSONObject(i);
            if (o != null && o.optString("email").equalsIgnoreCase(low)) {
                try { o.put("username", username); } catch (Exception ignored) {}
                updated = true;
                break;
            }
        }
        if (!updated) {
            try {
                JSONObject row = new JSONObject();
                row.put("email", email.trim());
                row.put("username", username);
                row.put("status", "CREATED");
                row.put("time", timeStr);
                created.put(row);
            } catch (Exception ignored) {}
        }
        prefs.edit()
            .putString("pending_mails_json", nextPending.toString())
            .putString("created_mails_json", created.toString())
            .apply();
        if (isFolderBackupEnabled()) exportMailSheetCsv();
    }

    public void clearPendingMails() {
        prefs.edit().putString("pending_mails_json", "[]").apply();
        if (isFolderBackupEnabled()) exportMailSheetCsv();
    }

    private void exportMailSheetCsv() {
        try {
            StringBuilder sb = new StringBuilder("Column,No,Email,Username,Status,Time\n");
            JSONArray p = getPendingMails();
            for (int i = 0; i < p.length(); i++) {
                sb.append("PENDING_QUEUE,").append(i + 1).append(",").append(p.optString(i)).append(",-,WAITING,-\n");
            }
            JSONArray c = getCreatedMails();
            for (int i = 0; i < c.length(); i++) {
                JSONObject o = c.optJSONObject(i);
                if (o != null) {
                    sb.append("CREATED_DONE,").append(i + 1).append(",").append(o.optString("email")).append(",")
                      .append(o.optString("username")).append(",CREATED,").append(o.optString("time")).append("\n");
                }
            }
            writeExtFile(new File(EXT_DIR, "Email_Queue_Sheet.csv"), sb.toString());
        } catch (Exception ignored) {}
    }

    public int getXpPoints() {
        return prefs.getInt("gamer_xp_points", getAccounts().length() * 100);
    }

    public int addXpPoints(int delta) {
        int next = Math.max(0, getXpPoints() + delta);
        prefs.edit().putInt("gamer_xp_points", next).apply();
        return next;
    }

    public String getJson(String key) {
        ensureInternalSeeded();
        if ("config.json".equals(key)) return prefs.getString("json_config", defaultConfigJson());
        if ("gologin_config.json".equals(key)) return prefs.getString("json_gologin", defaultGoLoginJson());
        if ("scripts.json".equals(key)) return prefs.getString("json_scripts", defaultScriptsJson());
        return prefs.getString("json_rules", defaultRulesJson());
    }

    public boolean saveJsonValidated(String fileName, String rawJson) {
        if (!isValidJsonObject(rawJson)) return false;
        String prefKey = "config.json".equals(fileName) ? "json_config"
                : ("gologin_config.json".equals(fileName) ? "json_gologin"
                : ("scripts.json".equals(fileName) ? "json_scripts" : "json_rules"));
        prefs.edit().putString(prefKey, rawJson).apply();
        if (isFolderBackupEnabled()) {
            writeExtFile(new File(EXT_DIR, fileName), rawJson);
        }
        return true;
    }

    public JSONArray getAccounts() {
        ensureInternalSeeded();
        try { return new JSONArray(prefs.getString("vault_accounts", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    public void saveAccounts(JSONArray arr, boolean legacy0000) {
        try {
            String pretty = arr.toString(2);
            prefs.edit().putString("vault_accounts", pretty).apply();
            if (isFolderBackupEnabled()) {
                writeExtAccountsFiles(arr, legacy0000);
            }
        } catch (Exception ignored) {}
    }

    private void writeExtAccountsFiles(JSONArray arr, boolean legacy0000) {
        try {
            writeExtFile(new File(EXT_DIR, "accounts_vault.json"), arr.toString(2));
            StringBuilder txt = new StringBuilder();
            StringBuilder csv = new StringBuilder("No,Slot,Username,Password,auth_token,ct0,UID,Email,Time\n");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String u = o.optString("username");
                String p = legacy0000 ? "0000" : o.optString("password");
                String tk = o.optString("auth_token");
                txt.append(u).append(":").append(p).append(":").append(tk).append("\n");
                csv.append(i + 1).append(",").append(o.optString("slot")).append(",").append(u).append(",")
                   .append(p).append(",").append(tk).append(",").append(o.optString("ct0")).append(",")
                   .append(o.optString("uid")).append(",").append(o.optString("email")).append(",")
                   .append(o.optString("time")).append("\n");
            }
            writeExtFile(new File(EXT_DIR, "XMaker_Accounts.txt"), txt.toString());
            writeExtFile(new File(EXT_DIR, "XMaker_Accounts.csv"), csv.toString());
        } catch (Exception ignored) {}
    }

    public static boolean isValidJsonObject(String s) {
        try {
            if (s == null || s.trim().isEmpty()) return false;
            new JSONObject(s.trim());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String readExtFile(File f) {
        try {
            if (!f.exists()) return "";
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf);
            fis.close();
            return n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8) : "";
        } catch (Exception e) {
            return "";
        }
    }

    private void writeExtFile(File f, String content) {
        try {
            File dir = f.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.close();
        } catch (Exception ignored) {}
    }
}
