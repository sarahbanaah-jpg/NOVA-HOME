package com.novahome.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.security.MessageDigest;

public class UpdateManager {
    public interface Listener {
        void onMessage(String message);
        void onUpdateAvailable(String version, String notes, Runnable download);
        void onDownloadProgress(int percent, long downloaded, long total);
        void onDownloadComplete();
    }
    private final Activity activity;
    private final Listener listener;
    private static final String API="https://api.github.com/repos/sarahbanaah-jpg/NOVA-HOME/releases/latest";
    private static final String PREF="nova_update";
    private DownloadManager downloadManager;
    private long downloadId=-1;
    private BroadcastReceiver receiver;
    private String downloadedVersion="";
    private String downloadedName="nova-files-update.apk";
    private String downloadedDigest="";
    private boolean awaitingInstallPermission=false;
    private final Handler progressHandler=new Handler(Looper.getMainLooper());
    private Runnable progressPoll;

    public UpdateManager(Activity a, Listener l){activity=a;listener=l;}
    public void check(boolean manual){
        new Thread(()->{
            HttpURLConnection c=null;
            try{
                c=(HttpURLConnection)new URL(API+"?cache_bust="+System.currentTimeMillis()).openConnection();
                c.setRequestProperty("Accept","application/vnd.github+json");
                c.setRequestProperty("User-Agent","GRIMY-MOVIES-Android");
                c.setRequestProperty("Cache-Control","no-cache, no-store");
                c.setRequestProperty("Pragma","no-cache");
                c.setConnectTimeout(12000);c.setReadTimeout(12000);
                int code=c.getResponseCode();
                if(code!=200)throw new IOException("Release service returned HTTP "+code);
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
                try(InputStream in=c.getInputStream()){while((n=in.read(b))!=-1)out.write(b,0,n);}
                JSONObject release=new JSONObject(out.toString("UTF-8"));
                String tag=release.optString("tag_name","").replaceFirst("^[vV]","");
                if(tag.isEmpty())throw new IOException("GitHub returned an invalid release version.");
                String notes=release.optString("body","No release notes were provided.");
                activity.getSharedPreferences(PREF,0).edit().putString("release_notes",notes).apply();
                JSONArray assets=release.optJSONArray("assets");
                JSONObject apk=null;
                if(assets!=null)for(int i=0;i<assets.length();i++){
                    JSONObject x=assets.getJSONObject(i);
                    if(x.optString("name","").toLowerCase(Locale.ROOT).endsWith(".apk")){apk=x;break;}
                }
                if(apk==null)throw new IOException("The latest release does not contain an APK asset.");
                String url=apk.optString("browser_download_url","");
                String name=apk.optString("name","nova-files-update.apk");
                String digest=apk.optString("digest","");
                if(!url.startsWith("https://github.com/"))throw new IOException("The release APK URL is not a trusted HTTPS GitHub download.");
                if(!digest.matches("(?i)^sha256:[0-9a-f]{64}$"))throw new IOException("The release APK has no valid SHA-256 digest. Refusing an unverified update.");
                if(!isNewerVersion(tag,localVersionName())){
                    if(manual)post(()->listener.onMessage("GRIMY MOVIES is up to date (version "+localVersionName()+")."));
                    return;
                }
                final String v=tag,body=notes,apkUrl=url,apkName=name,apkDigest=digest;
                post(()->{showUpdateNotification(v);listener.onUpdateAvailable(v,body,()->startDownload(v,apkUrl,apkName,apkDigest));});
            }catch(Exception e){
                if(manual)post(()->listener.onMessage("Could not check for updates: "+e.getMessage()));
            }finally{if(c!=null)c.disconnect();}
        }).start();
    }
    private int localVersionCode(){
        try{PackageInfo p=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0);return (int)(Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode);}
        catch(Exception e){return 0;}
    }
    private String localVersionName(){
        try{return activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName;}
        catch(Exception e){return "unknown";}
    }
    private boolean isNewerVersion(String remote,String local){
        try{
            String[] a=remote.split("[.+-]"),b=local.split("[.+-]");
            for(int i=0;i<Math.max(a.length,b.length);i++){
                int x=i<a.length?Integer.parseInt(a[i].replaceAll("[^0-9].*$","")):0;
                int y=i<b.length?Integer.parseInt(b[i].replaceAll("[^0-9].*$","")):0;
                if(x!=y)return x>y;
            }
            return false;
        }catch(Exception e){return false;}
    }
    private void showUpdateNotification(String version){
        try{
            NotificationManager nm=(NotificationManager)activity.getSystemService(Context.NOTIFICATION_SERVICE);
            if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("nova_updates","GRIMY MOVIES updates",NotificationManager.IMPORTANCE_DEFAULT));
            Intent open=new Intent(activity,LauncherActivity.class);open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi=PendingIntent.getActivity(activity,77,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
            Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(activity,"nova_updates"):new Notification.Builder(activity);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("GRIMY MOVIES update available").setContentText("Version "+version+" is ready to download").setAutoCancel(true).setContentIntent(pi);
            nm.notify(7702,b.build());
        }catch(Exception ignored){}
    }
    public void resumeInstall(){
        if(!awaitingInstallPermission)return;
        awaitingInstallPermission=false;
        if(Build.VERSION.SDK_INT>=26&&!activity.getPackageManager().canRequestPackageInstalls()){listener.onMessage("Install permission is still disabled. Enable it in Android settings and check for updates again.");return;}
        File file=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");if(file.exists())install();
    }
    private void post(Runnable r){activity.runOnUiThread(()->{if(!activity.isFinishing())r.run();});}
    private void startDownload(String version,String url,String name,String digest){
        try{
            if(!url.startsWith("https://github.com/"))throw new IOException("Unsafe update download URL.");
            downloadedVersion=version;downloadedName=name;downloadedDigest=digest.substring("sha256:".length()).toLowerCase(Locale.ROOT);
            DownloadManager.Request req=new DownloadManager.Request(Uri.parse(url));
            req.setTitle("GRIMY MOVIES "+version);req.setDescription("Downloading update");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setAllowedOverMetered(true);req.setAllowedOverRoaming(false);
            req.setDestinationInExternalFilesDir(activity,Environment.DIRECTORY_DOWNLOADS,"nova-files-update.apk");
            downloadManager=(DownloadManager)activity.getSystemService(Context.DOWNLOAD_SERVICE);
            downloadId=downloadManager.enqueue(req);
            receiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){
                if(i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID,-1)!=downloadId)return;
                try{
                    DownloadManager.Query q=new DownloadManager.Query().setFilterById(downloadId);
                    android.database.Cursor cur=downloadManager.query(q);
                    if(cur!=null&&cur.moveToFirst()){
                        int status=cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                        if(status==DownloadManager.STATUS_SUCCESSFUL){cur.close();stopProgressPolling();unregister();
                            if(!verifyDownloadedApk()){
                                File bad=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");
                                if(bad.exists())bad.delete();
                                post(()->listener.onMessage("Update integrity check failed. The APK was deleted and will not be installed."));
                                return;
                            }
                            post(()->listener.onDownloadProgress(100,1,1));post(()->listener.onDownloadComplete());install();}
                        else if(status==DownloadManager.STATUS_FAILED){int reason=cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));cur.close();stopProgressPolling();unregister();post(()->listener.onMessage("Update download failed (code "+reason+")."));}
                        else cur.close();
                    }
                }catch(Exception e){unregister();post(()->listener.onMessage("Unable to finish update download: "+e.getMessage()));}
            }};
            if(Build.VERSION.SDK_INT>=33)activity.registerReceiver(receiver,new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),Context.RECEIVER_NOT_EXPORTED);
            else activity.registerReceiver(receiver,new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
            listener.onMessage("Update download started. Progress is shown here in GRIMY MOVIES.");
            startProgressPolling();
        }catch(Exception e){listener.onMessage("Could not start download: "+e.getMessage());}
    }
    private void startProgressPolling(){
        stopProgressPolling();
        progressPoll=new Runnable(){@Override public void run(){
            if(downloadManager==null||downloadId<0)return;
            try{
                DownloadManager.Query q=new DownloadManager.Query().setFilterById(downloadId);
                android.database.Cursor cur=downloadManager.query(q);
                if(cur!=null&&cur.moveToFirst()){
                    long done=cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total=cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    int percent=total>0?(int)Math.min(100,(done*100L)/total):0;
                    cur.close();post(()->listener.onDownloadProgress(percent,done,total));
                }else if(cur!=null)cur.close();
            }catch(Exception ignored){}
            progressHandler.postDelayed(this,500);
        }};
        progressHandler.post(progressPoll);
    }
    private void stopProgressPolling(){if(progressPoll!=null)progressHandler.removeCallbacks(progressPoll);progressPoll=null;}
    private void unregister(){try{if(receiver!=null)activity.unregisterReceiver(receiver);}catch(Exception ignored){}receiver=null;}
    private boolean verifyDownloadedApk(){
        try{
            File file=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");
            if(!file.isFile()||file.length()<500000L||downloadedDigest.length()!=64)return false;
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(file)){
                byte[] buffer=new byte[65536];int n;
                while((n=in.read(buffer))!=-1)md.update(buffer,0,n);
            }
            StringBuilder hex=new StringBuilder();
            for(byte value:md.digest())hex.append(String.format(Locale.ROOT,"%02x",value&0xff));
            if(!downloadedDigest.equalsIgnoreCase(hex.toString()))return false;

            android.content.pm.PackageInfo archive=
                activity.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),0);
            if(archive==null||!activity.getPackageName().equals(archive.packageName))return false;
            long archiveCode=Build.VERSION.SDK_INT>=28?archive.getLongVersionCode():archive.versionCode;
            return archiveCode>localVersionCode();
        }catch(Exception e){return false;}
    }
    private void install(){
        File file=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");
        if(!file.exists()){listener.onMessage("Downloaded APK was not found.");return;}
        if(!verifyDownloadedApk()){if(file.exists())file.delete();listener.onMessage("APK SHA-256 verification failed. Installation was blocked.");return;}
        if(Build.VERSION.SDK_INT>=26&&!activity.getPackageManager().canRequestPackageInstalls()){
            awaitingInstallPermission=true;
            Intent settings=new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName()));
            activity.startActivity(settings);
            listener.onMessage("Allow GRIMY MOVIES to install updates. Return here and Android will continue automatically.");
            return;
        }
        try{
            Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".fileprovider",file);
            Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,"application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        }catch(Exception e){listener.onMessage("Could not open Android installer: "+e.getMessage());}
    }
    public void showWhatsNewIfNeeded(){
        String current=localVersionName();
        android.content.SharedPreferences p=activity.getSharedPreferences(PREF,0);
        String seen=p.getString("seen_version","");
        if(seen.isEmpty()){p.edit().putString("seen_version",current).apply();return;}
        if(current!=null&&!current.equals(seen)){
            p.edit().putString("seen_version",current).apply();
            new AlertDialog.Builder(activity).setTitle("What's New · "+current)
                .setMessage("Welcome to GRIMY MOVIES.\n\nExplore the updated file manager, storage browsing and in-app update experience.\n\n"+p.getString("release_notes",""))
                .setPositiveButton("Continue",null).show();
        }
    }
}
