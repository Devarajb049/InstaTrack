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
    private final int BG=0xff091518, PANEL=0xff14272b,
      FG=Color.rgb(246,247,254), MUTED=Color.rgb(173,182,204), ACCENT=0xff73e5c2;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private WebView web; private FrameLayout content; private TextView status;
    private Button sync; private SharedPreferences prefs; private String account="";
    private boolean syncing=false; private int generation=0; private boolean dashboard=false;
    private final String USER="[a-z0-9._]{1,30}";

    private final int MINT=0xff73e5c2, CORAL=0xffff9b86;
    private LinearLayout loader;
    private ProgressBar progress;
    private TextView phase, count;
    private boolean service=false;
    private android.graphics.drawable.Drawable glyph(int id,int color){
        android.graphics.drawable.Drawable d=getDrawable(id).mutate();
        d.setTint(color);d.setBounds(0,0,dp(19),dp(19));return d;
    }
    private void icon(TextView t,int id,int color){
        t.setCompoundDrawables(glyph(id,color),null,null,null);
        t.setCompoundDrawablePadding(dp(8));
    }
    private LinearLayout stack(int color){
        LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16),dp(15),dp(16),dp(15));v.setBackground(rounded(color));return v;
    }
    private void space(LinearLayout l,int n){l.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(n)));}
    private void setupLoader(LinearLayout root){
        loader=stack(0xff132f32);
        LinearLayout line=row();line.setGravity(16);
        ProgressBar spin=new ProgressBar(this);
        spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(MINT));
        line.addView(spin,dp(22),dp(22));
        phase=text("Preparing…",15,FG);phase.setPadding(dp(10),0,0,0);
        line.addView(phase,new LinearLayout.LayoutParams(0,-2,1));
        count=text("",14,MINT);line.addView(count);
        loader.addView(line);space(loader,8);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(MINT));
        loader.addView(progress,-1,dp(9));loader.setVisibility(View.GONE);root.addView(loader);
    }
    private final Runnable deadline=()->{if(syncing)cancelSync();};
    private void begin(){
        handler.removeCallbacks(deadline);handler.postDelayed(deadline,32*60*1000L);
        loader.setVisibility(View.VISIBLE);phase.setText("Connecting to Instagram…");count.setText("");
        progress.setIndeterminate(true);icon(sync,R.drawable.stopicon,BG);
        if(!service){
            try{startForegroundService(new android.content.Intent(this,SyncService.class));service=true;}
            catch(RuntimeException ex){status.setText("Keep InstaTrack open for this sync.");}
        }
    }
    private void showProgress(JSONObject data){
        boolean first="followers".equals(data.optString("kind"));
        String what=first?"Followers":"Following";
        String stage=data.optString("stage");
        int n=data.optInt("count"),total=data.optInt("expected");
        boolean openingList="opening".equals(stage);
        phase.setText((first?"1/2  ":"2/2  ")+what);
        count.setText(n+" / "+total);
        int percent=total>0?(int)(100.0*n/total):0;
        progress.setIndeterminate(openingList);
        if(!openingList)progress.setProgress(percent,true);
        status.setText(openingList?"If the list stays closed, tap "+what+" within 45 seconds.":"return".equals(stage)?"Returning to profile. Close the list if it stays open.":"Checking usernames. Scroll the list if the count stalls.");
        SyncService.update(what+"  "+n+" / "+total,openingList?-1:percent);
    }
    private void reminder(LinearLayout box){
        android.app.job.JobScheduler jobs=getSystemService(android.app.job.JobScheduler.class);
        Switch toggle=new Switch(this);toggle.setText("Daily sync reminder");toggle.setTextColor(FG);
        icon(toggle,R.drawable.bell,MINT);toggle.setPadding(0,dp(18),0,dp(12));
        toggle.setChecked(jobs.getPendingJob(72)!=null);
        toggle.setOnCheckedChangeListener((b,on)->{
            if(on&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0){
                b.setChecked(false);requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},72);return;
            }
            Reminder.set(this,on);
        });
        box.addView(toggle);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==72&&grants.length>0&&grants[0]==0){Reminder.set(this,true);if(dashboard)showDashboard();}
    }
    @Override public void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        prefs=getSharedPreferences("snapshots",MODE_PRIVATE);
        account=prefs.getString("lastAccount","");
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;});
        TextView title=text("InstaTrack",23,FG);title.setPadding(dp(16),dp(10),dp(16),dp(6));icon(title,R.drawable.brand,MINT);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);root.addView(title);
        status=text("Sign in on Instagram, then open your own profile.",12,MUTED);status.setPadding(dp(16),0,dp(16),dp(10));root.addView(status);
        LinearLayout top=row();top.setPadding(dp(10),0,dp(10),dp(8));
        Button browser=button("Instagram",false);browser.setOnClickListener(v->{showBrowser();if(web.getUrl()==null&&!syncing&&!account.isEmpty())web.loadUrl("https://www.instagram.com/"+account+"/");});top.addView(browser,new LinearLayout.LayoutParams(0,dp(46),1));
        sync=button("Sync now",true);sync.setOnClickListener(v->{if(syncing)cancelSync();else startSync();});top.addView(sync,new LinearLayout.LayoutParams(0,dp(46),1));
        Button results=button("Results",false);results.setOnClickListener(v->showDashboard());top.addView(results,new LinearLayout.LayoutParams(0,dp(46),1));icon(browser,R.drawable.globe,MINT);icon(sync,R.drawable.refresh,BG);icon(results,R.drawable.homeicon,MINT);
        for(int i=0;i<3;i++){Button b=(Button)top.getChildAt(i);b.setPadding(dp(6),0,dp(6),0);b.setTextSize(12);b.setCompoundDrawablePadding(dp(3));((LinearLayout.LayoutParams)b.getLayoutParams()).setMargins(dp(2),0,dp(2),0);}
        root.addView(top);setupLoader(root);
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
    private Button button(String str,boolean accent){Button b=new Button(this);b.setText(str);b.setTextColor(accent?BG:FG);b.setAllCaps(false);b.setTextSize(13);b.setBackground(rounded(accent?ACCENT:PANEL));return b;}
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
        syncing=true;opening=true;begin();int job=++generation;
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
                opening=false;runSync(account);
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
        if(!profile().equals(user)){endSync("Open the correct profile.");return;}
        try{
            String js=asset("core.js")+"\n"+asset("sync.js")+"\n;globalThis.__instaTrackResult=null;globalThis.instaTrackSync("+JSONObject.quote(user)+");";
            syncing=true;begin();int job=++generation;sync.setText("Stop");status.setText("Sync running. Keep Instagram open.");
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
        web.evaluateJavascript("JSON.stringify(globalThis.__instaTrackResult||{loading:true,progress:globalThis.__itProgress})",value->{
            if(!syncing||job!=generation)return;
            try{
                Object raw=new JSONTokener(value).nextValue();
                if(raw instanceof String){
                    Object decoded=new JSONTokener((String)raw).nextValue();
                    if(decoded instanceof JSONObject){
                        JSONObject r=(JSONObject)decoded;
                        if(r.optBoolean("loading")){
                            JSONObject info=r.optJSONObject("progress");if(info!=null)showProgress(info);
                            handler.postDelayed(()->poll(job,user,start),650);return;
                        }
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
    private void endSync(String msg){
        handler.removeCallbacks(deadline);loader.setVisibility(View.GONE);icon(sync,R.drawable.refresh,BG);
        if(service){stopService(new android.content.Intent(this,SyncService.class));service=false;}
        opening=false;syncing=false;generation++;sync.setText("Sync now");status.setText(msg);}
    private JSONArray history(String user){try{return new JSONArray(prefs.getString("history:"+user,"[]"));}catch(Exception e){return new JSONArray();}}
    private Set<String> set(JSONObject s,String key){Set<String> result=new TreeSet<>();if(s!=null){JSONArray a=s.optJSONArray(key);if(a!=null)for(int i=0;i<a.length();i++)result.add(a.optString(i));}return result;}
    private Set<String> subtract(Set<String> a,Set<String> b){Set<String> r=new TreeSet<>(a);r.removeAll(b);return r;}
    private Set<String> intersect(Set<String> a,Set<String> b){Set<String> r=new TreeSet<>(a);r.retainAll(b);return r;}
    private void showDashboard(){
        if(syncing){status.setText("Wait until sync finishes or tap Stop.");return;}
        dashboard=true;status.setText(account.isEmpty()?"Private follower tracker":"Saved on this device");content.removeAllViews();ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(16),dp(16),dp(16));scroll.addView(box);content.addView(scroll);
        TextView h=text(account.isEmpty()?"Your follower overview":"@"+account,24,FG);h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);box.addView(h);
        JSONArray history=history(account);
        if(history.length()==0){space(box,10);box.addView(text("See who doesn’t follow you back and track changes over time.",16,MUTED));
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
        LinearLayout stats=row();stats.setPadding(0,dp(16),0,dp(4));
        for(int j=0;j<2;j++){
            String label=j==0?"Followers":"Following";Set<String> group=j==0?f:g;
            LinearLayout card=stack(j==0?0xff16483e:0xff233838);
            TextView caption=text(label,13,FG);icon(caption,j==0?R.drawable.people:R.drawable.mutual,MINT);card.addView(caption);
            space(card,8);TextView big=text(String.format(Locale.getDefault(),"%,d",group.size()),29,FG);big.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);card.addView(big);
            card.setOnClickListener(v->showUsers(label,group));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(0,0,j==0?dp(8):0,0);stats.addView(card,lp);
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
        reminder(box);
        TextView heading=text("Sync history  ·  "+h.length(),18,FG);
        icon(heading,R.drawable.clock,MINT);heading.setPadding(0,dp(24),0,dp(10));box.addView(heading);
        for(int i=0;i<h.length();i++){final int which=i;Button b=button(date.format(new Date(h.optJSONObject(i).optLong("at"))),false);b.setOnClickListener(v->{while(box.getChildCount()>1)box.removeViewAt(1);renderSnapshot(box,h,which);});box.addView(b);}
        Button clear=button("Clear saved account history",false);clear.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Delete local snapshots for @"+account+"?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{prefs.edit().remove("history:"+account).remove("lastAccount").apply();account="";Reminder.set(this,false);showDashboard();}).show());box.addView(clear);
        box.addView(text("Missing usernames can reflect renames, deleted accounts, or incomplete capture. Results are not API verified.",12,MUTED));
    }
    private void metric(LinearLayout box,String title,Set<String> users){
        LinearLayout line=row();line.setBackground(rounded(PANEL));line.setGravity(16);line.setPadding(dp(12),dp(17),dp(12),dp(17));
        int symbol=title.startsWith("Not")?R.drawable.minus:title.startsWith("Possible")?R.drawable.loss:title.startsWith("New")?R.drawable.plus:title.startsWith("Mutual")?R.drawable.mutual:R.drawable.people;
        int tint=(symbol==R.drawable.minus||symbol==R.drawable.loss)?CORAL:MINT;
        TextView label=text(title,15,FG);icon(label,symbol,tint);line.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        TextView value=text(String.valueOf(users.size()),17,tint);value.setCompoundDrawables(null,null,glyph(R.drawable.next,MUTED),null);
        line.addView(value);space(box,8);box.addView(line);line.setOnClickListener(v->showUsers(title,users));
    }
    private void showUsers(String title,Set<String> users){
        if(users.isEmpty()){Toast.makeText(this,"No accounts in this list",Toast.LENGTH_SHORT).show();return;}String[] full=users.toArray(new String[0]);EditText search=new EditText(this);search.setHint("Search username");
        ListView list=new ListView(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>(Arrays.asList(full)));list.setAdapter(adapter);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.addView(search);layout.addView(list,new LinearLayout.LayoutParams(-1,dp(320)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(layout).setNegativeButton("Close",null).create();
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){adapter.getFilter().filter(s);}public void afterTextChanged(android.text.Editable e){}});
        list.setOnItemClickListener((a,v,i,id)->{String username=adapter.getItem(i);if(username!=null&&username.matches(USER)){dialog.dismiss();showBrowser();web.loadUrl("https://www.instagram.com/"+username+"/");}});
        dialog.show();
    }
    @Override public void onBackPressed(){if(syncing){cancelSync();return;}if(dashboard){finish();return;}showDashboard();}
    @Override protected void onDestroy(){generation++;syncing=false;if(service)stopService(new android.content.Intent(this,SyncService.class));handler.removeCallbacksAndMessages(null);if(web!=null)web.destroy();super.onDestroy();}
}
