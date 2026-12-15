package com.novahome.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

/** GRIMY MOVIES 3.0: authenticated social, cloud, local music, notifications and GRIMI hub. */
public final class GrimySuiteActivity extends Activity {
    private static final String BASE="https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String KEY="sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final int BG=0xFF080812, PANEL=0xFF171725, GOLD=0xFFE8C56A, MUTED=0xFFB9B4C4;
    private static final int PICK_UPLOAD=5101, SAVE_DOWNLOAD=5102, REQUEST_AUDIO=5103, PICK_STATUS_MEDIA=5104;
    private SharedPreferences prefs;
    private String token="", uid="", email="", username="";
    private LinearLayout root, body;
    private TextView status;
    private MediaPlayer player;
    private Uri selectedCloudUri;
    private String selectedCloudName="";
    private String selectedCloudPath="";
    private LinearLayout statusListContainer;
    private String chatUserId="", chatUsername="";
    private final List<Uri> musicUris=new ArrayList<>();
    private final List<String> musicNames=new ArrayList<>();
    private boolean busy=false;
    private final Handler chatHandler=new Handler(Looper.getMainLooper());
    private Runnable chatPoll;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        prefs=getSharedPreferences("grimy_suite",MODE_PRIVATE);
        token=prefs.getString("access_token","");uid=prefs.getString("user_id","");email=prefs.getString("email","");username=prefs.getString("username","");
        if(!token.isEmpty()&&!uid.isEmpty()) dashboard(); else authScreen();
    }

    private void scheduleNotificationSync(){
        try{
            SharedPreferences notificationState=getSharedPreferences("nexora_notification_state",MODE_PRIVATE);
            if(notificationState.getString("last_notified_at","").isEmpty()){
                java.text.SimpleDateFormat iso=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS+00:00",Locale.US);
                iso.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                notificationState.edit().putString("last_notified_at",iso.format(new java.util.Date())).apply();
            }
            PeriodicWorkRequest request=new PeriodicWorkRequest.Builder(
                    GrimyNotificationWorker.class,15,TimeUnit.MINUTES).build();
            WorkManager manager=WorkManager.getInstance(getApplicationContext());
            manager.enqueueUniquePeriodicWork(
                    "nexora_notification_sync",ExistingPeriodicWorkPolicy.KEEP,request);
        }catch(Exception ignored){}
    }

    private void authScreen(){
        shell("GRIMY CONNECT","Create an account or sign in to use GRIMY social and cloud services.");
        EditText mail=field("Email address"), pass=field("Password (minimum 8 characters)");
        pass.setInputType(129);
        body.addView(mail,lp(-1,52,10,0));body.addView(pass,lp(-1,52,10,0));
        TextView signIn=button("SIGN IN"), signUp=button("CREATE ACCOUNT");
        body.addView(signIn,lp(-1,52,16,0));body.addView(signUp,lp(-1,52,10,0));
        status=label("Use an email and password. Email confirmation may be required by the account settings.",12,MUTED,false);
        body.addView(status,lp(-1,-2,14,0));
        signIn.setOnClickListener(v->auth(mail.getText().toString().trim(),pass.getText().toString(),false));
        signUp.setOnClickListener(v->auth(mail.getText().toString().trim(),pass.getText().toString(),true));
    }

    private void auth(String mail,String password,boolean signup){
        if(mail.isEmpty()||password.length()<8){say("Enter a valid email and a password of at least 8 characters.");return;}
        busy(true,"Connecting securely…");
        new Thread(()->{
            try{
                JSONObject payload=new JSONObject();payload.put("email",mail);payload.put("password",password);
                JSONObject data=api((signup?"/auth/v1/signup":"/auth/v1/token?grant_type=password"),"POST",payload,null);
                String access=data.optString("access_token","");String userId=data.optJSONObject("user")==null?"":data.optJSONObject("user").optString("id","");
                if(access.isEmpty()||userId.isEmpty()){
                    runOnUiThread(()->busy(false,"Account created. Check your email if confirmation is enabled, then sign in."));
                    return;
                }
                token=access;uid=userId;email=mail;
                prefs.edit().putString("access_token",token).putString("user_id",uid).putString("email",email).putString("refresh_token",data.optString("refresh_token","")).apply();
                if(!signup){
                    JSONArray mine=apiArray("/rest/v1/grimy_profiles?id=eq."+userId+"&select=username",null);
                    if(mine.length()>0) username=mine.optJSONObject(0).optString("username","");
                }
                final boolean hasProfile=!username.isEmpty();
                if(hasProfile) prefs.edit().putString("username",username).apply();
                runOnUiThread(()->{busy(false,"Signed in.");if(!signup&&hasProfile)dashboard();else profileSetup();});
            }catch(Exception e){runOnUiThread(()->busy(false,"Sign-in failed: "+safe(e.getMessage())));}
        }).start();
    }

    private void profileSetup(){
        shell("SET UP GRIMY CONNECT","Choose a public username so friends can find you.");
        EditText display=field("Display name"), handle=field("Username (3–24 letters, numbers or _)");body.addView(display,lp(-1,52,10,0));body.addView(handle,lp(-1,52,10,0));
        TextView save=button("SAVE PROFILE");body.addView(save,lp(-1,52,16,0));
        save.setOnClickListener(v->{
            String u=handle.getText().toString().trim();String d=display.getText().toString().trim();
            if(!u.matches("[A-Za-z0-9_]{3,24}")||d.isEmpty()){say("Check your username and display name.");return;}
            new Thread(()->{try{
                JSONObject p=new JSONObject();p.put("id",uid);p.put("username",u);p.put("display_name",d);
                api("/rest/v1/grimy_profiles?on_conflict=id","POST",p,"resolution=merge-duplicates,return=representation");
                username=u;prefs.edit().putString("username",u).apply();runOnUiThread(this::dashboard);
            }catch(Exception e){runOnUiThread(()->say("Could not save profile: "+safe(e.getMessage())));}}).start();
        });
    }

    private void dashboard(){
        scheduleNotificationSync();
        shell("NEXORA SOCIAL","Your people, conversations, files and AI in one place.");
        TextView who=label("Signed in as @"+(username.isEmpty()?email:username),13,GOLD,true);body.addView(who,lp(-1,-2,0,18));
        addTile("GRIMY CONNECT","Find people and send friend requests.",()->connectPage());
        addTile("GRIMY CHAT","Send private messages to accepted contacts.",()->chatPage());
        addTile("GRIMY GROUPS","Create public groups and chat with members.",()->groupsPage());
        addTile("GRIMY STATUS","Share a short update that expires after 24 hours.",()->statusPage());
        addTile("GRIMY CLOUD","Back up and retrieve your files privately.",()->cloudPage());
        addTile("NEXORA MUSIC","Open your immersive 3D music player, playlists and local library.",()->startActivity(new Intent(this,MusicPlayerActivity.class)));
        addTile("GRIMY NOTIFICATIONS","Inbox plus background sync when Android schedules it (about every 15 minutes).",()->notificationsPage());
        addTile("GRIMI INTELLIGENCE","Open your GRIMI AI assistant.",()->startActivity(new Intent(this,GrimiAiActivity.class)));
        TextView logout=button("SIGN OUT");body.addView(logout,lp(-1,48,18,0));
        logout.setOnClickListener(v->{WorkManager.getInstance(getApplicationContext()).cancelUniqueWork("nexora_notification_sync");getSharedPreferences("nexora_notification_state",MODE_PRIVATE).edit().clear().apply();prefs.edit().clear().apply();token="";uid="";username="";authScreen();});
    }

    private void connectPage(){
        shell("GRIMY CONNECT","Find a username and send a friend request.");
        EditText search=field("Search exact username");body.addView(search,lp(-1,52,8,0));
        TextView find=button("FIND USER");body.addView(find,lp(-1,48,8,0));
        TextView results=label("",13,Color.WHITE,false);body.addView(results,lp(-1,-2,12,0));
        find.setOnClickListener(v->new Thread(()->{try{
            String q=URLEncoder.encode(search.getText().toString().trim(),"UTF-8");
            JSONArray rows=apiArray("/rest/v1/grimy_profiles?username=eq."+q+"&select=id,username,display_name",null);
            runOnUiThread(()->{
                if(rows.length()==0){results.setText("No matching account.");return;}
                JSONObject p=rows.optJSONObject(0);String friendId=p.optString("id"),handle=p.optString("username"),name=p.optString("display_name");
                results.setText(name+"  @"+handle);
                TextView add=button("SEND FRIEND REQUEST");body.addView(add,lp(-1,48,8,0));
                add.setOnClickListener(v2->new Thread(()->{try{
                    JSONObject req=new JSONObject();req.put("requester_id",uid);req.put("addressee_id",friendId);req.put("status","pending");
                    api("/rest/v1/grimy_friendships","POST",req,"return=minimal");
                    runOnUiThread(()->say("Friend request sent to @"+handle));
                }catch(Exception e){runOnUiThread(()->say("Request failed: "+safe(e.getMessage())));}}).start());
            });
        }catch(Exception e){runOnUiThread(()->say("Search failed: "+safe(e.getMessage())));}}).start());
        TextView inbox=button("VIEW FRIEND REQUESTS");body.addView(inbox,lp(-1,48,18,0));inbox.setOnClickListener(v->requestsPage());
    }

    private void requestsPage(){
        shell("FRIEND REQUESTS","Accept requests to enable private chat.");
        TextView list=label("Loading…",13,Color.WHITE,false);body.addView(list);
        new Thread(()->{try{
            JSONArray a=apiArray("/rest/v1/grimy_friendships?addressee_id=eq."+uid+"&status=eq.pending&select=id,requester_id,created_at",null);
            runOnUiThread(()->{
                list.setText(a.length()==0?"No pending requests.":"Pending requests: "+a.length());
                for(int i=0;i<a.length();i++){JSONObject row=a.optJSONObject(i);String id=row.optString("id"),from=row.optString("requester_id");
                    TextView accept=button("ACCEPT REQUEST  "+from.substring(0,Math.min(8,from.length())));
                    body.addView(accept,lp(-1,48,8,0));accept.setOnClickListener(v->new Thread(()->{try{
                        JSONObject patch=new JSONObject();patch.put("status","accepted");
                        socialAction("accept_friend_request",id);
                        runOnUiThread(()->{accept.setText("ACCEPTED");accept.setEnabled(false);});
                    }catch(Exception e){runOnUiThread(()->say("Could not accept: "+safe(e.getMessage())));}}).start());
                }
            });
        }catch(Exception e){runOnUiThread(()->list.setText("Could not load requests: "+safe(e.getMessage())));}}).start();
    }

    private void chatPage(){
        shell("GRIMY CHAT","Enter a username you have accepted as a contact.");
        EditText target=field("Friend username");body.addView(target,lp(-1,50,8,0));
        TextView open=button("OPEN CONVERSATION");body.addView(open,lp(-1,48,8,0));
        open.setOnClickListener(v->new Thread(()->{try{
            String q=URLEncoder.encode(target.getText().toString().trim(),"UTF-8");
            JSONArray profiles=apiArray("/rest/v1/grimy_profiles?username=eq."+q+"&select=id,username",null);
            if(profiles.length()==0)throw new Exception("Username not found.");
            JSONObject p=profiles.getJSONObject(0);chatUserId=p.getString("id");chatUsername=p.getString("username");
            JSONArray f=apiArray("/rest/v1/grimy_friendships?status=eq.accepted&or=(and(requester_id.eq."+uid+",addressee_id.eq."+chatUserId+"),and(requester_id.eq."+chatUserId+",addressee_id.eq."+uid+"))&select=id",null);
            if(f.length()==0)throw new Exception("Accept a friend request before chatting.");
            runOnUiThread(this::conversation);
        }catch(Exception e){runOnUiThread(()->say(safe(e.getMessage())));}}).start());
    }

    private void conversation(){
        shell("CHAT  @"+chatUsername,"Messages are private to the two participants.");
        EditText search=field("Search loaded messages");
        body.addView(search,lp(-1,48,8,0));
        TextView searchButton=button("SEARCH MESSAGES");
        body.addView(searchButton,lp(-1,42,8,0));
        LinearLayout messages=new LinearLayout(this);messages.setOrientation(1);
        ScrollView scroll=new ScrollView(this);scroll.addView(messages);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        EditText composer=field("Write a message");body.addView(composer,lp(-1,52,8,0));
        TextView send=button("SEND MESSAGE");body.addView(send,lp(-1,48,8,0));
        final JSONArray[] latestRows={new JSONArray()};
        final String[] activeQuery={""};
        Runnable renderMessages=()->{
            messages.removeAllViews();
            String query=activeQuery[0].toLowerCase(Locale.ROOT);
            int shown=0;
            for(int i=0;i<latestRows[0].length();i++){
                JSONObject m=latestRows[0].optJSONObject(i);
                if(m==null)continue;
                String messageBody=m.optString("body","");
                if(!query.isEmpty()&&!messageBody.toLowerCase(Locale.ROOT).contains(query))continue;
                boolean mine=m.optString("sender_id").equals(uid);
                String prefix=mine?"You: ":"@"+chatUsername+": ";
                String seen=mine&&!m.optString("read_at").isEmpty()?" · Seen":"";
                TextView t=label(prefix+messageBody+seen,13,Color.WHITE,false);
                t.setPadding(dp(10),dp(8),dp(10),dp(8));
                messages.addView(t);
                shown++;
            }
            if(shown==0){
                String empty=activeQuery[0].isEmpty()?"No messages loaded yet.":"No matching messages in the loaded conversation.";
                messages.addView(label(empty,13,MUTED,false));
            }
        };
        searchButton.setOnClickListener(v->{
            activeQuery[0]=search.getText().toString().trim();
            renderMessages.run();
        });
        Runnable refresh=()->new Thread(()->{try{
            String filter="or=(and(sender_id.eq."+uid+",recipient_id.eq."+chatUserId+"),and(sender_id.eq."+chatUserId+",recipient_id.eq."+uid+"))";
            JSONArray rows=apiArray("/rest/v1/grimy_messages?"+filter+"&select=sender_id,body,created_at,read_at&order=created_at.asc&limit=100",null);
            JSONObject readPatch=new JSONObject();readPatch.put("read_at",utcNow());
            api("/rest/v1/grimy_messages?sender_id=eq."+chatUserId+"&recipient_id=eq."+uid+"&read_at=is.null","PATCH",readPatch,"return=minimal");
            runOnUiThread(()->{latestRows[0]=rows;renderMessages.run();if(activeQuery[0].isEmpty())scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));});
        }catch(Exception e){runOnUiThread(()->say("Could not load messages: "+safe(e.getMessage())));}}).start();
        send.setOnClickListener(v->{String text=composer.getText().toString().trim();if(text.isEmpty())return;new Thread(()->{try{
            JSONObject m=new JSONObject();m.put("sender_id",uid);m.put("recipient_id",chatUserId);m.put("body",text);
            api("/rest/v1/grimy_messages","POST",m,"return=minimal");runOnUiThread(()->composer.setText(""));refresh.run();
        }catch(Exception e){runOnUiThread(()->say("Message failed: "+safe(e.getMessage())));}}).start();});
        TextView refreshButton=button("REFRESH");body.addView(refreshButton,lp(-1,42,8,0));refreshButton.setOnClickListener(v->refresh.run());refresh.run();
        chatPoll=()->{refresh.run();chatHandler.postDelayed(chatPoll,10000);};
        chatHandler.postDelayed(chatPoll,10000);
    }

    private void cloudPage(){
        shell("GRIMY CLOUD","Private storage tied to your account · maximum 100 MB per file.");
        TextView upload=button("UPLOAD PHOTO, MUSIC OR FILE");body.addView(upload,lp(-1,52,8,0));
        TextView refresh=button("VIEW MY CLOUD FILES");body.addView(refresh,lp(-1,48,8,0));
        TextView listing=label("Your files are private to your account.",12,MUTED,false);body.addView(listing,lp(-1,-2,12,0));
        upload.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_UPLOAD);});
        refresh.setOnClickListener(v->new Thread(()->{try{
            JSONObject body=new JSONObject();body.put("prefix",uid+"/");body.put("limit",100);body.put("offset",0);body.put("sortBy",new JSONObject().put("column","name").put("order","asc"));
            JSONArray files=apiArray("/storage/v1/object/list/grimy-cloud",body);
            runOnUiThread(()->{listing.setText(files.length()==0?"No files backed up yet.":files.length()+" cloud files");for(int i=0;i<files.length();i++){JSONObject f=files.optJSONObject(i);String name=f.optString("name");if(name.isEmpty())continue;String path=uid+"/"+name;
                TextView item=button("↓  "+name);bodyViewAdd(item);item.setOnClickListener(v2->{selectedCloudName=name;selectedCloudPath=path;Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);save.setType("*/*");save.addCategory(Intent.CATEGORY_OPENABLE);save.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(save,SAVE_DOWNLOAD);});
                item.setOnLongClickListener(v2->{
                    new AlertDialog.Builder(this).setMessage("Delete "+name+" from your private Drive?")
                        .setNegativeButton("CANCEL",null).setPositiveButton("DELETE",(dialog,which)->new Thread(()->{
                            try{api("/storage/v1/object/grimy-cloud/"+encodeStoragePath(path),"DELETE",null,null);runOnUiThread(()->say("File deleted from Drive."));}
                            catch(Exception e){runOnUiThread(()->say("Delete failed: "+safe(e.getMessage())));}
                        }).start()).show();return true;
                });}});
        }catch(Exception e){runOnUiThread(()->listing.setText("Could not list cloud files: "+safe(e.getMessage())));}}).start());
    }

    private void bodyViewAdd(View v){body.addView(v,lp(-1,46,7,0));}

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(request==PICK_UPLOAD){Uri uri=data.getData();new Thread(()->uploadCloud(uri)).start();}
        else if(request==SAVE_DOWNLOAD){Uri dest=data.getData();new Thread(()->downloadCloud(selectedCloudPath,dest)).start();}
        else if(request==PICK_STATUS_MEDIA){Uri uri=data.getData();new Thread(()->uploadStatusMedia(uri)).start();}
    }
    private void uploadCloud(Uri uri){
        try{
            String mime=getContentResolver().getType(uri);if(mime==null)mime="application/octet-stream";
            String name="file-"+UUID.randomUUID();try(Cursor c=getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(ix>=0)name=c.getString(ix);}}
            String safe=name.replaceAll("[^A-Za-z0-9._-]","_");String path=uid+"/"+System.currentTimeMillis()+"-"+safe;
            HttpURLConnection c=(HttpURLConnection)new URL(BASE+"/storage/v1/object/grimy-cloud/"+path.replace(" ","%20")).openConnection();
            c.setRequestMethod("POST");c.setDoOutput(true);c.setConnectTimeout(20000);c.setReadTimeout(120000);c.setRequestProperty("apikey",KEY);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type",mime);c.setRequestProperty("x-upsert","false");
            try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=c.getOutputStream()){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
            int status=c.getResponseCode();String response=read(c,status);c.disconnect();if(status<200||status>=300)throw new Exception(response);
            runOnUiThread(()->say("Uploaded to GRIMY CLOUD: "+safe));
        }catch(Exception e){runOnUiThread(()->say("Upload failed: "+safe(e.getMessage())));}
    }
    private void downloadCloud(String path,Uri destination){
        try{
            HttpURLConnection c=(HttpURLConnection)new URL(BASE+"/storage/v1/object/authenticated/grimy-cloud/"+path.replace(" ","%20")).openConnection();
            c.setRequestProperty("apikey",KEY);c.setRequestProperty("Authorization","Bearer "+token);c.setConnectTimeout(20000);c.setReadTimeout(120000);
            int status=c.getResponseCode();if(status<200||status>=300)throw new Exception(read(c,status));
            try(InputStream in=c.getInputStream();OutputStream out=getContentResolver().openOutputStream(destination)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
            c.disconnect();runOnUiThread(()->say("Cloud file downloaded."));
        }catch(Exception e){runOnUiThread(()->say("Download failed: "+safe(e.getMessage())));}
    }

    private void musicPage(){
        shell("GRIMY MUSIC","Play music stored locally on this phone.");
        TextView scan=button("SCAN LOCAL MUSIC");body.addView(scan,lp(-1,48,8,0));
        LinearLayout list=new LinearLayout(this);list.setOrientation(1);ScrollView sc=new ScrollView(this);sc.addView(list);body.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        scan.setOnClickListener(v->{
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.READ_MEDIA_AUDIO},REQUEST_AUDIO);return;}
            loadMusic(list);
        });
        if(Build.VERSION.SDK_INT<33&&checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},REQUEST_AUDIO);}
        else loadMusic(list);
    }
    private void loadMusic(LinearLayout list){
        list.removeAllViews();musicUris.clear();musicNames.clear();
        String[] cols={MediaStore.Audio.Media._ID,MediaStore.Audio.Media.TITLE,MediaStore.Audio.Media.ARTIST};
        try(Cursor c=getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,cols,MediaStore.Audio.Media.IS_MUSIC+"!=0",null,MediaStore.Audio.Media.TITLE+" COLLATE NOCASE ASC")){
            if(c!=null)while(c.moveToNext()){long id=c.getLong(0);String title=c.getString(1),artist=c.getString(2);Uri uri=Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,String.valueOf(id));musicUris.add(uri);musicNames.add(title);final int index=musicUris.size()-1;TextView item=button("▶  "+title+" · "+artist);list.addView(item,lp(-1,48,6,0));item.setOnClickListener(v->play(index));}
        }catch(Exception e){say("Music scan failed: "+safe(e.getMessage()));}
        if(musicUris.isEmpty())list.addView(label("No local music found. Check audio permission or add songs to your phone.",13,MUTED,false));
    }
    private void play(int index){
        try{if(player!=null){player.release();player=null;}player=new MediaPlayer();player.setDataSource(this,musicUris.get(index));player.setOnPreparedListener(mp->mp.start());player.setOnCompletionListener(mp->{mp.release();player=null;});player.prepareAsync();say("Playing "+musicNames.get(index));}
        catch(Exception e){say("Could not play track: "+safe(e.getMessage()));}
    }

    private void notificationsPage(){
        shell("GRIMY NOTIFICATIONS","Your recent account and message notifications.");
        TextView list=label("Loading notifications…",13,Color.WHITE,false);body.addView(list);
        new Thread(()->{try{
            JSONArray a=apiArray("/rest/v1/grimy_notifications?user_id=eq."+uid+"&select=id,title,body,created_at,read_at&order=created_at.desc&limit=50",null);
            runOnUiThread(()->{list.setText(a.length()==0?"You're all caught up.":"");for(int i=0;i<a.length();i++){JSONObject n=a.optJSONObject(i);String id=n.optString("id");TextView item=label(n.optString("title")+"\n"+n.optString("body")+"\n"+n.optString("created_at"),13,Color.WHITE,false);item.setPadding(dp(12),dp(12),dp(12),dp(12));item.setBackground(panel());body.addView(item,lp(-1,-2,7,0));item.setOnClickListener(v->new Thread(()->{try{socialAction("mark_notification_read",id);runOnUiThread(()->item.setAlpha(.55f));}catch(Exception ignored){}}).start());}});
        }catch(Exception e){runOnUiThread(()->list.setText("Could not load notifications: "+safe(e.getMessage())));}}).start();
    }

    private void groupsPage(){
        shell("GRIMY GROUPS","Discover public groups, join a conversation, or create your own.");
        TextView create=button("CREATE GROUP");body.addView(create,lp(-1,48,8,0));
        TextView listing=label("Loading groups…",13,Color.WHITE,false);body.addView(listing,lp(-1,-2,12,0));
        create.setOnClickListener(v->{
            LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);
            EditText name=field("Group name");EditText description=field("Description (optional)");
            CheckBox privateGroup=new CheckBox(this);privateGroup.setText("Private · invite-only");privateGroup.setTextColor(Color.WHITE);
            fields.addView(name,lp(-1,50,6,0));fields.addView(description,lp(-1,50,8,0));fields.addView(privateGroup,lp(-1,48,6,0));
            new AlertDialog.Builder(this).setTitle("Create a group").setView(fields)
                .setNegativeButton("CANCEL",null).setPositiveButton("CREATE",(d,w)->new Thread(()->{
                    try{
                        String n=name.getText().toString().trim(), desc=description.getText().toString().trim();
                        if(n.length()<2||n.length()>60)throw new Exception("Group name must be 2–60 characters.");
                        JSONObject g=new JSONObject();g.put("owner_id",uid);g.put("name",n);g.put("description",desc);g.put("visibility",privateGroup.isChecked()?"private":"public");
                        JSONArray created=apiArray("/rest/v1/grimy_groups?select=id",g);
                        if(created.length()==0)throw new Exception("Group was not created.");
                        String id=created.getJSONObject(0).getString("id");
                        JSONObject member=new JSONObject();member.put("group_id",id);member.put("user_id",uid);member.put("role","owner");
                        api("/rest/v1/grimy_group_members","POST",member,"return=minimal");
                        runOnUiThread(()->{say("Group created.");groupDetail(id,n);});
                    }catch(Exception e){runOnUiThread(()->say("Could not create group: "+safe(e.getMessage())));}
                }).start()).show();
        });
        new Thread(()->{try{
            JSONArray groups=apiArray("/rest/v1/grimy_groups?select=id,name,description,visibility,owner_id&order=created_at.desc&limit=100",null);
            runOnUiThread(()->{
                listing.setText(groups.length()==0?"No groups yet. Create the first public group.":"Available groups");
                for(int i=0;i<groups.length();i++){
                    JSONObject g=groups.optJSONObject(i);String id=g.optString("id"),name=g.optString("name");
                    String desc=g.optString("description");String owner=g.optString("owner_id");String visibility=g.optString("visibility","public");
                    TextView item=label(name+"\n"+desc+"\n"+(owner.equals(uid)?"Your group":visibility.equals("private")?"Private group":"Public group"),14,Color.WHITE,true);
                    item.setPadding(dp(14),dp(12),dp(14),dp(12));item.setBackground(panel());body.addView(item,lp(-1,-2,8,0));
                    item.setOnClickListener(v->new Thread(()->{
                        try{
                            JSONArray mine=apiArray("/rest/v1/grimy_group_members?group_id=eq."+id+"&user_id=eq."+uid+"&select=group_id",null);
                            if(mine.length()==0){
                                JSONObject join=new JSONObject();join.put("group_id",id);join.put("user_id",uid);join.put("role","member");
                                api("/rest/v1/grimy_group_members","POST",join,"return=minimal");
                            }
                            runOnUiThread(()->groupDetail(id,name));
                        }catch(Exception e){runOnUiThread(()->say("Could not join group: "+safe(e.getMessage())));}
                    }).start());
                }
            });
        }catch(Exception e){runOnUiThread(()->listing.setText("Could not load groups: "+safe(e.getMessage())));}}).start();
    }

    private void groupDetail(String groupId,String groupName){
        shell(groupName,"Group chat · only approved group members can read or post.");
        LinearLayout messages=new LinearLayout(this);messages.setOrientation(1);
        ScrollView scroll=new ScrollView(this);scroll.addView(messages);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView invite=button("INVITE AN ACCEPTED CONTACT");body.addView(invite,lp(-1,44,6,0));
        invite.setOnClickListener(v->{
            EditText handle=field("Friend username");
            new AlertDialog.Builder(this).setTitle("Invite to group").setView(handle)
                .setNegativeButton("CANCEL",null).setPositiveButton("INVITE",(d,w)->new Thread(()->{
                    try{
                        String q=URLEncoder.encode(handle.getText().toString().trim(),"UTF-8");
                        JSONArray found=apiArray("/rest/v1/grimy_profiles?username=eq."+q+"&select=id,username",null);
                        if(found.length()==0)throw new Exception("Username not found.");
                        String inviteId=found.getJSONObject(0).getString("id");
                        JSONArray friendship=apiArray("/rest/v1/grimy_friendships?status=eq.accepted&or=(and(requester_id.eq."+uid+",addressee_id.eq."+inviteId+"),and(requester_id.eq."+inviteId+",addressee_id.eq."+uid+"))&select=id",null);
                        if(friendship.length()==0)throw new Exception("Only accepted contacts can be invited.");
                        JSONObject member=new JSONObject();member.put("group_id",groupId);member.put("user_id",inviteId);member.put("role","member");
                        api("/rest/v1/grimy_group_members","POST",member,"return=minimal");
                        runOnUiThread(()->say("Contact invited to "+groupName+"."));
                    }catch(Exception e){runOnUiThread(()->say("Invite failed: "+safe(e.getMessage())));}
                }).start()).show();
        });
        EditText composer=field("Write to the group");body.addView(composer,lp(-1,52,8,0));
        TextView send=button("SEND TO GROUP");body.addView(send,lp(-1,48,8,0));
        TextView refreshButton=button("REFRESH");body.addView(refreshButton,lp(-1,42,8,0));
        Runnable refresh=()->new Thread(()->{try{
            JSONArray rows=apiArray("/rest/v1/grimy_group_messages?group_id=eq."+groupId+"&select=sender_id,body,created_at&order=created_at.asc&limit=150",null);
            runOnUiThread(()->{
                messages.removeAllViews();
                for(int i=0;i<rows.length();i++){
                    JSONObject m=rows.optJSONObject(i);String sender=m.optString("sender_id");
                    String who=sender.equals(uid)?"You":sender.substring(0,Math.min(8,sender.length()));
                    TextView line=label(who+": "+m.optString("body"),13,Color.WHITE,false);
                    line.setPadding(dp(10),dp(9),dp(10),dp(9));line.setBackground(panel());messages.addView(line,lp(-1,-2,4,0));
                }
                if(rows.length()==0)messages.addView(label("No messages yet. Start the conversation.",13,MUTED,false));
                scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
            });
        }catch(Exception e){runOnUiThread(()->say("Could not refresh group: "+safe(e.getMessage())));}}).start();
        send.setOnClickListener(v->{
            String value=composer.getText().toString().trim();if(value.isEmpty())return;
            new Thread(()->{try{
                JSONObject m=new JSONObject();m.put("group_id",groupId);m.put("sender_id",uid);m.put("body",value);
                api("/rest/v1/grimy_group_messages","POST",m,"return=minimal");
                runOnUiThread(()->composer.setText(""));refresh.run();
            }catch(Exception e){runOnUiThread(()->say("Message failed: "+safe(e.getMessage())));}}).start();
        });
        refreshButton.setOnClickListener(v->refresh.run());refresh.run();
    }

    private void statusPage(){
        shell("GRIMY STATUS","Post a short text update. Statuses expire automatically after 24 hours.");
        EditText content=field("What's happening? (up to 700 characters)");
        content.setSingleLine(false);content.setMinLines(3);content.setGravity(Gravity.TOP);
        body.addView(content,lp(-1,100,8,0));
        TextView publish=button("PUBLISH STATUS");body.addView(publish,lp(-1,48,8,0));
        TextView media=button("ADD PHOTO OR VIDEO STATUS");body.addView(media,lp(-1,46,8,0));
        media.setOnClickListener(v->{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.setType("*/*");
            pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"});
            pick.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,PICK_STATUS_MEDIA);
        });
        LinearLayout statusList=new LinearLayout(this);statusList.setOrientation(1);statusListContainer=statusList;body.addView(statusList,lp(-1,-2,14,0));
        publish.setOnClickListener(v->{
            String text=content.getText().toString().trim();
            if(text.isEmpty()||text.length()>700){say("Write a status of 1–700 characters.");return;}
            new Thread(()->{try{
                JSONObject s=new JSONObject();s.put("user_id",uid);s.put("content",text);s.put("media_type","text");
                api("/rest/v1/grimy_statuses","POST",s,"return=minimal");
                runOnUiThread(()->{content.setText("");say("Status published for 24 hours.");});
                loadStatuses(statusList);
            }catch(Exception e){runOnUiThread(()->say("Could not publish status: "+safe(e.getMessage())));}
            }).start();
        });
        loadStatuses(statusList);
    }

    private void loadStatuses(LinearLayout statusList){
        new Thread(()->{try{
            JSONArray rows=apiArray("/rest/v1/grimy_statuses?select=id,user_id,content,media_path,media_type,created_at,expires_at&order=created_at.desc&limit=100",null);
            runOnUiThread(()->{
                statusList.removeAllViews();
                statusList.addView(label(rows.length()==0?"No active statuses from you or your contacts yet.":"Active statuses",13,MUTED,false));

                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.optJSONObject(i);String owner=row.optString("user_id");
                    String who=owner.equals(uid)?"Your update":"Contact "+owner.substring(0,Math.min(8,owner.length()));
                    String mediaType=row.optString("media_type","text");
                    String mediaLabel=mediaType.equals("image")?"📷 PHOTO":mediaType.equals("video")?"▶ VIDEO":"";
                    TextView item=label(who+(mediaLabel.isEmpty()?"":" · "+mediaLabel)+"\n"+row.optString("content")+"\nExpires: "+row.optString("expires_at"),13,Color.WHITE,false);
                    item.setPadding(dp(12),dp(12),dp(12),dp(12));item.setBackground(panel());statusList.addView(item,lp(-1,-2,7,0));
                    String mediaPath=row.optString("media_path","");
                    if(!mediaPath.isEmpty())item.setOnClickListener(v->new Thread(()->openStatusMedia(mediaPath,mediaType)).start());
                    if(owner.equals(uid)){
                        item.setOnLongClickListener(v->{
                            new AlertDialog.Builder(this).setMessage("Delete this status?")
                                .setNegativeButton("CANCEL",null).setPositiveButton("DELETE",(d,w)->new Thread(()->{
                                    try{
                                        if(!mediaPath.isEmpty()){
                                            StringBuilder pth=new StringBuilder();
                                            for(String part:mediaPath.split("/")){if(pth.length()>0)pth.append("/");pth.append(URLEncoder.encode(part,"UTF-8").replace("+","%20"));}
                                            api("/storage/v1/object/nexora-statuses/"+pth.toString(),"DELETE",null,null);
                                        }
                                        api("/rest/v1/grimy_statuses?id=eq."+row.optString("id"),"DELETE",null,"return=minimal");
                                        runOnUiThread(()->{item.setVisibility(View.GONE);say("Status deleted.");});
                                    }
                                    catch(Exception e){runOnUiThread(()->say("Delete failed: "+safe(e.getMessage())));}
                                }).start()).show();return true;
                        });
                    }
                }
            });
        }catch(Exception e){runOnUiThread(()->statusList.addView(label("Could not load statuses: "+safe(e.getMessage()),13,Color.WHITE,false)));}}).start();
    }

    private void uploadStatusMedia(Uri uri){
        try{
            String mime=getContentResolver().getType(uri);
            if(mime==null||(!mime.startsWith("image/")&&!mime.startsWith("video/")))throw new Exception("Choose an image or video.");
            String name="status-"+UUID.randomUUID();long size=-1;
            try(Cursor cur=getContentResolver().query(uri,null,null,null,null)){
                if(cur!=null&&cur.moveToFirst()){
                    int ix=cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(ix>=0)name=cur.getString(ix);
                    int sx=cur.getColumnIndex(android.provider.OpenableColumns.SIZE);if(sx>=0)size=cur.getLong(sx);
                }
            }
            if(size>50L*1024L*1024L)throw new Exception("Status media must be 50 MB or smaller.");
            String safeName=name.replaceAll("[^A-Za-z0-9._-]","_");String path=uid+"/"+System.currentTimeMillis()+"-"+safeName;
            HttpURLConnection upload=(HttpURLConnection)new URL(BASE+"/storage/v1/object/nexora-statuses/"+path).openConnection();
            upload.setRequestMethod("POST");upload.setDoOutput(true);upload.setConnectTimeout(20000);upload.setReadTimeout(120000);
            upload.setRequestProperty("apikey",KEY);upload.setRequestProperty("Authorization","Bearer "+token);
            upload.setRequestProperty("Content-Type",mime);upload.setRequestProperty("x-upsert","false");
            try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=upload.getOutputStream()){
                byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            int code=upload.getResponseCode();String response=read(upload,code);upload.disconnect();
            if(code<200||code>=300)throw new Exception(response);
            JSONObject statusRow=new JSONObject();statusRow.put("user_id",uid);statusRow.put("media_path",path);
            statusRow.put("media_type",mime.startsWith("video/")?"video":"image");
            api("/rest/v1/grimy_statuses","POST",statusRow,"return=minimal");
            runOnUiThread(()->{say("Status media shared for 24 hours.");if(statusListContainer!=null)loadStatuses(statusListContainer);});
        }catch(Exception e){runOnUiThread(()->say("Status upload failed: "+safe(e.getMessage())));}
    }

    private String encodeStoragePath(String path)throws Exception{
        StringBuilder encoded=new StringBuilder();
        for(String part:path.split("/")){
            if(encoded.length()>0)encoded.append("/");
            encoded.append(URLEncoder.encode(part,"UTF-8").replace("+","%20"));
        }
        return encoded.toString();
    }

    private void openStatusMedia(String path,String type){
        try{
            JSONObject options=new JSONObject();options.put("expiresIn",600);
            String encoded=encodeStoragePath(path);
            JSONObject signed=api("/storage/v1/object/sign/nexora-statuses/"+encoded,"POST",options,null);
            String value=signed.optString("signedURL",signed.optString("signedUrl",""));
            if(value.isEmpty())throw new Exception("Could not create a secure media link.");
            String url=value.startsWith("http")?value:BASE+(value.startsWith("/storage/v1/")?value:"/storage/v1"+(value.startsWith("/")?value:"/"+value));
            Intent view=new Intent(Intent.ACTION_VIEW,Uri.parse(url));
            view.setDataAndType(Uri.parse(url),type.equals("video")?"video/*":"image/*");
            view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(view);
        }catch(Exception e){runOnUiThread(()->say("Could not open status media: "+safe(e.getMessage())));}
    }

    private JSONObject socialAction(String action,String id)throws Exception{
        JSONObject payload=new JSONObject();payload.put("action",action);payload.put("id",id);
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+"/functions/v1/grimy-social").openConnection();
        try{
            c.setRequestMethod("POST");c.setConnectTimeout(18000);c.setReadTimeout(30000);c.setDoOutput(true);
            c.setRequestProperty("apikey",KEY);c.setRequestProperty("Authorization","Bearer "+token);
            c.setRequestProperty("Content-Type","application/json");
            try(OutputStream out=c.getOutputStream()){out.write(payload.toString().getBytes("UTF-8"));}
            int code=c.getResponseCode();String raw=read(c,code);
            if(code<200||code>=300)throw new IOException(raw.isEmpty()?"HTTP "+code:raw);
            return raw.isEmpty()?new JSONObject():new JSONObject(raw);
        }finally{c.disconnect();}
    }
    private JSONObject api(String path,String method,JSONObject payload,String prefer)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        try{c.setRequestMethod(method);c.setConnectTimeout(18000);c.setReadTimeout(30000);c.setRequestProperty("apikey",KEY);c.setRequestProperty("Authorization","Bearer "+(token.isEmpty()?KEY:token));c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json");if(prefer!=null)c.setRequestProperty("Prefer",prefer);
            if(payload!=null){c.setDoOutput(true);try(OutputStream out=c.getOutputStream()){out.write(payload.toString().getBytes("UTF-8"));}}
            int code=c.getResponseCode();String raw=read(c,code);if(code<200||code>=300)throw new IOException(raw.isEmpty()?"HTTP "+code:raw);
            if(raw.isEmpty())return new JSONObject();return new JSONObject(raw.startsWith("[")?"{}":raw);
        }finally{c.disconnect();}
    }
    private JSONArray apiArray(String path,JSONObject payload)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        try{c.setRequestMethod(payload==null?"GET":"POST");c.setConnectTimeout(18000);c.setReadTimeout(30000);c.setRequestProperty("apikey",KEY);c.setRequestProperty("Authorization","Bearer "+(token.isEmpty()?KEY:token));c.setRequestProperty("Content-Type","application/json");if(payload!=null){if(path.startsWith("/rest/v1/"))c.setRequestProperty("Prefer","return=representation");c.setDoOutput(true);try(OutputStream o=c.getOutputStream()){o.write(payload.toString().getBytes("UTF-8"));}}
            int code=c.getResponseCode();String raw=read(c,code);if(code<200||code>=300)throw new IOException(raw.isEmpty()?"HTTP "+code:raw);return new JSONArray(raw);
        }finally{c.disconnect();}
    }
    private String read(HttpURLConnection c,int code)throws Exception{InputStream in=code>=400?c.getErrorStream():c.getInputStream();if(in==null)return "";ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream x=in){byte[] a=new byte[4096];int n;while((n=x.read(a))!=-1)b.write(a,0,n);}return b.toString("UTF-8");}

    private void shell(String title,String subtitle){
        if(chatPoll!=null){chatHandler.removeCallbacks(chatPoll);chatPoll=null;}
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(20),dp(18),dp(16));root.setBackgroundColor(BG);setContentView(root);
        TextView back=label("‹  NEXORA",14,GOLD,true);root.addView(back,lp(-1,42,0,4));back.setOnClickListener(v->dashboard());
        root.addView(label(title,22,Color.WHITE,true));root.addView(label(subtitle,12,MUTED,false),lp(-1,-2,5,14));
        ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void addTile(String title,String description,Runnable action){LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(15),dp(13),dp(15),dp(13));tile.setBackground(panel());tile.addView(label(title,15,GOLD,true));tile.addView(label(description,12,MUTED,false),lp(-1,-2,4,0));body.addView(tile,lp(-1,-2,0,10));tile.setOnClickListener(v->action.run());}
    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(Color.WHITE);e.setHintTextColor(0xFF8E899B);e.setHint(hint);e.setTextSize(14);e.setPadding(dp(13),0,dp(13),0);e.setBackground(panel());return e;}
    private TextView button(String s){TextView t=label(s,14,0xFF1A1208,true);t.setGravity(Gravity.CENTER);t.setBackground(round(0xFFE2BD61));t.setClickable(true);return t;}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private GradientDrawable round(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(15));return d;}
    private GradientDrawable panel(){return panel(PANEL,0xFF45404F,14);}
    private GradientDrawable panel(int color,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private LinearLayout.LayoutParams lp(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private void say(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private String utcNow(){java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSSZ",Locale.US);f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));return f.format(new java.util.Date());}
    private String safe(String s){return s==null?"Unknown error":s;}
    private void busy(boolean b,String message){if(status!=null)status.setText(message);}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==REQUEST_AUDIO){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)musicPage();else say("Audio permission is required to scan local music.");}}
    @Override protected void onPause(){super.onPause();if(chatPoll!=null)chatHandler.removeCallbacks(chatPoll);}
    @Override protected void onResume(){super.onResume();if(chatPoll!=null)chatHandler.postDelayed(chatPoll,10000);}
    @Override protected void onDestroy(){chatHandler.removeCallbacksAndMessages(null);if(player!=null){player.release();player=null;}super.onDestroy();}
}
