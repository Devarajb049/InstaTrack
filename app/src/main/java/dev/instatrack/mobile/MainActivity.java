package dev.instatrack.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.io.*;

public class MainActivity extends Activity {
    private final int BG=Color.rgb(13,17,27), PANEL=Color.rgb(24,31,46),
      FG=Color.rgb(246,247,254), MUTED=Color.rgb(173,182,204), ACCENT=Color.rgb(129,116,255);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private WebView web; private FrameLayout content; private TextView status;
    private Button sync; private SharedPreferences prefs; private String account="";
    private boolean syncing=false; private int generation=0; private boolean dashboard=false;
    private final String USER="[a-z0-9._]{1,30}";

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("snapshots",MODE_PRIVATE);
        account=prefs.getString("lastAccount","");
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        root.setPadding(0,dp(24),0,dp(18));
        TextView title=text("InstaTrack",23,FG);title.setPadding(dp(16),dp(10),dp(16),dp(6));root.addView(title);
        status=text("Sign in on Instagram, then open your own profile.",12,MUTED);status.setPadding(dp(16),0,dp(16),dp(10));root.addView(status);
        LinearLayout top=row();top.setPadding(dp(10),0,dp(10),dp(8));
        Button browser=button("Instagram",false);browser.setOnClickListener(v->{showBrowser();if(web.getUrl()==null&&!syncing&&!account.isEmpty())web.loadUrl("https://www.instagram.com/"+account+"/");});top.addView(browser,new LinearLayout.LayoutParams(0,dp(46),1));
        sync=button("Sync now",true);sync.setOnClickListener(v->{if(syncing)cancelSync();else startSync();});top.addView(sync,new LinearLayout.LayoutParams(0,dp(46),1));
        Button results=button("Results",false);results.setOnClickListener(v->showDashboard());top.addView(results,new LinearLayout.LayoutParams(0,dp(46),1));root.addView(top);
        content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        web=new WebView(this);web.setBackgroundColor(BG);
        WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);settings.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
                if(!request.isForMainFrame())return false;
                if(!allowed(request.getUrl())){status.setText("This app opens Instagram HTTPS pages only.");return true;}return false;
            }
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap favicon){
                if(!allowed(Uri.parse(url))){view.stopLoading();cancelSync();}
                else if(syncing && !opening){endSync("Page reloaded during sync. Retry on your profile.");}
            }
            @Override public void onPageFinished(WebView view,String url){if(!syncing&&!dashboard)status.setText("Open your own profile, then tap Sync now.");}
        });
        showDashboard();
    }
    private boolean allowed(Uri u){String h=u.getHost();return "https".equalsIgnoreCase(u.getScheme())&&("instagram.com".equalsIgnoreCase(h)||"www.instagram.com".equalsIgnoreCase(h));}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String str,int size,int color){TextView t=new TextView(this);t.setText(str);t.setTextSize(size);t.setTextColor(color);return t;}
    private GradientDrawable rounded(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));return d;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private Button button(String str,boolean accent){Button b=new Button(this);b.setText(str);b.setTextColor(FG);b.setAllCaps(false);b.setTextSize(13);b.setBackground(rounded(accent?ACCENT:PANEL));return b;}
    private void showBrowser(){
        dashboard=false;content.removeAllViews();
        if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);
        content.addView(web,new FrameLayout.LayoutParams(-1,-1));
        if(web.getUrl()==null&&!syncing&&account.isEmpty())web.loadUrl("https://www.instagram.com/");
    }
    private String asset(String name)throws IOException{try(InputStream in=getAssets().open(name)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);}}
    private String profile(){
        if(web.getUrl()==null)return "";
        Uri u=Uri.parse(web.getUrl());if(!allowed(u)||u.getPathSegments().size()!=1)return "";
        String p=u.getPathSegments().get(0).toLowerCase(Locale.ROOT);
        if(!p.matches(USER)||Arrays.asList("accounts","explore","direct","reels","stories","p","reel","challenge").contains(p))return "";
        return p;
    }
    private boolean opening=false;
    private void syncSaved(){
        if(syncing||!account.matches(USER))return;
        syncing=true;opening=true;int job=++generation;
        sync.setText("Stop");status.setText("Opening @"+account+"…");
        showBrowser();
        web.loadUrl("https://www.instagram.com/"+account+"/");
        awaitProfile(job,0);
    }
    private void awaitProfile(int job,int attempt){
        handler.postDelayed(()->{
            if(job!=generation||!opening)return;
            if(attempt>=40){endSync("Sign in and open your profile, then tap Sync now.");return;}
            if(!account.equals(profile())||web.getProgress()<100){awaitProfile(job,attempt+1);return;}
            web.evaluateJavascript("!!document.body && /followers/i.test(document.body.innerText) && /following/i.test(document.body.innerText)",ready->{
                if(job!=generation||!opening)return;
                if(!"true".equals(ready)){awaitProfile(job,attempt+1);return;}
                opening=false;endSync("Profile loaded");runSync(account);
            });
        },600);
    }
    private void startSync(){
        if(dashboard&&!account.isEmpty()){syncSaved();return;}
        showBrowser();String user=profile();
        if(user.isEmpty()){status.setText("Sign in and visit your own Instagram profile first.");return;}
        new AlertDialog.Builder(this).setTitle("Sync @"+user+"?")
            .setMessage("Confirm this is your own account. Keep Instagram open while both lists are scanned.")
            .setNegativeButton("Cancel",null).setPositiveButton("Sync",(d,w)->runSync(user)).show();
    }
    private void runSync(String user){
        if(!profile().equals(user)){status.setText("Open the correct profile.");return;}
        try{
            String js=asset("core.js")+"\n"+asset("sync.js")+"\n;globalThis.__instaTrackResult=null;globalThis.instaTrackSync("+JSONObject.quote(user)+");";
            syncing=true;int job=++generation;sync.setText("Stop");status.setText("Sync running. Keep Instagram open.");
            web.evaluateJavascript(js,value->{
                if(job!=generation)return;
                try{
                    JSONObject r=new JSONObject(value);
                    if(!r.optBoolean("ok")){endSync(r.optString("error","Could not start sync."));return;}
                    poll(job,user,System.currentTimeMillis());
                }catch(Exception e){endSync("Could not initialize Instagram sync.");}
            });
        }catch(IOException e){endSync("Sync script unavailable.");}
    }
    private void poll(int job,String user,long start){
        if(!syncing||job!=generation)return;
        if(!allowed(Uri.parse(web.getUrl()==null?"":web.getUrl()))){endSync("Instagram page changed.");return;}
        if(System.currentTimeMillis()-start>32*60*1000L){cancelSync();return;}
        web.evaluateJavascript("JSON.stringify(globalThis.__instaTrackResult||null)",value->{
            if(!syncing||job!=generation)return;
            try{
                Object raw=new JSONTokener(value).nextValue();
                if(raw instanceof String){
                    Object decoded=new JSONTokener((String)raw).nextValue();
                    if(decoded instanceof JSONObject){
                        JSONObject r=(JSONObject)decoded;
                        if(!r.optBoolean("ok")){endSync(r.optString("error","Sync failed."));return;}
                        if(!user.equals(r.optString("account")))throw new JSONException("Account mismatch");
                        JSONObject s=r.getJSONObject("snapshot");s.put("at",System.currentTimeMillis());
                        s.put("followers",validate(s.getJSONArray("followers")));
                        s.put("following",validate(s.getJSONArray("following")));
                        JSONArray old=history(user), all=new JSONArray().put(s);
                        for(int i=0;i<Math.min(old.length(),19);i++)all.put(old.get(i));
                        prefs.edit().putString("history:"+user,all.toString()).putString("lastAccount",user).apply();
                        account=user;endSync("Sync completed.");showDashboard();return;
                    }
                }
                handler.postDelayed(()->poll(job,user,start),1000);
            }catch(Exception e){endSync("Unverified result; nothing saved.");}
        });
    }
    private JSONArray validate(JSONArray values)throws JSONException{
        if(values.length()>100000)throw new JSONException("List too large");
        TreeSet<String> unique=new TreeSet<>();
        for(int i=0;i<values.length();i++){String s=values.getString(i).toLowerCase(Locale.ROOT);if(!s.matches(USER)||!unique.add(s))throw new JSONException("Invalid capture");}
        return new JSONArray(unique);
    }
    private void cancelSync(){if(syncing&&web!=null)web.evaluateJavascript("globalThis.instaTrackCancel&&globalThis.instaTrackCancel()",null);endSync("Sync stopped. No unfinished comparison saved.");}
    private void endSync(String msg){opening=false;syncing=false;generation++;sync.setText("Sync now");status.setText(msg);}
    private JSONArray history(String user){try{return new JSONArray(prefs.getString("history:"+user,"[]"));}catch(Exception e){return new JSONArray();}}
    private Set<String> set(JSONObject s,String key){Set<String> result=new TreeSet<>();if(s!=null){JSONArray a=s.optJSONArray(key);if(a!=null)for(int i=0;i<a.length();i++)result.add(a.optString(i));}return result;}
    private Set<String> subtract(Set<String> a,Set<String> b){Set<String> r=new TreeSet<>(a);r.removeAll(b);return r;}
    private Set<String> intersect(Set<String> a,Set<String> b){Set<String> r=new TreeSet<>(a);r.retainAll(b);return r;}
    private void showDashboard(){
        if(syncing){status.setText("Wait until sync finishes or tap Stop.");return;}
        dashboard=true;status.setText(account.isEmpty()?"Private follower tracker":"Saved on this device");content.removeAllViews();ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(16),dp(16),dp(16));scroll.addView(box);content.addView(scroll);
        TextView h=text(account.isEmpty()?"Follower overview":"@"+account,25,FG);box.addView(h);
        JSONArray history=history(account);
        if(history.length()==0){box.addView(text("See who doesn’t follow you back and track changes over time.",16,MUTED));
            Button connect=button("Open Instagram",true);connect.setOnClickListener(v->showBrowser());
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(56));cp.setMargins(0,dp(24),0,dp(16));box.addView(connect,cp);
            box.addView(text("Sign in, open your own profile and tap Sync now. Your first successful sync starts your history.",14,MUTED));return;}
        renderSnapshot(box,history,0);
    }
    private void renderSnapshot(LinearLayout box,JSONArray h,int index){
        JSONObject current=h.optJSONObject(index),previous=h.optJSONObject(index+1);
        Set<String> f=set(current,"followers"),g=set(current,"following"),old=set(previous,"followers");
        java.text.DateFormat date=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT);
        box.addView(text((index==0?"Last synced  ":"Viewing  ")+date.format(new Date(current.optLong("at"))),13,MUTED));
        LinearLayout stats=row();
        for(String label:new String[]{f.size()+" Followers",g.size()+" Following"}){
            TextView t=text(label,16,FG);t.setGravity(android.view.Gravity.CENTER);t.setBackground(rounded(Color.rgb(32,44,64)));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(60),1);lp.setMargins(dp(2),dp(16),dp(2),dp(8));stats.addView(t,lp);
        }
        box.addView(stats);
        metric(box,"Not following back",subtract(g,f));
        if(previous!=null){
            metric(box,"Possible unfollowers",subtract(old,f));
            metric(box,"New followers",subtract(f,old));
            box.addView(text("Changes since "+date.format(new Date(previous.optLong("at")))+". Renames and disabled accounts can appear as losses.",13,MUTED));
        }else{
            TextView note=text("Recent unfollowers and new followers need two completed syncs. This is your first saved list.",14,MUTED);
            note.setPadding(0,dp(14),0,dp(12));box.addView(note);
        }
        metric(box,"Mutual followers",intersect(f,g));
        metric(box,"You don’t follow back",subtract(f,g));
        metric(box,"All followers",f);metric(box,"All following",g);
        TextView heading=text("Sync history  ·  "+h.length(),18,FG);
        heading.setPadding(0,dp(24),0,dp(10));box.addView(heading);
        for(int i=0;i<h.length();i++){final int which=i;Button b=button(new Date(h.optJSONObject(i).optLong("at")).toString(),false);b.setOnClickListener(v->{while(box.getChildCount()>1)box.removeViewAt(1);renderSnapshot(box,h,which);});box.addView(b);}
        Button clear=button("Clear saved account history",false);clear.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Delete local snapshots for @"+account+"?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{prefs.edit().remove("history:"+account).remove("lastAccount").apply();account="";showDashboard();}).show());box.addView(clear);
        box.addView(text("Missing usernames can reflect renames, deleted accounts, or incomplete capture. Results are not API verified.",12,MUTED));
    }
    private void metric(LinearLayout box,String title,Set<String> users){
        Button b=button(title+"     "+users.size()+"   ›",false);
        b.setTextSize(15);
        if(title.equals("Not following back"))b.setBackground(rounded(Color.rgb(79,57,165)));
        if(title.equals("Possible unfollowers"))b.setBackground(rounded(Color.rgb(119,46,73)));
        if(title.equals("New followers"))b.setBackground(rounded(Color.rgb(15,92,82)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(56));p.topMargin=dp(8);box.addView(b,p);b.setOnClickListener(v->showUsers(title,users));
    }
    private void showUsers(String title,Set<String> users){
        String[] full=users.toArray(new String[0]);EditText search=new EditText(this);search.setHint("Search username");
        ListView list=new ListView(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>(Arrays.asList(full)));list.setAdapter(adapter);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.addView(search);layout.addView(list,new LinearLayout.LayoutParams(-1,dp(320)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(layout).setNegativeButton("Close",null).create();
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){adapter.getFilter().filter(s);}public void afterTextChanged(android.text.Editable e){}});
        list.setOnItemClickListener((a,v,i,id)->{String username=adapter.getItem(i);if(username!=null&&username.matches(USER)){dialog.dismiss();showBrowser();web.loadUrl("https://www.instagram.com/"+username+"/");}});
        dialog.show();
    }
    @Override public void onBackPressed(){if(syncing){cancelSync();return;}if(dashboard){finish();return;}showDashboard();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(web!=null)web.destroy();super.onDestroy();}
}
