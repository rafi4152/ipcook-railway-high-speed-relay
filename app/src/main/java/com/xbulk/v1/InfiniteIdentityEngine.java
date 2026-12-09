package com.xbulk.v1;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

public final class InfiniteIdentityEngine {

    public static final class Identity {
        public final String fullName;
        public final String username;
        public final String password;
        public final int month;
        public final int day;
        public final int year;

        public Identity(String fullName, String username, String password, int month, int day, int year) {
            this.fullName = fullName;
            this.username = username;
            this.password = password;
            this.month = month;
            this.day = day;
            this.year = year;
        }
    }

    private static final String[] FIRST = {
        "Liam", "Noah", "Oliver", "Elijah", "Lucas", "Mason", "Logan", "Ethan", "Aiden", "Caleb",
        "Zayan", "Ayaan", "Rayan", "Tariq", "Farhan", "Nadia", "Maya", "Chloe", "Zara", "Elena",
        "Sofia", "Aria", "Nora", "Hannah", "Layla", "Sadia", "Mina", "Sami", "Arif", "Daniel",
        "Julian", "Mateo", "Levi", "Sebastian", "Jack", "Owen", "Theodore", "Henry", "Leo", "Ezra"
    };

    private static final String[] LAST = {
        "Carter", "Brooks", "Hayes", "Bennett", "Rivera", "Foster", "Coleman", "Jenkins", "Perry", "Powell",
        "Rahman", "Ahmed", "Khan", "Hasan", "Chowdhury", "Malik", "Siddiqui", "Parker", "Evans", "Edwards",
        "Collins", "Stewart", "Morris", "Rogers", "Reed", "Cook", "Morgan", "Bell", "Murphy", "Bailey",
        "Cooper", "Richardson", "Cox", "Howard", "Ward", "Torres", "Peterson", "Gray", "Ramirez", "James"
    };

    private static final Set<String> USED_USERS = new HashSet<>();
    private static final Set<String> USED_PASS = new HashSet<>();
    private static final SecureRandom RNG = new SecureRandom();

    public static synchronized Identity nextIdentity() {
        String fn = FIRST[RNG.nextInt(FIRST.length)];
        String ln = LAST[RNG.nextInt(LAST.length)];
        String base = (fn + ln.substring(0, Math.min(4, ln.length()))).toLowerCase();

        String uname;
        do {
            uname = base + (1000 + RNG.nextInt(899999));
            if (uname.length() > 15) uname = uname.substring(0, 15);
        } while (!USED_USERS.add(uname));

        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#";
        String pass;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12; i++) sb.append(alphabet.charAt(RNG.nextInt(alphabet.length())));
            pass = sb.toString();
        } while (!USED_PASS.add(pass));

        int m = 1 + RNG.nextInt(12);
        int d = 1 + RNG.nextInt(27);
        int y = 1995 + RNG.nextInt(10);
        return new Identity(fn + " " + ln, uname, pass, m, d, y);
    }

    public static String nextMotivation() {
        String[] lead = {
            "🔥 বিছমিল্লাহ কইয়া টান দে ভাই—", "⚡ আ'উযুবিল্লাহ পইড়া অলসতা তাড়া—",
            "💰 ১০ লক্ষ+ মিশন লকড—", "🚀 পিসি ফান্ড ও ১০ লাখ টার্গেট—",
            "🏆 গোপাল ভাঁড়ের মতো স্পিডে আগা—", "👑 নিজের পায়ে দাঁড়াইয়া জবাব দে—"
        };
        String[] body = {
            "প্রতিটা অ্যাকাউন্ট মানে তোর ১০ লক্ষ+ টার্গেটের একেকটা ইট!",
            "কেউ তোর ধার শোধ কইরা দিবো না, নিজের কামাই দিয়েই শোধ করবি!",
            "Gecko ইঞ্জিন + Turbo Blocker চালু আছে—একটানা ব্যাচ নামা!",
            "রাত জাগা এই কষ্ট একদিন লাখ টাকার হাসি হইয়া ফিরবো ইনশাআল্লাহ!",
            "অলসতা শয়তানের ধোঁকা—১ সেকেন্ডও সময় নষ্ট করিস না!",
            "প্রতি ৪ অ্যাকাউন্ট পর ৩ সেকেন্ড Airplane Mode অন-অফ কইরা টান দে!"
        };
        return lead[RNG.nextInt(lead.length)] + body[RNG.nextInt(body.length)];
    }
}
