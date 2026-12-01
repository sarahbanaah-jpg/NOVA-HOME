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
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    private TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private TextView action(String s){TextView t=label(s,14,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(14),dp(13),dp(14),dp(13));t.setBackground(shape(PANEL,18));return t;}
    private void buildHome(){
        root=column();root.setPadding(dp(20),dp(18),dp(20),dp(12));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF171B2C,BG,0xFF211321}));
        setContentView(root);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand=label("NOVA HOME",16,ACCENT,true);bar.addView(brand,new LinearLayout.LayoutParams(0,dp(42),1));
        TextView menu=label("☰",24,Color.WHITE,true);menu.setGravity(Gravity.CENTER);menu.setOnClickListener(v->showMenu());bar.addView(menu,new LinearLayout.LayoutParams(dp(44),dp(44)));root.addView(bar);
        TextView time=label(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()),48,Color.WHITE,false);
        time.setTypeface(Typeface.create("sans-serif-light",0));time.setPadding(0,dp(24),0,0);root.addView(time);
        TextView date=label(DateFormat.getDateInstance(DateFormat.FULL).format(new Date()),13,MUTED,false);date.setPadding(0,0,0,dp(22));root.addView(date);
        LinearLayout quick=new LinearLayout(this);quick.setGravity(Gravity.CENTER_VERTICAL);quick.setPadding(dp(15),dp(5),dp(15),dp(5));quick.setBackground(shape(0xCC252A3B,22));
        TextView hint=label("⌕   Search your apps",14,0xFFD1D4DF,false);quick.addView(hint,new LinearLayout.LayoutParams(0,dp(42),1));
        TextView count=label("APPS",10,ACCENT,true);quick.addView(count);root.addView(quick);
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(MUTED);search.setHint("Search installed apps");search.setTextSize(14);search.setPadding(dp(14),0,dp(14),0);search.setBackground(shape(PANEL,15));
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,dp(46));ep.topMargin=dp(12);root.addView(search,ep);
        TextView heading=label("YOUR APPLICATIONS",11,MUTED,true);heading.setPadding(dp(2),dp(19),0,dp(9));root.addView(heading);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);appGrid=new LinearLayout(this);appGrid.setOrientation(1);scroll.addView(appGrid);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout dock=new LinearLayout(this);dock.setGravity(Gravity.CENTER);dock.setPadding(dp(5),dp(8),dp(5),dp(8));dock.setBackground(shape(0xDD202536,24));
        TextView settings=label("⚙   Settings",13,Color.WHITE,true);settings.setGravity(Gravity.CENTER);settings.setOnClickListener(v->showSettings());
        dock.addView(settings,new LinearLayout.LayoutParams(0,dp(42),1));
        TextView account=label("◎   Account",13,Color.WHITE,true);account.setGravity(Gravity.CENTER);account.setOnClickListener(v->showAccount());
        dock.addView(account,new LinearLayout.LayoutParams(0,dp(42),1));
        TextView updates=label("↻   Updates",13,Color.WHITE,true);updates.setGravity(Gravity.CENTER);updates.setOnClickListener(v->checkUpdates(true));
        dock.addView(updates,new LinearLayout.LayoutParams(0,dp(42),1));root.addView(dock);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){renderApps(s.toString());}public void afterTextChanged(Editable e){}});
        quick.setOnClickListener(v->{search.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search,InputMethodManager.SHOW_IMPLICIT);});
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
            ImageView icon=new ImageView(this);try{icon.setImageDrawable(info.loadIcon(pm));}catch(Exception ignored){}
            tile.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
            TextView title=label(name,11,Color.WHITE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,dp(25));tp.topMargin=dp(5);tile.addView(title,tp);
            tile.setOnClickListener(v->{try{Intent launch=new Intent(Intent.ACTION_MAIN);launch.addCategory(Intent.CATEGORY_LAUNCHER);launch.setComponent(new ComponentName(info.activityInfo.packageName,info.activityInfo.name));startActivity(launch);}catch(Exception e){toast("Unable to open this app.");}});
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
        new AlertDialog.Builder(this).setTitle("Settings").setItems(opts,(d,w)->{switch(w){case 0:showAccount();break;case 1:checkUpdates(true);break;case 2:loadApps();toast("App list refreshed");break;case 3:startActivity(new Intent(Intent.ACTION_SET_WALLPAPER));break;case 4:try{startActivity(new Intent("android.settings.HOME_SETTINGS"));}catch(Exception e){startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}break;case 5:new AlertDialog.Builder(this).setTitle("NOVA HOME").setMessage("Version 1.1.0\nA native Android home-screen launcher.\n\nPackage: com.novahome.launcher\nUpdates are delivered through GitHub Releases.").setPositiveButton("OK",null).show();break;}}).show();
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
            if(res.has("access_token")||signup&&res.has("id")){
                getSharedPreferences(PREF,0).edit().putString("email",email).putString("access_token",res.optString("access_token","")).apply();
                runOnUiThread(()->toast(signup?"Account created. Check your email if confirmation is enabled.":"Signed in successfully."));
            }else runOnUiThread(()->toast("Authentication response was incomplete."));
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
                if(compareVersions(latest,"1.1.0")<=0){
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