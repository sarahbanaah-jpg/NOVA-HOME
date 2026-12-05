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
    // Pin the offline-generated X.509 EC public key here before enabling signed-manifest-only updates.
    // Empty by design in this candidate: legacy updater remains available until the owner supplies the public key.
    private static final String SIGNED_MANIFEST_PUBLIC_KEY_X509_BASE64="";
    private static final String SIGNED_MANIFEST_KEY_ID="grimy-update-p256-v1";
    private static final String SIGNED_MANIFEST_URL="https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/latest/download/update-manifest.json";
    private static final String SIGNED_MANIFEST_SIGNATURE_URL="https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/latest/download/update-manifest.sig";
    private static final String PREF="nova_update";
    private DownloadManager downloadManager;
    private long downloadId=-1;
    private BroadcastReceiver receiver;
    private String downloadedVersion="";
    private String downloadedName="nova-files-update.apk";
    private boolean awaitingInstallPermission=false;
    private String expectedSha256="";
    private final Handler progressHandler=new Handler(Looper.getMainLooper());
    private Runnable progressPoll;

    public UpdateManager(Activity a, Listener l){activity=a;listener=l;}
    public void check(boolean manual){
        if(!SIGNED_MANIFEST_PUBLIC_KEY_X509_BASE64.isEmpty()){
            checkSignedManifest(manual);
            return;
        }
        new Thread(()->{
            HttpURLConnection c=null;
            try{
                c=(HttpURLConnection)new URL(API).openConnection();
                c.setRequestProperty("Accept","application/vnd.github+json");
                c.setRequestProperty("User-Agent","GRIMY-MOVIES-Android");
                c.setConnectTimeout(12000);c.setReadTimeout(12000);
                int code=c.getResponseCode();
                if(code!=200)throw new IOException("Release service returned HTTP "+code);
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
                try(InputStream in=c.getInputStream()){while((n=in.read(b))!=-1)out.write(b,0,n);}
                JSONObject release=new JSONObject(out.toString("UTF-8"));
                String tag=release.optString("tag_name","").replaceFirst("^[vV]","");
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
                if(!url.startsWith("https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/download/"))
                    throw new IOException("The release APK URL is not a trusted GRIMY MOVIES release.");
                if(!digest.matches("(?i)^sha256:[0-9a-f]{64}$"))
                    throw new IOException("GitHub did not provide a valid SHA-256 checksum for this APK.");
                int remote=versionCode(tag),local=localVersionCode();
                if(remote<=local){
                    if(manual)post(()->listener.onMessage("GRIMY MOVIES is up to date (version "+localVersionName()+")."));
                    return;
                }
                final String v=tag,body=notes,apkUrl=url,apkName=name,apkDigest=digest.substring(7);
                post(()->{showUpdateNotification(v);listener.onUpdateAvailable(v,body,()->startDownload(v,apkUrl,apkName,apkDigest));});
            }catch(Exception e){
                if(manual)post(()->listener.onMessage("Could not check for updates: "+e.getMessage()));
            }finally{if(c!=null)c.disconnect();}
        }).start();
    }

    /**
     * Verifies the detached ECDSA signature over the exact manifest bytes before
     * trusting any version, URL or digest field. Once the public key is pinned,
     * all manifest errors fail closed; there is no fallback to unsigned metadata.
     */
    private void checkSignedManifest(boolean manual){
        new Thread(()->{
            try{
                byte[] manifestBytes=readHttpsBytes(SIGNED_MANIFEST_URL,262144);
                byte[] signatureText=readHttpsBytes(SIGNED_MANIFEST_SIGNATURE_URL,8192);
                byte[] signatureBytes=android.util.Base64.decode(signatureText,android.util.Base64.DEFAULT);
                if(!SignedUpdateManifestVerifier.verify(manifestBytes,signatureBytes,SIGNED_MANIFEST_PUBLIC_KEY_X509_BASE64))
                    throw new SecurityException("The update manifest signature is invalid.");
                JSONObject manifest=new JSONObject(new String(manifestBytes,"UTF-8"));
                if(manifest.optInt("schemaVersion",-1)!=1)throw new SecurityException("Unsupported update manifest format.");
                if(!SIGNED_MANIFEST_KEY_ID.equals(manifest.optString("keyId","")))throw new SecurityException("Unknown update signing key.");
                if(!activity.getPackageName().equals(manifest.optString("packageName","")))throw new SecurityException("The update manifest is for a different app.");
                String version=manifest.optString("versionName","");
                int remoteCode=manifest.optInt("versionCode",-1);
                if(version.isEmpty()||remoteCode<=0||versionCode(version)!=remoteCode)throw new SecurityException("The update version metadata is invalid.");
                String expiry=manifest.optString("expiresAt","");
                java.text.SimpleDateFormat format=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US);
                format.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                format.setLenient(false);
                java.util.Date expires=format.parse(expiry);
                if(expires==null||expires.getTime()<=System.currentTimeMillis())throw new SecurityException("The signed update manifest has expired.");
                String apkUrl=manifest.optString("apkUrl","");
                Uri parsed=Uri.parse(apkUrl);
                if(!"https".equalsIgnoreCase(parsed.getScheme())||!"github.com".equalsIgnoreCase(parsed.getHost())
                        ||parsed.getPath()==null||!parsed.getPath().startsWith("/sarahbanaah-jpg/NOVA-HOME/releases/download/"))
                    throw new SecurityException("The signed APK URL is outside the official release repository.");
                String sha=manifest.optString("sha256","");
                if(!sha.matches("(?i)^[0-9a-f]{64}$"))throw new SecurityException("The signed APK checksum is invalid.");
                int minimum=manifest.optInt("minimumVersionCode",0);
                if(minimum<0||minimum>remoteCode)throw new SecurityException("The minimum supported version is invalid.");
                int local=localVersionCode();
                if(remoteCode<=local){
                    if(manual)post(()->listener.onMessage("GRIMY MOVIES is up to date (version "+localVersionName()+")."));
                    return;
                }
                String notes=manifest.optString("releaseNotes","No release notes were provided.");
                String name=parsed.getLastPathSegment();
                if(name==null||!name.toLowerCase(Locale.ROOT).endsWith(".apk"))throw new SecurityException("The signed APK filename is invalid.");
                activity.getSharedPreferences(PREF,0).edit().putString("release_notes",notes).apply();
                post(()->{showUpdateNotification(version);listener.onUpdateAvailable(version,notes,()->startDownload(version,apkUrl,name,sha));});
            }catch(Exception error){
                if(manual)post(()->listener.onMessage("Secure update check failed: "+error.getMessage()));
            }
        }).start();
    }

    private byte[] readHttpsBytes(String address,int maxBytes)throws Exception{
        HttpURLConnection connection=null;
        try{
            URL url=new URL(address);
            if(!"https".equalsIgnoreCase(url.getProtocol()))throw new SecurityException("HTTPS is required.");
            connection=(HttpURLConnection)url.openConnection();
            connection.setInstanceFollowRedirects(true);
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("User-Agent","GRIMY-MOVIES-Android");
            connection.setRequestProperty("Accept","application/octet-stream");
            if(connection.getResponseCode()!=200)throw new IOException("Signed update service returned HTTP "+connection.getResponseCode());
            ByteArrayOutputStream output=new ByteArrayOutputStream();
            byte[] buffer=new byte[4096];int count;
            try(InputStream input=connection.getInputStream()){
                while((count=input.read(buffer))!=-1){
                    if(output.size()+count>maxBytes)throw new IOException("Signed update file is too large.");
                    output.write(buffer,0,count);
                }
            }
            return output.toByteArray();
        }finally{if(connection!=null)connection.disconnect();}
    }

    private int localVersionCode(){
        try{PackageInfo p=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0);return (int)(Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode);}
        catch(Exception e){return 0;}
    }
    private String localVersionName(){
        try{return activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName;}
        catch(Exception e){return "unknown";}
    }
    private int versionCode(String v){
        try{String[] p=v.split("[.-]");int major=Integer.parseInt(p[0]),minor=p.length>1?Integer.parseInt(p[1]):0,patch=p.length>2?Integer.parseInt(p[2]):0;return major*10000+minor*100+patch;}
        catch(Exception e){return -1;}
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
        expectedSha256=activity.getSharedPreferences(PREF,0).getString("expected_sha256","");
        downloadedVersion=activity.getSharedPreferences(PREF,0).getString("downloaded_version","");
        if(Build.VERSION.SDK_INT>=26&&!activity.getPackageManager().canRequestPackageInstalls()){listener.onMessage("Install permission is still disabled. Enable it in Android settings and check for updates again.");return;}
        File file=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");if(file.exists())install();
    }
    private void post(Runnable r){activity.runOnUiThread(()->{if(!activity.isFinishing())r.run();});}
    private void startDownload(String version,String url,String name,String sha256){
        try{
            downloadedVersion=version;downloadedName=name;expectedSha256=sha256;
            activity.getSharedPreferences(PREF,0).edit().putString("expected_sha256",sha256).putString("downloaded_version",version).apply();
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
                        if(status==DownloadManager.STATUS_SUCCESSFUL){
                            cur.close();stopProgressPolling();unregister();
                            if(!verifyDownloadedApk()){
                                File bad=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");
                                if(bad.exists())bad.delete();
                                post(()->listener.onMessage("Update verification failed. The APK was deleted and was not installed."));
                                return;
                            }
                            post(()->listener.onDownloadProgress(100,1,1));post(()->listener.onDownloadComplete());install();
                        }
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
    private void install(){
        File file=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");
        if(!file.exists()){listener.onMessage("Downloaded APK was not found.");return;}
        if(!verifyDownloadedApk()){
            file.delete();
            listener.onMessage("Update verification failed. The APK was deleted and was not installed.");
            return;
        }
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
    private boolean verifyDownloadedApk(){
        try{
            File file=new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"nova-files-update.apk");
            if(!file.isFile()||expectedSha256==null||!expectedSha256.matches("(?i)^[0-9a-f]{64}$"))return false;
            java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(file)){
                byte[] buffer=new byte[64*1024];int count;
                while((count=in.read(buffer))!=-1)digest.update(buffer,0,count);
            }
            StringBuilder actual=new StringBuilder();
            for(byte value:digest.digest())actual.append(String.format(Locale.ROOT,"%02x",value&0xff));
            if(!actual.toString().equalsIgnoreCase(expectedSha256))return false;
            int signingFlags=Build.VERSION.SDK_INT>=28
                ?android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                :android.content.pm.PackageManager.GET_SIGNATURES;
            android.content.pm.PackageInfo archive=activity.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),signingFlags);
            if(archive==null||!activity.getPackageName().equals(archive.packageName))return false;
            long archiveCode=Build.VERSION.SDK_INT>=28?archive.getLongVersionCode():archive.versionCode;
            if(archiveCode<=localVersionCode()||archiveCode!=versionCode(downloadedVersion))return false;
            android.content.pm.PackageInfo installed=activity.getPackageManager().getPackageInfo(activity.getPackageName(),signingFlags);
            return signerFingerprints(installed).equals(signerFingerprints(archive));
        }catch(Exception e){return false;}
    }
    private java.util.Set<String> signerFingerprints(android.content.pm.PackageInfo info)throws Exception{
        android.content.pm.Signature[] signatures;
        if(Build.VERSION.SDK_INT>=28&&info.signingInfo!=null){
            signatures=info.signingInfo.getApkContentsSigners();
        }else{
            signatures=info.signatures;
        }
        if(signatures==null||signatures.length==0)throw new SecurityException("APK signing certificate is missing.");
        java.util.Set<String> fingerprints=new java.util.TreeSet<>();
        java.security.MessageDigest sha=java.security.MessageDigest.getInstance("SHA-256");
        for(android.content.pm.Signature signature:signatures){
            byte[] digest=sha.digest(signature.toByteArray());
            StringBuilder hex=new StringBuilder();
            for(byte value:digest)hex.append(String.format(Locale.ROOT,"%02x",value&0xff));
            fingerprints.add(hex.toString());
        }
        return fingerprints;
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
