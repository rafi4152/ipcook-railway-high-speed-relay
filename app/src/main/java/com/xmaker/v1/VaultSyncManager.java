package com.xmaker.v1;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public final class VaultSyncManager {

    public static final String EXT_DIR = "/sdcard/Download/XMaker_Vault";
    private final SharedPreferences prefs;

    public VaultSyncManager(Context ctx) {
        this.prefs = ctx.getSharedPreferences("xmaker_v1_internal_vault", Context.MODE_PRIVATE);
        ensureSyncedOnBoot();
        JSONArray existing = getAccounts();
        for (int i = 0; i < existing.length(); i++) {
            JSONObject o = existing.optJSONObject(i);
            if (o != null) PersonaHardwareEngine.registerExistingUsername(o.optString("username"));
        }
    }

    public static String defaultConfigJson() {
        return "{\n" +
               "  \"gridCount\": 4,\n" +
               "  \"zoomPercent\": 44,\n" +
               "  \"slotBtnHeightDp\": 28,\n" +
               "  \"minDelayMs\": 850,\n" +
               "  \"maxDelayMs\": 1750,\n" +
               "  \"djSpeedMs\": 450,\n" +
               "  \"djGlowLevel\": 85,\n" +
               "  \"soundEnabled\": true,\n" +
               "  \"hapticLevel\": 80,\n" +
               "  \"batteryLiteMode\": true,\n" +
               "  \"pulseEnabled\": true,\n" +
               "  \"exportLegacy0000\": false,\n" +
               "  \"startupUrl\": \"https://x.com/i/flow/signup\"\n" +
               "}";
    }

    public static String defaultMacroJson() {
        return "{\n" +
               "  \"macroName\": \"auto_x_signup_full_50follow\",\n" +
               "  \"steps\": [\n" +
               "    {\"action\": \"tap\", \"text\": \"Create account\", \"testId\": \"signupButton\", \"delayMs\": 1000},\n" +
               "    {\"action\": \"tap\", \"text\": \"Use email instead\", \"delayMs\": 550},\n" +
               "    {\"action\": \"fill\", \"selector\": \"input[name=\\\"name\\\"]\", \"value\": \"{{NAME}}\", \"delayMs\": 350},\n" +
               "    {\"action\": \"fill\", \"selector\": \"input[name=\\\"email\\\"]\", \"value\": \"{{EMAIL}}\", \"delayMs\": 350},\n" +
               "    {\"action\": \"select\", \"selector\": \"select:0\", \"value\": \"{{DOB_M}}\", \"delayMs\": 300},\n" +
               "    {\"action\": \"select\", \"selector\": \"select:1\", \"value\": \"{{DOB_D}}\", \"delayMs\": 300},\n" +
               "    {\"action\": \"select\", \"selector\": \"select:2\", \"value\": \"{{DOB_Y}}\", \"delayMs\": 400},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"testId\": \"ocfEnterTextNextButton\", \"delayMs\": 1100},\n" +
               "    {\"action\": \"pause_otp\", \"delayMs\": 900},\n" +
               "    {\"action\": \"fill\", \"selector\": \"input[name=\\\"password\\\"]\", \"value\": \"{{PASSWORD}}\", \"delayMs\": 450},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"delayMs\": 1100},\n" +
               "    {\"action\": \"tap\", \"text\": \"Continue\", \"delayMs\": 1000},\n" +
               "    {\"action\": \"select_topics\", \"count\": 7, \"delayMs\": 750},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"delayMs\": 950},\n" +
               "    {\"action\": \"follow_accounts\", \"count\": 55, \"delayMs\": 950},\n" +
               "    {\"action\": \"tap\", \"text\": \"Next\", \"delayMs\": 950}\n" +
               "  ]\n" +
               "}";
    }

    public static String defaultRulesJson() {
        return "{\n" +
               "  \"autoClearWrongOtp\": true,\n" +
               "  \"otpErrorKeywords\": [\"incorrect\", \"wrong code\", \"invalid code\", \"code is invalid\", \"please try again\", \"expired\"],\n" +
               "  \"minTopics\": 5,\n" +
               "  \"maxTopics\": 10,\n" +
               "  \"followTarget\": 55\n" +
               "}";
    }

    public static String defaultScriptsJson() {
        return "{\n" +
               "  \"scripts\": [\n" +
               "    {\n" +
               "      \"name\": \"🔥 Warmup: Scroll + 5 Likes + 3 Follows\",\n" +
               "      \"code\": \"(async()=>{for(let i=0;i<6;i++){window.scrollBy(0,450);await new Promise(r=>setTimeout(r,700));const lk=document.querySelector('[data-testid=\\\"like\\\"]');if(lk)lk.click();const fl=Array.from(document.querySelectorAll('[role=\\\"button\\\"]')).find(b=>b.innerText==='Follow');if(fl)fl.click();}})();\"\n" +
               "    },\n" +
               "    {\n" +
               "      \"name\": \"👥 Follow 50+ Until Limit\",\n" +
               "      \"code\": \"(async()=>{for(let r=0;r<12;r++){if(document.body.innerText.toLowerCase().includes('unable to follow'))break;document.querySelectorAll('[role=\\\"button\\\"]').forEach(b=>{if(b.innerText==='Follow')b.click();});window.scrollBy(0,500);await new Promise(k=>setTimeout(k,600));}})();\"\n" +
               "    },\n" +
               "    {\n" +
               "      \"name\": \"⏭️ Click Continue / Next / Skip\",\n" +
               "      \"code\": \"Array.from(document.querySelectorAll('button,[role=\\\"button\\\"]')).forEach(b=>{if(/^(continue|next|skip for now)$/i.test(b.innerText.trim()))b.click();});\"\n" +
               "    }\n" +
               "  ]\n" +
               "}";
    }

    public void ensureSyncedOnBoot() {
        syncJsonFile("config.json", "json_config", defaultConfigJson());
        syncJsonFile("macro_flow.json", "json_macro", defaultMacroJson());
        syncJsonFile("rules.json", "json_rules", defaultRulesJson());
        syncJsonFile("scripts.json", "json_scripts", defaultScriptsJson());
        syncAccountsVault();
    }

    private void syncJsonFile(String fileName, String prefKey, String fallback) {
        String internal = prefs.getString(prefKey, "");
        File extFile = new File(EXT_DIR, fileName);
        String external = readExtFile(extFile);

        if (!internal.isEmpty() && isValidJsonObject(internal)) {
            if (external.isEmpty() || !isValidJsonObject(external)) {
                writeExtFile(extFile, internal);
            } else if (!external.equals(internal)) {
                prefs.edit().putString(prefKey, external).apply();
            }
        } else if (!external.isEmpty() && isValidJsonObject(external)) {
            prefs.edit().putString(prefKey, external).apply();
        } else {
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
        if ("scripts.json".equals(key)) return prefs.getString("json_scripts", defaultScriptsJson());
        return prefs.getString("json_rules", defaultRulesJson());
    }

    public boolean saveJsonValidated(String fileName, String rawJson) {
        if (!isValidJsonObject(rawJson)) return false;
        String prefKey = "config.json".equals(fileName) ? "json_config"
                : ("macro_flow.json".equals(fileName) ? "json_macro"
                : ("scripts.json".equals(fileName) ? "json_scripts" : "json_rules"));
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
