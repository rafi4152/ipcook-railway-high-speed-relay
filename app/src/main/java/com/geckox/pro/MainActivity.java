package com.geckox.pro;
import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.graphics.*;import android.graphics.drawable.GradientDrawable;
import android.os.*;import android.text.TextUtils;import android.util.*;import android.view.*;import android.widget.*;
import org.json.*;import org.mozilla.geckoview.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.security.SecureRandom;import java.util.*;

public class MainActivity extends Activity {
    private static GeckoRuntime sRt; private static WebExtension sExt; private static final int MAX = 4;
    private final GeckoView[] gvs = new GeckoView[MAX]; private final GeckoSession[] sess = new GeckoSession[MAX];
    private final LinearLayout[] cards = new LinearLayout[MAX]; private final TextView[] heads = new TextView[MAX];
    private final String[] U = new String[MAX], P = new String[MAX], T = new String[MAX], UA = new String[MAX];
    private final boolean[] S = new boolean[MAX]; private final Set<String> usedU = new HashSet<>(), usedUA = new HashSet<>();
    private final List<String> logs = new ArrayList<>(); private final SecureRandom rng = new SecureRandom();
    private final Handler h = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs; private GridLayout grid; private TextView status;
    private int active = 0, gen = 1; private GeckoSession.PermissionDelegate.Callback permCb;

    private static final String[] FN={"liam","noah","oliver","elijah","james","lucas","henry","theo","jack","levi","alex","mason","ethan","daniel","jacob","logan","emma","olivia","ava","sophia","mia","amelia","harper","luna","ella","aria","grace","chloe","nora","lily","zoe","aryan","zayan","araf","rafi","farhan","tariq","nadia","sara","zara","kenji","haruto","ren","sora","yuto","sakura","hina","mateo","diego","sofia","lucia","hugo","pablo","adrian"};
    private static final String[] LN={"smith","johnson","williams","brown","jones","garcia","miller","davis","wilson","taylor","moore","thomas","white","harris","clark","lewis","walker","hall","allen","young","king","wright","scott","green","baker","adams","nelson","hill","carter","parker","evans","edwards","collins","morris","murphy","cook","rogers","morgan","cooper","reed","kelly","howard","kim","cox","ward","watson","brooks","wood","gray","james","bennett","price","ross","patel","santos","silva","costa","lima","tanaka","suzuki","sato","ito"};
    private static final String[] TG={"pro","sky","zen","max","hub","ace","lux","neo","vox","ray","fox","dot","run","fly","jet","arc","bit","dev","ion","nova","peak","sync","tech","volt","wave","star","gold"};
    private static final String[] FX={"131.0","132.0","133.0","134.0","135.0","136.0","137.0","138.0","139.0","140.0"};
    private static final String[] AV={"12","13","14","15","16"};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> addLog("ERR: " + Log.getStackTraceString(e)));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("gx4", MODE_PRIVATE); gen = prefs.getInt("g", 1);
        try { JSONArray a = new JSONArray(prefs.getString("a", "[]")); for (int i=0;i<a.length();i++) usedU.add(a.getJSONObject(i).optString("u").toLowerCase()); } catch (Exception ignored) {}

        if (sRt == null) {
            sRt = GeckoRuntime.create(getApplicationContext(), new GeckoRuntimeSettings.Builder().javaScriptEnabled(true).build());
            sRt.getWebExtensionController().installBuiltIn("resource://android/assets/ext/").accept(ext -> { sExt = ext; if (ext != null) for (int i=0;i<MAX;i++) bindExt(i); });
        }

        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.parseColor("#050810"));
        HorizontalScrollView hsv = new HorizontalScrollView(this); hsv.setBackgroundColor(Color.parseColor("#0F172A"));
        LinearLayout bar = new LinearLayout(this); bar.setPadding(dp(4),dp(4),dp(4),dp(4));
        bar.addView(chip("🔲 4-Grid","#00FF9D",Color.BLACK,v->setGrid(4)));
        bar.addView(chip("🌓 2-Grid","#38BDF8",Color.BLACK,v->setGrid(2)));
        bar.addView(chip("📱 1-Grid","#0EA5E9",Color.BLACK,v->setGrid(1)));
        bar.addView(chip("♻️ ResetAll","#EF4444",Color.WHITE,v->{for(int i=0;i<MAX;i++)resetSlot(i,false);toast("♻️ All 4 Reset!");}));
        bar.addView(chip("📋 Copy U:P:T","#10B981",Color.BLACK,v->copyUPT(active)));
        bar.addView(chip("📦 All U:P:T","#A855F7",Color.WHITE,v->copyAll()));
        bar.addView(chip("📊 Sheet","#EC4899",Color.WHITE,v->showSheet()));
        hsv.addView(bar); root.addView(hsv);

        status = new TextView(this); status.setTextColor(Color.parseColor("#00FF9D")); status.setTextSize(10); status.setTypeface(null,Typeface.BOLD); status.setPadding(dp(6),dp(3),dp(6),dp(3));
        status.setOnClickListener(v -> { copy(U[active]+":"+P[active]); toast("📋 "+U[active]+":"+P[active]); });
        root.addView(status);

        FrameLayout ws = new FrameLayout(this); ws.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1f));
        grid = new GridLayout(this); ws.addView(grid, new FrameLayout.LayoutParams(-1,-1));

        Button bug = new Button(this); bug.setText("🐞 Log"); bug.setTextColor(Color.WHITE); bug.setTextSize(10); bug.setAllCaps(false);
        bug.setPadding(dp(8),dp(3),dp(8),dp(3)); bug.setBackground(pill("#B91C1C",12));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END); blp.setMargins(0,0,dp(8),dp(12));
        bug.setOnClickListener(v -> showLogs()); ws.addView(bug, blp);

        root.addView(ws); setContentView(root);
        for (int i=0;i<MAX;i++) { genProf(i); makeCard(i); }
        setGrid(4);
    }

    private void bindExt(final int i) {
        if (sExt == null || sess[i] == null) return;
        sess[i].getWebExtensionController().setMessageDelegate(sExt, new WebExtension.MessageDelegate() {
            @Override
            public GeckoResult<Object> onMessage(String app, Object msg, WebExtension.MessageSender sender) {
                if (msg instanceof JSONObject) {
                    JSONObject j = (JSONObject) msg;
                    h.post(() -> {
                        String u = j.optString("h").trim(), t = j.optString("a").trim();
                        if (!u.isEmpty()) { U[i] = u; usedU.add(u.toLowerCase()); }
                        if (t.length() > 15) { T[i] = t; if (!S[i]) { S[i] = true; int n = saveAcc(i); toast("✅ S"+(i+1)+" Saved #"+n+": "+U[i]); } }
                        updHead(i); if (i == active) updStatus();
                    });
                }
                return null;
            }
        }, "geckox");
    }

    private void genProf(int i) {
        String u; do { u = FN[rng.nextInt(FN.length)]+LN[rng.nextInt(LN.length)]+TG[rng.nextInt(TG.length)]+(100+rng.nextInt(89999)); if(u.length()>15)u=u.substring(0,15); } while (usedU.contains(u.toLowerCase()));
        usedU.add(u.toLowerCase());
        String ch="ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#"; StringBuilder p=new StringBuilder();
        for(int k=0;k<12;k++) p.append(ch.charAt(rng.nextInt(ch.length())));
        String ua; do { String f=FX[rng.nextInt(FX.length)],a=AV[rng.nextInt(AV.length)]; ua="Mozilla/5.0 (Android "+a+"; Mobile; rv:"+f+") Gecko/"+f+" Firefox/"+f; } while(usedUA.contains(ua)&&usedUA.size()<40);
        usedUA.add(ua); U[i]=u; P[i]=p.toString(); T[i]=""; S[i]=false; UA[i]=ua;
    }

    private void makeCard(final int i) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setBackground(box("#060A12",i==active?"#00FF9D":"#1E293B",5,i==active?2:1));
        LinearLayout hb = new LinearLayout(this); hb.setBackgroundColor(Color.parseColor("#0F172A")); hb.setPadding(dp(4),dp(2),dp(4),dp(2));
        TextView tv = new TextView(this); tv.setTextColor(Color.WHITE); tv.setTextSize(9); tv.setTypeface(null,Typeface.BOLD); tv.setSingleLine(true); tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        tv.setOnClickListener(v -> { setActive(i); copy(U[i]+":"+P[i]); toast("📋 S"+(i+1)+": "+U[i]+":"+P[i]); });
        heads[i]=tv; hb.addView(tv);
        hb.addView(mini("◀","#94A3B8",v->{setActive(i);if(sess[i]!=null)sess[i].goBack();}));
        hb.addView(mini("📋","#10B981",v->{setActive(i);copyUPT(i);}));
        hb.addView(mini("♻️","#F87171",v->{setActive(i);resetSlot(i,true);}));
        c.addView(hb, new LinearLayout.LayoutParams(-1,-2));
        GeckoView gv = new GeckoView(this);
        gv.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_DOWN&&active!=i)setActive(i);return false;});
        c.addView(gv, new LinearLayout.LayoutParams(-1,0,1f));
        cards[i]=c; gvs[i]=gv; openSess(i); updHead(i);
    }

    private void openSess(int i) {
        if(sess[i]!=null)try{sess[i].close();}catch(Exception ignored){}
        gen++; prefs.edit().putInt("g",gen).apply();
        GeckoSession s = new GeckoSession(new GeckoSessionSettings.Builder().useTrackingProtection(false).userAgentOverride(UA[i]).contextId("gx_"+i+"_"+gen).build());
        s.setPermissionDelegate(new GeckoSession.PermissionDelegate(){
            @Override public void onAndroidPermissionsRequest(GeckoSession gs,String[] p,Callback cb){permCb=cb;requestPermissions(p,808);}
            @Override public GeckoResult<Integer> onContentPermissionRequest(GeckoSession gs,ContentPermission p){return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW);}
        });
        s.open(sRt); gvs[i].setSession(s); sess[i]=s; bindExt(i); s.loadUri("https://x.com/i/flow/signup");
    }

    private void resetSlot(int i, boolean t) {
        try{sRt.getStorageController().clearDataFromHost("x.com",StorageController.ClearFlags.ALL);}catch(Exception ignored){}
        genProf(i); openSess(i); updHead(i); updStatus(); if(t)toast("♻️ S"+(i+1)+" Fresh Container Ready!");
    }
    private void setActive(int i) { active=i; for(int k=0;k<MAX;k++)if(cards[k]!=null)cards[k].setBackground(box("#060A12",k==active?"#00FF9D":"#1E293B",5,k==active?2:1)); updStatus(); }
    private void setGrid(int m) {
        grid.removeAllViews(); grid.setColumnCount(m==4?2:1); grid.setRowCount(m==1?1:2);
        for(int i=0;i<m;i++){int sl=(m==1)?active:i;GridLayout.LayoutParams lp=new GridLayout.LayoutParams(GridLayout.spec(m==4?i/2:i,1f),GridLayout.spec(m==4?i%2:0,1f));lp.width=0;lp.height=0;lp.setMargins(dp(2),dp(2),dp(2),dp(2));grid.addView(cards[sl],lp);}
        updStatus();
    }
    private void updHead(int i){if(heads[i]!=null)heads[i].setText("S"+(i+1)+(T[i].isEmpty()?"⏳":"✅")+U[i]+":"+P[i]);}
    private void updStatus(){int n=0;try{n=new JSONArray(prefs.getString("a","[]")).length();}catch(Exception ignored){}status.setText("S"+(active+1)+" ["+(T[active].isEmpty()?"NoTok":"TokOK")+"] "+U[active]+":"+P[active]+" | Saved: "+n);}
    private void copyUPT(int i){if(T[i].isEmpty()){copy(U[i]+":"+P[i]);toast("⚠️ No Token yet — copied U:P");return;}if(!S[i]){S[i]=true;saveAcc(i);}copy(U[i]+":"+P[i]+":"+T[i]);toast("📋 Copied U:P:T!");}
    private int saveAcc(int i){
        try{
            JSONArray a=new JSONArray(prefs.getString("a","[]")); JSONObject o=new JSONObject(); o.put("u",U[i]); o.put("p",P[i]); o.put("t",T[i]); a.put(o);
            prefs.edit().putString("a",a.toString()).apply();
            File d=Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS); d.mkdirs();
            StringBuilder sb=new StringBuilder(); for(int k=0;k<a.length();k++){JSONObject x=a.getJSONObject(k);sb.append(x.optString("u")).append(":").append(x.optString("p")).append(":").append(x.optString("t")).append("\n");}
            FileOutputStream fos=new FileOutputStream(new File(d,"GeckoX_4Grid_Accounts.txt")); fos.write(sb.toString().getBytes(StandardCharsets.UTF_8)); fos.close();
            updStatus(); return a.length();
        }catch(Exception e){return 0;}
    }
    private void copyAll(){try{JSONArray a=new JSONArray(prefs.getString("a","[]"));if(a.length()==0){toast("⚠️ Empty!");return;}StringBuilder sb=new StringBuilder();for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);sb.append(o.optString("u")).append(":").append(o.optString("p")).append(":").append(o.optString("t")).append("\n");}copy(sb.toString().trim());toast("📦 Copied "+a.length()+" U:P:T!");}catch(Exception ignored){}}
    private void showSheet(){try{JSONArray a=new JSONArray(prefs.getString("a","[]"));StringBuilder sb=new StringBuilder();for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);sb.append(i+1).append(". ").append(o.optString("u")).append(":").append(o.optString("p")).append(":").append(o.optString("t")).append("\n\n");}new AlertDialog.Builder(this).setTitle("📊 Saved ("+a.length()+")").setMessage(sb.length()>0?sb.toString():"Empty").setPositiveButton("Copy All",(d,w)->copyAll()).setNegativeButton("Close",null).show();}catch(Exception ignored){}}
    private void addLog(String m){logs.add(m);if(logs.size()>40)logs.remove(0);}
    private void showLogs(){StringBuilder sb=new StringBuilder();for(int i=0;i<MAX;i++)sb.append("S").append(i+1).append(": ").append(U[i]).append(":").append(P[i]).append(" | ").append(UA[i]).append("\n");for(String l:logs)sb.append(l).append("\n");final String out=sb.toString();new AlertDialog.Builder(this).setTitle("🐞 Bug Log").setMessage(out).setPositiveButton("Copy",(d,w)->{copy(out);toast("📋 Copied!");}).setNegativeButton("Close",null).show();}
    @Override public void onRequestPermissionsResult(int rc,String[] p,int[] g){if(rc==808&&permCb!=null){boolean ok=true;for(int r:g)if(r!=PackageManager.PERMISSION_GRANTED)ok=false;if(ok)permCb.grant();else permCb.reject();permCb=null;}}
    private Button chip(String t,String bg,int tc,View.OnClickListener l){Button b=new Button(this);b.setText(t);b.setTextColor(tc);b.setTextSize(10);b.setAllCaps(false);b.setMinimumHeight(0);b.setMinHeight(dp(25));b.setPadding(dp(7),dp(2),dp(7),dp(2));b.setBackground(pill(bg,6));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(dp(2),0,dp(2),0);b.setLayoutParams(lp);b.setOnClickListener(l);return b;}
    private TextView mini(String t,String c,View.OnClickListener l){TextView tv=new TextView(this);tv.setText(t);tv.setTextColor(Color.parseColor(c));tv.setTextSize(10);tv.setPadding(dp(4),0,dp(4),0);tv.setOnClickListener(l);return tv;}
    private GradientDrawable pill(String c,int r){GradientDrawable g=new GradientDrawable();g.setColor(Color.parseColor(c));g.setCornerRadius(dp(r));return g;}
    private GradientDrawable box(String bg,String st,int r,int sw){GradientDrawable g=new GradientDrawable();g.setColor(Color.parseColor(bg));g.setCornerRadius(dp(r));g.setStroke(dp(sw),Color.parseColor(st));return g;}
    private void copy(String s){((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("gx",s));}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private int dp(int v){return(int)TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,v,getResources().getDisplayMetrics());}
}
