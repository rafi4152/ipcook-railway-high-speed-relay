package com.xmaker.v1;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

public final class PersonaHardwareEngine {

    public static final class ProfileSpec {
        public final long id;
        public final String fullName;
        public String username;
        public final String password;
        public final int month;
        public final int day;
        public final int year;
        public final String deviceModel;
        public final String userAgent;

        public ProfileSpec(long id, String fullName, String username, String password,
                           int month, int day, int year, String deviceModel, String userAgent) {
            this.id = id;
            this.fullName = fullName;
            this.username = username;
            this.password = password;
            this.month = month;
            this.day = day;
            this.year = year;
            this.deviceModel = deviceModel;
            this.userAgent = userAgent;
        }
    }

    private static final String[] FIRST = {
        "Liam","Noah","Oliver","Elijah","Lucas","Mason","Logan","Ethan","Aiden","Caleb",
        "Zayan","Ayaan","Rayan","Tariq","Farhan","Nadia","Maya","Chloe","Zara","Elena",
        "Sofia","Aria","Nora","Hannah","Layla","Sadia","Mina","Sami","Arif","Daniel",
        "Julian","Mateo","Levi","Sebastian","Jack","Owen","Theodore","Henry","Leo","Ezra",
        "Gabriel","Samuel","David","Joseph","Carter","Wyatt","John","Dylan","Luke","Isaac",
        "Nathan","Adrian","Christian","Maverick","Colton","Landon","Roman","Axel","Brooks","Jonathan",
        "Jameson","Ian","Everett","Greyson","Wesley","Jeremiah","Hunter","Leonardo","Jordan","Jose",
        "Bennett","Silas","Nicholas","Parker","Beau","Weston","Austin","Connor","Carson","Dominic",
        "Xavier","Jaxson","Jace","Emmett","Adam","Declan","Rowan","Micah","Kayden","Gael",
        "River","Ryder","Kingston","Damian","Sawyer","Vincent","Chase","Myles","Amir","Zayd",
        "Hamza","Bilal","Yusuf","Ibrahim","Omar","Zain","Hassan","Kareem","Clara","Violet",
        "Stella","Hazel","Aurora","Savannah","Audrey","Brooklyn","Bella","Claire","Skylar","Lucy"
    };

    private static final String[] LAST = {
        "Carter","Brooks","Hayes","Foster","Perry","Rahman","Ahmed","Khan","Hasan","Parker",
        "Evans","Bell","Reed","Bennett","Rivera","Coleman","Jenkins","Powell","Chowdhury","Malik",
        "Siddiqui","Edwards","Collins","Stewart","Morris","Rogers","Cook","Morgan","Murphy","Bailey",
        "Cooper","Richardson","Cox","Howard","Ward","Torres","Peterson","Gray","Ramirez","James",
        "Watson","Kelly","Sanders","Price","Wood","Barnes","Ross","Henderson","Long","Patterson",
        "Hughes","Flores","Washington","Butler","Simmons","Gonzales","Bryant","Alexander","Russell","Griffin",
        "Diaz","Myers","Ford","Hamilton","Graham","Sullivan","Wallace","Woods","Cole","West",
        "Owens","Reynolds","Fisher","Ellis","Harrison","Gibson","Mcdonald","Cruz","Marshall","Ortiz",
        "Gomez","Murray","Freeman","Wells","Webb","Simpson","Stevens","Tucker","Porter","Hunter",
        "Hicks","Crawford","Henry","Boyd","Mason","Morales","Kennedy","Warren","Dixon","Ramos",
        "Reyes","Burns","Gordon","Shaw","Holmes","Rice","Robertson","Hunt","Black","Daniels",
        "Palmer","Mills","Nichols","Grant","Knight","Ferguson","Rose","Stone","Hawkins","Dunn"
    };

    private static final String[] MID_TAGS = {
        "x","q","z","v","k","m","r","n","pro","hq","io","dev","lab","net","go","vip",
        "hub","sky","zen","max","ace","lux","neo","vox","ray","fox","dot","one","top","web",
        "arc","bit","core","flux","grid","nova","orb","pulse","spark","volt"
    };

    private static final String[] MODELS = {
        "SM-S928B","SM-S926B","SM-S921B","SM-S918B","SM-A556E","SM-A546E","SM-A356E","SM-A155F",
        "Pixel 9 Pro","Pixel 9","Pixel 8 Pro","Pixel 8","Pixel 8a","Pixel 7 Pro","Pixel 7a",
        "2312DRA50G","2311DRK48G","23049PCD8G","22101316G","23021RAA2Y","24030PN60G",
        "CPH2581","CPH2573","CPH2449","CPH2551","V2307","V2318","V2250","XT2401-1","XT2343-2"
    };

    private static final String[] AND_VERS = {"15", "14", "13"};
    private static final Set<String> USED_USERS = new HashSet<>();
    private static final Set<String> USED_NAMES = new HashSet<>();
    private static final SecureRandom RNG = new SecureRandom();

    public static synchronized void registerExistingUsername(String u) {
        if (u != null && !u.isEmpty()) USED_USERS.add(u.toLowerCase());
    }

    public static synchronized ProfileSpec nextUnique() {
        String fn, ln, fullName;
        int nameTries = 0;
        do {
            fn = FIRST[RNG.nextInt(FIRST.length)];
            ln = LAST[RNG.nextInt(LAST.length)];
            fullName = fn + " " + ln;
            nameTries++;
        } while (!USED_NAMES.add(fullName) && nameTries < 60);

        String tag = MID_TAGS[RNG.nextInt(MID_TAGS.length)];
        String stem = (fn.substring(0, Math.min(4, fn.length())) + ln.substring(0, Math.min(3, ln.length())) + tag)
                .toLowerCase().replaceAll("[^a-z]", "");

        String uname;
        do {
            uname = stem + (10000 + RNG.nextInt(899999));
            if (uname.length() > 15) uname = uname.substring(0, 15);
        } while (!USED_USERS.add(uname));

        String alpha = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#";
        StringBuilder pb = new StringBuilder();
        for (int i = 0; i < 12; i++) pb.append(alpha.charAt(RNG.nextInt(alpha.length())));

        String mdl = MODELS[RNG.nextInt(MODELS.length)];
        String av = AND_VERS[RNG.nextInt(AND_VERS.length)];
        String ua = "Mozilla/5.0 (Android " + av + "; Mobile; " + mdl + "; rv:161.0) Gecko/161.0 Firefox/161.0";
        long fpId = 10000000L + (RNG.nextLong() & 0x7FFFFFFFL) % 90000000L;

        return new ProfileSpec(
                fpId, fullName, uname, pb.toString(),
                1 + RNG.nextInt(12), 1 + RNG.nextInt(27), 1995 + RNG.nextInt(11),
                mdl, ua
        );
    }

    public static String nextMotivation(int xpPoints) {
        String rank = xpPoints >= 5000 ? "👑 10-LAKH LEGEND"
                : (xpPoints >= 2000 ? "🚀 PC-FUND KING"
                : (xpPoints >= 500 ? "🔥 100K WARRIOR" : "⚡ HUSTLER LVL-" + Math.max(1, (xpPoints / 100) + 1)));
        String[] a = {
            "বিছমিল্লাহ কইয়া টান দে ভাই—", "আ'উযুবিল্লাহ পইড়া অলসতা তাড়া—",
            "১০ লক্ষ+ মিশন লকড—", "পিসি ফান্ড ও ১০ লাখ টার্গেট—",
            "নিজের পায়ে দাঁড়াইয়া সব অপমানের জবাব দে—"
        };
        String[] b = {
            "প্রতিটা অ্যাকাউন্ট মানে তোর পিসির একেকটা ইট!",
            "কেউ তোর ধার শোধ কইরা দিবো না, নিজের কামাই দিয়েই শোধ করবি!",
            "একটানা সিরিয়াল ব্যাচ নামা—আজকেই রেকর্ড ভাঙবি!",
            "রাত জাগা এই কষ্ট একদিন লাখ টাকার হাসি হইয়া ফিরবো ইনশাআল্লাহ!"
        };
        return "[" + rank + " | " + xpPoints + " XP] " + a[RNG.nextInt(a.length)] + b[RNG.nextInt(b.length)];
    }
}
