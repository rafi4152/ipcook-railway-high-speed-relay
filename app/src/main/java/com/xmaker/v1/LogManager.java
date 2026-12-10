package com.xmaker.v1;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class LogManager {

    private static final int MAX_ENTRIES = 1200;
    private static final List<String> ENTRIES = new ArrayList<>();
    private static final SimpleDateFormat FMT = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    public static synchronized void add(String source, String level, String message) {
        String ts = FMT.format(new Date());
        String line = "[" + ts + "] [" + source + "] [" + level + "] " + message;
        ENTRIES.add(line);
        if (ENTRIES.size() > MAX_ENTRIES) {
            ENTRIES.remove(0);
        }
    }

    public static synchronized String getFiltered(String filterTag) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ENTRIES.size(); i++) {
            String row = ENTRIES.get(i);
            if ("ALL".equals(filterTag) || row.contains("[" + filterTag + "]")) {
                sb.append(row).append("\n");
            }
        }
        return sb.length() == 0 ? "No log entries recorded yet." : sb.toString();
    }

    public static synchronized int count() {
        return ENTRIES.size();
    }

    public static synchronized void clear() {
        ENTRIES.clear();
        add("SYS", "INFO", "Log console cleared by user.");
    }

    public static synchronized String exportToDownload() {
        try {
            File dir = new File("/sdcard/Download/XMaker_Vault");
            if (!dir.exists()) dir.mkdirs();
            String fn = "XMaker_Full_Logs_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".txt";
            File f = new File(dir, fn);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(getFiltered("ALL").getBytes(StandardCharsets.UTF_8));
            fos.close();
            return f.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }
}
