package com.novahome.launcher;

import android.app.*;
import android.app.DownloadManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

public class LauncherActivity extends Activity {
    private static final String SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String SUPABASE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final String RELEASES_API = "https://api.github.com/repos/sarahbanaah-jpg/NOVA-HOME/releases/latest";
    private static final String PREF = "nova_private";
    private static final int BG=0xFF090B12, PANEL=0xFF191D2A, ACCENT=0xFFFF7298, MUTED=0xFF9DA4B5;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private LinearLayout root, appGrid;
    private EditText search;
    private ArrayList<ResolveInfo> apps=new ArrayList<>();
    private TextView statusText;
    private long downloadId=-1;
    private BroadcastReceiver downloadReceiver;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildHome(); loadApps();
        registerDownloadReceiver();
        String route = getIntent().getStringExtra("nova_route");
        if ("account".equals(route)) showAccount();
        else if ("updates".equals(route)) checkUpdates(true);
        else if ("settings".equals(route)) showSettings();
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    private TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView action(String s){TextView t=label(s,14,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(14),dp(13),dp(14),dp(13));t.setBackground(shape(PANEL,18));return t;}
    private void buildHome(){
        root=column();
        root.setPadding(dp(18),dp(18),dp(18),dp(12));
        GradientDrawable wallpaper=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF17243B,0xFF101827,0xFF242039,0xFF111722});
        root.setBackground(wallpaper);
        setContentView(root);

        LinearLayout top=new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand=label("nova",23,Color.WHITE,true);
        brand.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        top.addView(brand,new LinearLayout.LayoutParams(0,dp(44),1));
        TextView menu=label("•••",21,Color.WHITE,true);
        menu.setGravity(Gravity.CENTER);
        menu.setBackground(glassShape(0x33FFFFFF,0x44FFFFFF,30));
        menu.setOnClickListener(v->showMenu());
        top.addView(menu,new LinearLayout.LayoutParams(dp(46),dp(42)));
        root.addView(top);

        TextView greeting=label(greetingText(),13,0xFFCBD3E1,true);
        greeting.setPadding(dp(2),dp(23),0,0);
        root.addView(greeting);

        TextClock clock=new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(58);
        clock.setTextColor(Color.WHITE);
        clock.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        clock.setPadding(0,dp(1),0,0);
        root.addView(clock);

        TextClock date=new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        date.setTextSize(14);
        date.setTextColor(0xFFD0D7E4);
        date.setPadding(dp(2),dp(2),0,dp(19));
        root.addView(date);

        LinearLayout info=new LinearLayout(this);
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(dp(15),dp(13),dp(15),dp(13));
        info.setBackground(glassShape(0x332B3549,0x44FFFFFF,22));
        LinearLayout infoText=column();
        TextView infoTitle=label("A little space for everything",14,Color.WHITE,true);
        TextView infoSub=label("Your apps, right where you need them",11,0xFFBBC5D5,false);
        infoText.addView(infoTitle);infoText.addView(infoSub);
        info.addView(infoText,new LinearLayout.LayoutParams(0,-2,1));
        TextView sparkle=label("✦",24,0xFFBBD7FF,true);
        sparkle.setGravity(Gravity.CENTER);
        info.addView(sparkle,new LinearLayout.LayoutParams(dp(34),dp(34)));
        root.addView(info);

        search=new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFFD0D7E4);
        search.setHint("Search apps");
        search.setTextSize(14);
        search.setCompoundDrawablePadding(dp(10));
        search.setPadding(dp(16),0,dp(16),0);
        search.setBackground(glassShape(0x44FFFFFF,0x55FFFFFF,26));
        LinearLayout.LayoutParams searchParams=new LinearLayout.LayoutParams(-1,dp(50));
        searchParams.topMargin=dp(13);
        root.addView(search,searchParams);

        LinearLayout section=new LinearLayout(this);
        section.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading=label("All apps",16,Color.WHITE,true);
        section.addView(heading,new LinearLayout.LayoutParams(0,dp(42),1));
        TextView hint=label("A–Z  ›",11,0xFFBBC5D5,true);
        section.addView(hint);
        section.setOnClickListener(v->showAppDrawer());
        applyFlowFeedback(section);
        hint.setOnClickListener(v->showAppDrawer());
        LinearLayout.LayoutParams sectionParams=new LinearLayout.LayoutParams(-1,-2);
        sectionParams.topMargin=dp(9);
        root.addView(section,sectionParams);

        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        appGrid=new LinearLayout(this);
        appGrid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(appGrid);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout dock=new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(dp(7),dp(7),dp(7),dp(7));
        dock.setBackground(glassShape(0x552C3548,0x66FFFFFF,30));
        addDockItem(dock,"⚙","Settings",()->showSettings());
        addDockItem(dock,"◎","Account",()->showAccount());
        addDockItem(dock,"↻","Updates",()->checkUpdates(true));
        root.addView(dock,new LinearLayout.LayoutParams(-1,dp(62)));

        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){renderApps(s.toString());}
            public void afterTextChanged(Editable e){}
        });
    }
    private GradientDrawable glassShape(int fill,int stroke,int radius){
        GradientDrawable d=shape(fill,radius);
        d.setStroke(dp(1),stroke);
        return d;
    }
    private String greetingText(){
        int hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if(hour<12)return "Good morning";
        if(hour<18)return "Good afternoon";
        return "Good evening";
    }
    private void addDockItem(LinearLayout dock,String symbol,String title,Runnable action){
        LinearLayout item=column();
        item.setGravity(Gravity.CENTER);
        TextView icon=label(symbol,20,Color.WHITE,true);
        icon.setGravity(Gravity.CENTER);
        item.addView(icon,new LinearLayout.LayoutParams(-1,dp(27)));
        TextView caption=label(title,10,0xFFE1E6EF,true);
        caption.setGravity(Gravity.CENTER);
        item.addView(caption,new LinearLayout.LayoutParams(-1,dp(17)));
        item.setOnClickListener(v->action.run());
        dock.addView(item,new LinearLayout.LayoutParams(0,-1,1));
    }
    // Elastic touch feedback inspired by ColorOS 17 Living Flow.
    private void applyFlowFeedback(View view){
        view.setOnTouchListener((v,event)->{
            if(event.getAction()==MotionEvent.ACTION_DOWN){
                v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(95)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }else if(event.getAction()==MotionEvent.ACTION_UP || event.getAction()==MotionEvent.ACTION_CANCEL){
                v.animate().scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.25f)).start();
            }
            return false;
        });
    }
    // Dedicated full-screen A–Z drawer with its own live search.
    private void showAppDrawer(){
        Dialog dialog=new Dialog(this);
        LinearLayout page=column();
        page.setPadding(dp(20),dp(22),dp(20),dp(16));
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF18263A,0xFF0B111D,0xFF201D35}));
        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=label("Your apps",25,Color.WHITE,true);
        header.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView close=label("×",30,Color.WHITE,false);
        close.setGravity(Gravity.CENTER);
        header.addView(close,new LinearLayout.LayoutParams(dp(44),dp(44)));
        page.addView(header);
        TextView subtitle=label("Everything in one place",12,0xFFBBC7D8,false);
        subtitle.setPadding(dp(2),0,0,dp(14));
        page.addView(subtitle);
        EditText filter=new EditText(this);
        filter.setSingleLine(true);filter.setTextColor(Color.WHITE);
        filter.setHintTextColor(0xFFD0D7E4);filter.setHint("Search all apps");
        filter.setTextSize(14);filter.setPadding(dp(16),0,dp(16),0);
        filter.setBackground(glassShape(0x33FFFFFF,0x66FFFFFF,25));
        page.addView(filter,new LinearLayout.LayoutParams(-1,dp(50)));
        ScrollView list=new ScrollView(this);
        list.setFillViewport(false);list.setVerticalScrollBarEnabled(false);
        LinearLayout drawerGrid=column();list.addView(drawerGrid);
        LinearLayout.LayoutParams listParams=new LinearLayout.LayoutParams(-1,0,1);
        listParams.topMargin=dp(12);page.addView(list,listParams);
        LinearLayout previousGrid=appGrid;
        appGrid=drawerGrid;
        renderApps("");
        filter.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){renderApps(s.toString());}
            public void afterTextChanged(Editable e){}
        });
        close.setOnClickListener(v->dialog.dismiss());
        applyFlowFeedback(close);
        dialog.setContentView(page);
        dialog.setOnDismissListener(d->appGrid=previousGrid);
        dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(-1,-1);
            dialog.getWindow().setWindowAnimations(android.R.style.Animation_Activity);
        }
    }
    private void loadApps(){
        Intent i=new Intent(Intent.ACTION_MAIN,null);i.addCategory(Intent.CATEGORY_LAUNCHER);
        PackageManager pm=getPackageManager();apps=new ArrayList<>(pm.queryIntentActivities(i,0));
        Collections.sort(apps,(a,b)->a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        renderApps(search==null?"":search.getText().toString());
    }
    private void renderApps(String q){
        if(appGrid==null)return;appGrid.removeAllViews();PackageManager pm=getPackageManager();String needle=q==null?"":q.trim().toLowerCase(Locale.ROOT);
        int col=0;LinearLayout row=null;
        for(ResolveInfo info:apps){
            String name=info.loadLabel(pm).toString();if(!name.toLowerCase(Locale.ROOT).contains(needle))continue;
            if(col%4==0){row=new LinearLayout(this);row.setGravity(Gravity.TOP);appGrid.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            LinearLayout tile=column();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(3),dp(10),dp(3),dp(10));
            ImageView icon=new ImageView(this);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setPadding(dp(7),dp(7),dp(7),dp(7));
            icon.setBackground(glassShape(0x22FFFFFF,0x33FFFFFF,17));
            try{icon.setImageDrawable(info.loadIcon(pm));}catch(Exception ignored){}
            tile.addView(icon,new LinearLayout.LayoutParams(dp(54),dp(54)));
            TextView title=label(name,11,Color.WHITE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,dp(25));tp.topMargin=dp(5);tile.addView(title,tp);
            applyFlowFeedback(tile);
            tile.setAlpha(0f);
            tile.setTranslationY(dp(12));
            tile.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(col*12,180)).setDuration(240).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            tile.setOnClickListener(v->{try{
                Intent launch=new Intent(Intent.ACTION_MAIN);
                launch.addCategory(Intent.CATEGORY_LAUNCHER);
                launch.setComponent(new ComponentName(info.activityInfo.packageName,info.activityInfo.name));
                if(Build.VERSION.SDK_INT>=23 && v.getWidth()>0 && v.getHeight()>0){
                    android.app.ActivityOptions options=android.app.ActivityOptions.makeScaleUpAnimation(v,0,0,v.getWidth(),v.getHeight());
                    startActivity(launch,options.toBundle());
                }else startActivity(launch);
            }catch(Exception e){toast("Unable to open this app.");}});
            tile.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"App info","Uninstall"},(d,w)->{Intent x=w==0?new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+info.activityInfo.packageName)):new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+info.activityInfo.packageName));startActivity(x);}).show();return true;});
            row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));col++;
        }
        if(col==0){TextView empty=label("No apps found",14,MUTED,false);empty.setPadding(0,dp(25),0,0);appGrid.addView(empty);}
    }
    private void showMenu(){String[] a={"Settings","Account / Sign in","Check for updates","Wallpaper","Choose default home app","Refresh apps"};
        new AlertDialog.Builder(this).setTitle("NOVA HOME").setItems(a,(d,w)->{switch(w){case 0:showSettings();break;case 1:showAccount();break;case 2:checkUpdates(true);break;case 3:try{startActivity(new Intent(Intent.ACTION_SET_WALLPAPER));}catch(Exception e){}break;case 4:try{startActivity(new Intent("android.settings.HOME_SETTINGS"));}catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}break;case 5:loadApps();break;}}).show();}
    private void showSettings(){
        LinearLayout box=column();box.setPadding(dp(4),dp(4),dp(4),dp(4));
        String[] opts={"Account and sign-in","Check for app updates","Refresh application list","Wallpaper and home screen","Choose NOVA as default launcher","About NOVA HOME"};
        new AlertDialog.Builder(this).setTitle("Settings").setItems(opts,(d,w)->{switch(w){case 0:showAccount();break;case 1:checkUpdates(true);break;case 2:loadApps();toast("App list refreshed");break;case 3:startActivity(new Intent(Intent.ACTION_SET_WALLPAPER));break;case 4:try{startActivity(new Intent("android.settings.HOME_SETTINGS"));}catch(Exception e){startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}break;case 5:{String version="Unknown";try{PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);if(info.versionName!=null)version=info.versionName;}catch(Exception ignored){}new AlertDialog.Builder(this).setTitle("NOVA HOME").setMessage("Version "+version+"\nA native Android home-screen launcher.\n\nPackage: com.novahome.launcher\nUpdates are delivered through GitHub Releases.").setPositiveButton("OK",null).show();break;}}}).show();
    }
    private void showAccount(){
        String email=getSharedPreferences(PREF,0).getString("email",null);
        String savedToken=decryptValue(getSharedPreferences(PREF,0).getString("access_token_enc",null));
        if(email!=null && savedToken!=null && !savedToken.isEmpty()){new AlertDialog.Builder(this).setTitle("NOVA account").setMessage("Signed in as\n"+email).setPositiveButton("Sign out",(d,w)->{getSharedPreferences(PREF,0).edit().clear().apply();toast("Signed out");}).setNegativeButton("Close",null).show();return;}
        LinearLayout form=column();form.setPadding(dp(8),dp(8),dp(8),0);
        EditText em=new EditText(this);em.setSingleLine(true);em.setHint("Email address");em.setInputType( android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);form.addView(em);
        EditText pw=new EditText(this);pw.setSingleLine(true);pw.setHint("Password");pw.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);form.addView(pw);
        new AlertDialog.Builder(this).setTitle("NOVA account").setMessage("Sign in or create an account using Supabase.").setView(form)
          .setPositiveButton("Sign in",(d,w)->auth(em.getText().toString().trim(),pw.getText().toString(),false))
          .setNeutralButton("Create account",(d,w)->auth(em.getText().toString().trim(),pw.getText().toString(),true))
          .setNegativeButton("Cancel",null).show();
    }
    private String encryptValue(String value){
        if(value==null||value.isEmpty())return "";
        try{
            KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
            SecretKey key=(SecretKey)ks.getKey("nova_auth_key",null);
            if(key==null){
                KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
                kg.init(new KeyGenParameterSpec.Builder("nova_auth_key",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());
                key=kg.generateKey();
            }
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key);
            byte[] encrypted=cipher.doFinal(value.getBytes("UTF-8"));
            return Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(encrypted,Base64.NO_WRAP);
        }catch(Exception e){return "";}
    }
    private String decryptValue(String stored){
        if(stored==null||stored.isEmpty())return null;
        try{
            String[] parts=stored.split(":",2);if(parts.length!=2)return null;
            KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
            SecretKey key=(SecretKey)ks.getKey("nova_auth_key",null);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),"UTF-8");
        }catch(Exception e){return null;}
    }
    private void auth(String email,String password,boolean signup){
        if(email.isEmpty()||password.length()<6){toast("Enter a valid email and a password of at least 6 characters.");return;}
        io.execute(()->{try{
            String endpoint=SUPABASE_URL+"/auth/v1/"+(signup?"signup":"token?grant_type=password");
            JSONObject body=new JSONObject();body.put("email",email);body.put("password",password);
            JSONObject res=postJson(endpoint,body);
            String accessToken=res.optString("access_token","");
            if(!accessToken.isEmpty()){
                String encrypted=encryptValue(accessToken);
                if(encrypted.isEmpty())throw new Exception("Could not securely store the sign-in session on this device.");
                getSharedPreferences(PREF,0).edit()
                    .putString("email",email)
                    .putString("access_token_enc",encrypted)
                    .remove("access_token")
                    .apply();
                runOnUiThread(()->toast(signup?"Account created and signed in.":"Signed in successfully."));
            }else if(signup && (res.has("id") || res.has("identities"))){
                runOnUiThread(()->toast("Account created. Confirm your email if requested, then sign in."));
            }else{
                runOnUiThread(()->toast("Authentication response did not contain a valid session."));
            }
        }catch(Exception e){String msg=e.getMessage()==null?"Network error":e.getMessage();runOnUiThread(()->new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK",null).show());}});
    }
    private JSONObject postJson(String url,JSONObject data)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setRequestMethod("POST");c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setDoOutput(true);
        c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("apikey",SUPABASE_KEY);
        c.getOutputStream().write(data.toString().getBytes("UTF-8"));int code=c.getResponseCode();InputStream in=code<400?c.getInputStream():c.getErrorStream();
        String result=read(in);c.disconnect();JSONObject json=new JSONObject(result);if(code>=400)throw new Exception(json.optString("msg",json.optString("message",json.optString("error_description","Sign-in failed ("+code+")"))));return json;
    }
    private String read(InputStream in)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)b.write(buf,0,n);return b.toString("UTF-8");}
    private void checkUpdates(boolean showNoUpdate){
        toast("Checking for updates…");
        io.execute(()->{try{
            HttpURLConnection c=(HttpURLConnection)new URL(RELEASES_API).openConnection();
            c.setConnectTimeout(12000);c.setReadTimeout(12000);
            c.setRequestProperty("Accept","application/vnd.github+json");
            JSONObject release=new JSONObject(read(c.getInputStream()));c.disconnect();
            String tag=release.optString("tag_name","");
            JSONArray assets=release.optJSONArray("assets");String apk=null;
            if(assets!=null)for(int i=0;i<assets.length();i++){
                JSONObject a=assets.getJSONObject(i);
                if(a.optString("name").toLowerCase(Locale.ROOT).endsWith(".apk")){
                    apk=a.optString("browser_download_url");break;
                }
            }
            final String url=apk;final String version=tag;
            final String notes=release.optString("body","No release notes provided.");
            runOnUiThread(()->{
                if(url==null){if(showNoUpdate)toast("No APK release is available yet.");return;}
                String latest=version.replaceFirst("^[vV]","");
                String installedVersion="1.0.0";
                try{
                    PackageInfo current=getPackageManager().getPackageInfo(getPackageName(),0);
                    if(current.versionName!=null)installedVersion=current.versionName;
                }catch(Exception ignored){}
                if(compareVersions(latest,installedVersion)<=0){
                    if(showNoUpdate)toast("NOVA HOME is up to date.");return;
                }
                new AlertDialog.Builder(this).setTitle("NOVA HOME update "+version)
                    .setMessage(notes+"\n\nDownload and install this update?")
                    .setPositiveButton("Download",(d,w)->downloadUpdate(url,version))
                    .setNegativeButton("Later",null).show();
            });
        }catch(Exception e){
            runOnUiThread(()->toast("Could not check updates. Check your internet connection."));
        }});
    }
    private int compareVersions(String a,String b){
        try{
            String[] x=a.split("\\."),y=b.split("\\.");
            for(int i=0;i<Math.max(x.length,y.length);i++){
                int p=i<x.length?Integer.parseInt(x[i].replaceAll("[^0-9].*$","")):0;
                int q=i<y.length?Integer.parseInt(y[i].replaceAll("[^0-9].*$","")):0;
                if(p!=q)return Integer.compare(p,q);
            }
            return 0;
        }catch(Exception e){return a.compareToIgnoreCase(b);}
    }
    private void downloadUpdate(String url,String version){
        try{DownloadManager dm=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);DownloadManager.Request req=new DownloadManager.Request(Uri.parse(url));req.setTitle("NOVA HOME "+version);req.setDescription("Downloading update");req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);req.setDestinationInExternalFilesDir(this,Environment.DIRECTORY_DOWNLOADS,"nova-home-update.apk");downloadId=dm.enqueue(req);toast("Update download started.");}
        catch(Exception e){toast("Could not start download.");}
    }
    private void registerDownloadReceiver(){
        downloadReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(i.getAction())&&i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID,-1)==downloadId){
            DownloadManager dm=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);Uri uri=dm.getUriForDownloadedFile(downloadId);if(uri==null){toast("Update download failed.");return;}
            if(Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));toast("Allow installs from NOVA HOME, then open the downloaded APK from Downloads.");return;}
            Intent install=new Intent(Intent.ACTION_VIEW);install.setDataAndType(uri,"application/vnd.android.package-archive");install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);try{startActivity(install);}catch(Exception e){toast("Open the downloaded APK from your Downloads folder.");}
        }}};
        IntentFilter f=new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);if(Build.VERSION.SDK_INT>=33)registerReceiver(downloadReceiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(downloadReceiver,f);
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void maybeCheckUpdates(){
        android.content.SharedPreferences p=getSharedPreferences(PREF,0);
        long last=p.getLong("last_update_check",0L);
        long now=System.currentTimeMillis();
        if(now-last>12L*60L*60L*1000L){
            p.edit().putLong("last_update_check",now).apply();
            checkUpdates(false);
        }
    }
    @Override protected void onResume(){super.onResume();if(appGrid!=null){loadApps();maybeCheckUpdates();}}
    @Override protected void onDestroy(){super.onDestroy();io.shutdown();if(downloadReceiver!=null)try{unregisterReceiver(downloadReceiver);}catch(Exception ignored){}}
}