package com.xmaker.v1;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Two-Way Live Sync Manager between Internal Storage and /sdcard/Download/XMaker_Vault/
 * Guarantees:
 * 1. Deleting /sdcard/Download/XMaker_Vault/ recreates it from Internal Storage automatically.
 * 2. Clearing App Data restores config.json, macro_flow.json, rules.json & accounts from Download folder!
 */
public final class VaultSyncManager {

    public static final String EXT_DIR = "/sdcard/Download/XMaker_Vault";
    private final SharedPreferences prefs;

    public VaultSyncManager(Context ctx) {
        this.prefs = ctx.getSharedPreferences("xmaker_v1_internal_vault", Context.MODE_PRIVATE);
        ensureSyncedOnBoot();
    }

    public static String defaultConfigJson() {
        return "{\n" +
               "  \"gridCount\": 4,\n" +
               "  \"minDelayMs\": 1000,\n" +
               "  \"maxDelayMs\": 2100,\n" +
               "  \"batteryLiteMode\": true,\n" +
               "  \"exportLegacy0000\": false,\n" +
               "  \"startupUrl\": \"https://x.com/i/flow/signup\"\n" +
               "}";
    }

    public static String defaultMacroJson() {
        return "{\n" +
               "  \"macroName\": \"default_x_signup\",\n" +
               "  \"steps\": [\n" +
               "    {\"action\": \"tap\", \"text\": \"Create account\", \"testId\": \"signupButton\", \"delayMs\": 1100},\n" +
               "    {\"action\": \"tap\", \"text\": \"Use email instead\", \"delayMs\": 600},\n" +
               "    {\"action\": \"fill\", \"selector\": \"input[name=\\\"name\\\"]\", \"value\": \"{{NAME}}\", \"delayMs\": 400},\n" +
               "    {\"action\": \"fill\", \"selector\": \"input[name=\\\"email\\\"]\", \"value\": \"{{EMAIL}}\", \"delayMs\": 400},\n" +
               "    {\"action\": \"select\", \"selector\": \"select:0\", \"value\": \"{{DOB_M}}\", \"delayMs\": 300},\n" +
               "    {\"action\": \"select\", \"selector\": \"select:1\", \"value\": \"{{DOB_D}}\", \"delayMs\": 300},\n" +
               "    {\"action\": \"select\", \"selector\": \"select:2\", \"value\": \"{{DOB_Y}}\", \"delayMs\": 400},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"testId\": \"ocfEnterTextNextButton\", \"delayMs\": 1200},\n" +
               "    {\"action\": \"pause_otp\", \"delayMs\": 1000},\n" +
               "    {\"action\": \"fill\", \"selector\": \"input[name=\\\"password\\\"]\", \"value\": \"{{PASSWORD}}\", \"delayMs\": 500},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"delayMs\": 1200},\n" +
               "    {\"action\": \"select_topics\", \"count\": 3, \"delayMs\": 800},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"delayMs\": 1000},\n" +
               "    {\"action\": \"follow_accounts\", \"count\": 25, \"delayMs\": 1000},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"delayMs\": 1000}\n" +
               "  ]\n" +
               "}";
    }

    public static String defaultRulesJson() {
        return "{\n" +
               "  \"autoClearWrongOtp\": true,\n" +
               "  \"otpErrorKeywords\": [\"incorrect\", \"wrong code\", \"invalid code\", \"code is invalid\", \"please try again\", \"expired\"],\n" +
               "  \"minTopics\": 3,\n" +
               "  \"followTarget\": 25\n" +
               "}";
    }

    public void ensureSyncedOnBoot() {
        syncJsonFile("config.json", "json_config", defaultConfigJson());
        syncJsonFile("macro_flow.json", "json_macro", defaultMacroJson());
        syncJsonFile("rules.json", "json_rules", defaultRulesJson());
        syncAccountsVault();
    }

    private void syncJsonFile(String fileName, String prefKey, String fallback) {
        String internal = prefs.getString(prefKey, "");
        File extFile = new File(EXT_DIR, fileName);
        String external = readExtFile(extFile);

        if (!internal.isEmpty() && isValidJsonObject(internal)) {
            // Internal exists -> ensure external folder/file exists
            if (external.isEmpty() || !isValidJsonObject(external)) {
                writeExtFile(extFile, internal);
            } else if (!external.equals(internal)) {
                // External was edited by user -> pull valid external into internal
                prefs.edit().putString(prefKey, external).apply();
            }
        } else if (!external.isEmpty() && isValidJsonObject(external)) {
            // App data was cleared -> restore from Download/XMaker_Vault!
            prefs.edit().putString(prefKey, external).apply();
        } else {
            // Fresh install -> seed both
            prefs.edit().putString(prefKey, fallback).apply();
            writeExtFile(extFile, fallback);
        }
    }

    private void syncAccountsVault() {
        String internal = prefs.getString("vault_accounts", "");
        File extJson = new File(EXT_DIR, "accounts_vault.json");
        String external = readExtFile(extJson);
        if (!internal.isEmpty()) {
            if (external.isEmpty()) writeExtFile(extJson, internal);
        } else if (!external.isEmpty()) {
            prefs.edit().putString("vault_accounts", external).apply();
        } else {
            prefs.edit().putString("vault_accounts", "[]").apply();
            writeExtFile(extJson, "[]");
        }
    }

    public String getJson(String key) {
        ensureSyncedOnBoot();
        if ("config.json".equals(key)) return prefs.getString("json_config", defaultConfigJson());
        if ("macro_flow.json".equals(key)) return prefs.getString("json_macro", defaultMacroJson());
        return prefs.getString("json_rules", defaultRulesJson());
    }

    public boolean saveJsonValidated(String fileName, String rawJson) {
        if (!isValidJsonObject(rawJson)) return false;
        String prefKey = "config.json".equals(fileName) ? "json_config" : ("macro_flow.json".equals(fileName) ? "json_macro" : "json_rules");
        prefs.edit().putString(prefKey, rawJson).apply();
        writeExtFile(new File(EXT_DIR, fileName), rawJson);
        return true;
    }

    public JSONArray getAccounts() {
        syncAccountsVault();
        try { return new JSONArray(prefs.getString("vault_accounts", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    public void saveAccounts(JSONArray arr, boolean legacy0000) {
        try {
            String pretty = arr.toString(2);
            prefs.edit().putString("vault_accounts", pretty).apply();
            writeExtFile(new File(EXT_DIR, "accounts_vault.json"), pretty);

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
