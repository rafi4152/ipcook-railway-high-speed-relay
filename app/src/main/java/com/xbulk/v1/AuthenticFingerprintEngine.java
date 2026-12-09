package com.xbulk.v1;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

public final class AuthenticFingerprintEngine {

    public static final class FingerprintSpec {
        public final long fpId;
        public final String model;
        public final String androidVer;
        public final String geckoVer;
        public final String userAgent;
        public final String locale;
        public final int cores;
        public final int memoryGb;

        public FingerprintSpec(long fpId, String model, String androidVer, String geckoVer,
                               String userAgent, String locale, int cores, int memoryGb) {
            this.fpId = fpId;
            this.model = model;
            this.androidVer = androidVer;
            this.geckoVer = geckoVer;
            this.userAgent = userAgent;
            this.locale = locale;
            this.cores = cores;
            this.memoryGb = memoryGb;
        }
    }

    private static final String[] REAL_MODELS = {
        "RMX3834", "RMX3710", "RMX3840", "RMX3771", "RMX3630", "RMX3363", "RMX3472", "RMX3561", "RMX3890", "RMX3930",
        "SM-S928B", "SM-S926B", "SM-S921B", "SM-S918B", "SM-S911B", "SM-A556E", "SM-A546E", "SM-A356E", "SM-A346E", "SM-A256E",
        "SM-A155F", "SM-M556B", "SM-M346B", "SM-F946B", "SM-F731B", "SM-G998B", "SM-G991B", "SM-S908E", "SM-A736B", "SM-M536B",
        "2312DRA50G", "2311DRK48G", "23049PCD8G", "22101316G", "23021RAA2Y", "23129RAA4G", "24030PN60G", "23078PND5G", "2201116SG", "2109119DG",
        "CPH2581", "CPH2573", "CPH2449", "CPH2551", "CPH2493", "CPH2591", "CPH2451", "CPH2381", "CPH2415", "CPH2607",
        "V2307", "V2318", "V2250", "V2309", "V2244", "V2327", "V2227", "V2145", "V2337", "V2231",
        "Pixel 9 Pro", "Pixel 9", "Pixel 8 Pro", "Pixel 8", "Pixel 8a", "Pixel 7 Pro", "Pixel 7", "Pixel 7a", "Pixel 6 Pro", "Pixel 6a",
        "XT2401-1", "XT2343-2", "XT2301-4", "XT2201-2", "XT2315-1", "A065", "A063", "A142", "TECNO CK7n", "TECNO LH8n",
        "Infinix X6833B", "Infinix X6837", "Infinix X6711", "Infinix X6850", "M2102J20SG", "22041216G", "2211133G", "2306EPN60G", "SM-A536E", "SM-A528B"
    };

    private static final String[] ANDROID_VERS = {"15", "14", "13", "12"};
    private static final String[] GECKO_VERS = {
        "130.0", "131.0", "132.0", "133.0", "134.0", "135.0", "136.0", "137.0",
        "138.0", "139.0", "140.0", "141.0", "142.0", "143.0", "144.0", "145.0",
        "146.0", "147.0", "148.0", "149.0", "150.0", "151.0", "152.0", "153.0",
        "154.0", "155.0", "156.0", "157.0", "158.0", "159.0", "160.0", "161.0"
    };
    private static final String[] LOCALES = {"en-US", "en-GB", "en-CA", "en-AU", "en-IN", "en-SG", "en-NZ", "en-IE", "en-ZA", "en-PH", "en-MY", "en-BD"};
    private static final int[][] HW = {{8, 8}, {8, 12}, {8, 6}, {6, 6}, {8, 16}, {4, 4}};

    private static final Set<Long> USED = new HashSet<>();
    private static final SecureRandom RNG = new SecureRandom();

    public static synchronized FingerprintSpec nextUnique() {
        long seed;
        do {
            seed = (RNG.nextLong() & 0x7FFFFFFFFFFFFFFFL) % 162201600L;
        } while (!USED.add(seed));

        int mIdx = (int) (seed % REAL_MODELS.length);
        long r1 = seed / REAL_MODELS.length;
        int aIdx = (int) (r1 % ANDROID_VERS.length);
        long r2 = r1 / ANDROID_VERS.length;
        int gIdx = (int) (r2 % GECKO_VERS.length);
        long r3 = r2 / GECKO_VERS.length;
        int lIdx = (int) (r3 % LOCALES.length);
        long r4 = r3 / LOCALES.length;
        int hIdx = (int) (r4 % HW.length);

        String model = REAL_MODELS[mIdx];
        String andVer = ANDROID_VERS[aIdx];
        String gecko = GECKO_VERS[gIdx];
        String locale = LOCALES[lIdx];
        int cores = HW[hIdx][0];
        int mem = HW[hIdx][1];

        String ua = "Mozilla/5.0 (Android " + andVer + "; Mobile; " + model + "; rv:" + gecko + ") Gecko/" + gecko + " Firefox/" + gecko;
        return new FingerprintSpec(seed + 1L, model, andVer, gecko, ua, locale, cores, mem);
    }

    public static int usedCount() {
        return USED.size();
    }
}
