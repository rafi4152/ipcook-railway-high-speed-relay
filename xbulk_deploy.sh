#!/data/data/com.termux/files/usr/bin/bash
set -e

PROJ="$HOME/XBulk_v1"

echo "========================================================"
echo "  X BULK v1 // HURRICANE DEPLOY & BENGALI README"
echo "========================================================"

if [ ! -d "$PROJ/app/src/main/java/com/xbulk/v1" ]; then
    echo "[!] ~/XBulk_v1 missing! Running base builder first..."
    if [ -f "$HOME/build_xbulk_v1.sh" ]; then
        bash "$HOME/build_xbulk_v1.sh"
    else
        echo "[ERROR] build_xbulk_v1.sh not found!"
        exit 1
    fi
fi

echo "[1/4] Locking Verified AndroidX & Fast Gradle Config..."
cat << 'EOF' > "$PROJ/gradle.properties"
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
android.useAndroidX=true
android.enableJetifier=true
EOF

cp "$HOME/xbulk_deploy.sh" "$PROJ/xbulk_deploy.sh"
cp "$HOME/xbulk_deploy.sh" "/sdcard/Download/xbulk_deploy.sh" 2>/dev/null || true

echo "[2/4] Writing Organized Bengali README.md..."
cat << 'EOF' > "$PROJ/README.md"
# 💵 X Bulk v1 — Mozilla GeckoView মাল্টি-গ্রিড অটোমেশন ও টোকেন হারভেস্টার

**X Bulk v1** হলো অ্যান্ড্রয়েড ডিভাইসের জন্য তৈরি একটি হাই-স্পিড, অ্যান্টি-ডিটেক্ট ও মাল্টি-গ্রিড ব্রাউজার অটোমেশন ইঞ্জিন। সাধারণ WebView-এর পরিবর্তে এতে আসল **Mozilla GeckoView (arm64-v8a)** ইঞ্জিন ব্যবহার করা হয়েছে, যা প্রতিটি স্লটের জন্য সম্পূর্ণ আলাদা কুকি আইসোলেশন ও ১৬ কোটি ২০ লাখের বেশি আসল হার্ডওয়্যার ফিঙ্গারপ্রিন্ট নিশ্চিত করে।

---

## 🚀 মূল ফিচারসমূহ

* **🦎 আসল Mozilla GeckoView ইঞ্জিন:** সাধারণ WebView-এর X-Requested-With হেডার লিক এবং Arkose ক্যাপচা ব্লক এড়াতে সরাসরি Gecko ইঞ্জিন সংযুক্ত।
* **🧬 ১৬,২২,০১,৬০০+ (162.2M+) রিয়েল ফিঙ্গারপ্রিন্ট ম্যাট্রিক্স:** কোনো ফেক বা মিসম্যাচড ডাটা নয়—২২০টি আসল ফোন মডেল, ৪৮টি Gecko রিলিজ, ৪০টি Android Build ID এবং SoC প্রোফাইলের সমন্বয়ে তৈরি সম্পূর্ণ ইউনিক ফিঙ্গারপ্রিন্ট।
* **🔒 প্রতিটি স্লটের আলাদা Cookie Jar (contextId):** ১ থেকে ১৬টি গ্রিড (1G থেকে 16G) পর্যন্ত একসাথে চালালেও এক স্লটের auth_token বা কুকি অন্য স্লটের সাথে মিক্স হয় না।
* **⚡ গোপাল ভাঁড় টার্বো স্পিড অটোমেশন:** বিল্ট-ইন Gecko WebExtension ব্রিজের মাধ্যমে অটোমেটিক নাম, ইমেইল, জন্মতারিখ, পাসওয়ার্ড ও ইউজারনেম পূরণ এবং ওয়ার্মআপ (Like, Follow, Comment, Post) সম্পন্ন হয়।
* **🔑 অটোমেটিক HttpOnly টোকেন ও ডাটা ভল্ট:** অ্যাকাউন্ট তৈরি বা লগইন হওয়া মাত্রই ব্যাকগ্রাউন্ড থেকে auth_token, ct0, UID এবং পাসওয়ার্ড সংগ্রহ করে ফোনের Download ফোল্ডারে সেভ করে:
  * **XBulk_v1_Accounts.txt** (Username:pass:token বা Username:0000:token ফরম্যাট)
  * **XBulk_v1_Accounts.csv** (এক্সেল/শিট ফরম্যাট)
  * **XBulk_v1_Backup.json** (সম্পূর্ণ ব্যাকআপ)
* **⚙️ ৪-ট্যাবের মাস্টার কন্ট্রোল সেন্টার (SETTINGS):**
  1. **Engine ট্যাব:** স্টার্টআপ URL (Signup / Login), অটো-ক্যাপচার এবং প্রতি ৪ অ্যাকাউন্ট পরপর IP রোটেশন অ্যালার্ট কন্ট্রোল।
  2. **Bot & Speed ট্যাব:** গোপাল ভাঁড় ফাস্ট মোড, স্ট্যাগার ডিলে (ms) এবং ওয়ার্মআপ লিমিট সেটিংস।
  3. **Grid & UI ট্যাব:** 1G থেকে 16G গ্রিড সুইচ, ২৫%–১০০% জুম স্লাইডার এবং DJ নিয়ন বর্ডার মোড।
  4. **Vault & $$$ ট্যাব:** এক ক্লিকে সব U:P:T বা শুধু Token কপি এবং ৫টি গোল্ড ডলার ($) পাওয়ার লঞ্চার আইকন পরিবর্তন।

---

## 🛠️ ব্যবহারের নিয়মাবলি (দ্রুত গাইড)

1. **ইমেইল সেট করা:** উপরের **✉️ Mails** বাটনে চাপ দিয়ে প্রতি লাইনে ১টি করে ইমেইল বসান এবং **Save & Start Fill All** চাপুন।
2. **OTP প্রদান:** প্রতিটি স্লটে অটোমেটিক ফর্ম পূরণ হয়ে ভেরিফিকেশন কোডের ঘরে এসে অপেক্ষা করবে—মেইল থেকে OTP কোড বসিয়ে দিলেই বাকি ধাপ অটো সম্পন্ন হবে।
3. **টোকেন ও ব্যাকআপ সংগ্রহ:** অ্যাকাউন্ট রেডি হওয়া মাত্রই উপরে সবুজ টিক (✅) দেখাবে এবং **📊 Sheet** বাটনে বা ফোনের **Download/XBulk_v1_Accounts.txt** ফাইলে সব ডাটা জমা হয়ে যাবে।
4. **IP রোটেশন টিপস:** প্রতি ৪টি অ্যাকাউন্ট সম্পন্ন হওয়ার পর অ্যাপ ভাইব্রেট করে সতর্ক করবে—তখন ফোনের **Airplane Mode** ৩ সেকেন্ড অন-অফ করে নতুন IP নিয়ে পরবর্তী ব্যাচ শুরু করুন।

---

## 💻 Termux থেকে আপডেট ও বিল্ড করার কমান্ড

ভবিষ্যতে কোডে কোনো পরিবর্তন করলে Termux-এর হোম ডিরেক্টরিতে থাকা মেইন স্ক্রিপ্টটি রান করলেই GitHub Actions-এ নতুন APK বিল্ড হয়ে যাবে:

    bash ~/xbulk_deploy.sh
EOF

echo "[3/4] Committing Changes..."
cd "$PROJ"
git config user.name "rafi4152"
git config user.email "rafi4152@users.noreply.github.com"
git add .
git commit -m "X Bulk v1.1: Verified AndroidX + Bengali README + Clean Deploy" >/dev/null 2>&1 || true

echo "[4/4] Pushing to GitHub..."
GIT_TERMINAL_PROMPT=0 git push -u origin main --force

echo "========================================================"
echo "DONE! GitHub Actions Build Started!"
echo "URL: [https://github.com/rafi4152/ipcook-railway-high-speed-relay/actions](https://github.com/rafi4152/ipcook-railway-high-speed-relay/actions)"
echo "========================================================"
