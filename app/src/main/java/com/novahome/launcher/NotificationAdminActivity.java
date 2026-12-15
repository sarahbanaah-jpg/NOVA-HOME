package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Notification console protected by the same verified Supabase administrator session as NEXORA sign-in. */
public final class NotificationAdminActivity extends Activity {
    private static final String ADMIN = "leonelsquare7@gmail.com";
    private static final String API_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final String SEND_URL = "https://us-central1-nova-6744d.cloudfunctions.net/sendAdminAnnouncementSupabase";
    private static final String HISTORY_URL = "https://us-central1-nova-6744d.cloudfunctions.net/getAdminNotificationsSupabase";
    private static final int BG=0xFF080812, GOLD=0xFFE8C56A, MUTED=0xFFB9B4C4;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private LinearLayout list;
    private EditText title, body, recipients;
    private Spinner audience;
    private TextView status, send;
    private String accessToken;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        android.content.SharedPreferences prefs=getSharedPreferences("grimy_suite",MODE_PRIVATE);
        accessToken=prefs.getString("access_token","");
        String email=prefs.getString("email","");
        if(accessToken.isEmpty() || !ADMIN.equalsIgnoreCase(email)) {
            new AlertDialog.Builder(this).setTitle("Access restricted")
                .setMessage("Sign in with the verified NEXORA administrator account to open this dashboard.")
                .setPositiveButton("OK",(d,w)->finish()).show();
            return;
        }
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1);
        root.setPadding(dp(18),dp(24),dp(18),dp(24)); root.setBackgroundColor(BG);
        scroll.addView(root); setContentView(scroll);
        root.addView(label("NEXORA · NOTIFICATION ADMIN",22,GOLD,true));
        root.addView(label("Send announcements to all devices or selected user IDs. Every request is checked against the verified Supabase administrator session.",13,MUTED,false),lp(-1,-2,0,8));
        title=field("Notification title"); body=field("Message (max 500 characters)");
        body.setMinLines(3); body.setGravity(Gravity.TOP);
        root.addView(title,lp(-1,54,0,18)); root.addView(body,lp(-1,110,0,10));
        audience=new Spinner(this);
        audience.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"All registered devices","Selected user IDs"}));
        root.addView(audience,lp(-1,52,0,10));
        recipients=field("User IDs separated by commas"); root.addView(recipients,lp(-1,54,0,8));
        audience.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,android.view.View v,int pos,long id){recipients.setVisibility(pos==1?android.view.View.VISIBLE:android.view.View.GONE);}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });
        send=button("SEND PUSH NOTIFICATION"); root.addView(send,lp(-1,54,0,14));
        status=label("",13,MUTED,false); root.addView(status,lp(-1,-2,0,8));
        root.addView(label("NOTIFICATION HISTORY",16,GOLD,true),lp(-1,-2,0,24));
        list=new LinearLayout(this); list.setOrientation(1); root.addView(list,lp(-1,-2,0,8));
        send.setOnClickListener(v->sendAnnouncement()); loadHistory();
    }

    private void sendAnnouncement() {
        String t=title.getText().toString().trim(), b=body.getText().toString().trim();
        if(t.length()<3||t.length()>80||b.isEmpty()||b.length()>500){status.setText("Title must be 3–80 characters and message 1–500 characters.");return;}
        JSONObject data=new JSONObject();
        try {
            data.put("title",t); data.put("body",b);
            data.put("target",audience.getSelectedItemPosition()==0?"all":"selected");
            if(audience.getSelectedItemPosition()==1){
                JSONArray ids=new JSONArray();
                for(String id:recipients.getText().toString().split(",")){String value=id.trim();if(!value.isEmpty())ids.put(value);}
                if(ids.length()==0||ids.length()>500){status.setText("Enter 1–500 user IDs.");return;}
                data.put("userIds",ids);
            }
        } catch(Exception e){status.setText("Could not prepare notification.");return;}
        setBusy(true,"Sending securely…");
        io.execute(()->{
            try {
                JSONObject result=request(SEND_URL,"POST",data);
                runOnUiThread(()->{setBusy(false,"Sent: "+result.optInt("sent")+" · Failed: "+result.optInt("failed"));loadHistory();});
            } catch(Exception e){runOnUiThread(()->setBusy(false,e.getMessage()));}
        });
    }

    private void loadHistory() {
        if(list==null)return;
        list.removeAllViews();
        io.execute(()->{
            try {
                JSONObject result=request(HISTORY_URL,"GET",null);
                JSONArray rows=result.optJSONArray("notifications");
                runOnUiThread(()->{
                    if(rows==null||rows.length()==0){list.addView(label("No notifications sent yet.",13,MUTED,false));return;}
                    for(int i=0;i<rows.length();i++) {
                        JSONObject row=rows.optJSONObject(i); if(row==null)continue;
                        String text=row.optString("title","Announcement")+"\n"+row.optString("body","")
                            +"\nSent: "+row.optInt("sent")+" · Failed: "+row.optInt("failed");
                        list.addView(label(text,13,Color.WHITE,false),lp(-1,-2,0,12));
                    }
                });
            } catch(Exception e){runOnUiThread(()->list.addView(label("History unavailable: "+e.getMessage(),12,MUTED,false)));}
        });
    }

    private JSONObject request(String endpoint,String method,JSONObject payload)throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();
        try {
            c.setRequestMethod(method); c.setConnectTimeout(20000); c.setReadTimeout(60000);
            c.setRequestProperty("apikey",API_KEY);
            c.setRequestProperty("Authorization","Bearer "+accessToken);
            c.setRequestProperty("Accept","application/json");
            if(payload!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=c.getOutputStream()){out.write(payload.toString().getBytes("UTF-8"));}}
            int code=c.getResponseCode(); InputStream in=code>=400?c.getErrorStream():c.getInputStream();
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            if(in!=null)try(InputStream stream=in){byte[] buffer=new byte[4096];int n;while((n=stream.read(buffer))!=-1)bytes.write(buffer,0,n);}
            String raw=bytes.toString("UTF-8"); JSONObject json=raw.isEmpty()?new JSONObject():new JSONObject(raw);
            if(code<200||code>=300)throw new IOException(json.optString("error","Request failed ("+code+")"));
            return json;
        } finally {c.disconnect();}
    }

    private void setBusy(boolean busy,String message){status.setText(message==null?"":message);send.setEnabled(!busy);send.setAlpha(busy?.55f:1f);}
    private EditText field(String hint){EditText e=new EditText(this);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(MUTED);e.setPadding(dp(14),dp(10),dp(14),dp(10));GradientDrawable d=new GradientDrawable();d.setColor(0xFF191925);d.setCornerRadius(dp(14));d.setStroke(dp(1),0xFF6D5A31);e.setBackground(d);return e;}
    private TextView button(String s){TextView v=label(s,14,0xFF1A1208,true);v.setGravity(Gravity.CENTER);GradientDrawable d=new GradientDrawable();d.setColor(GOLD);d.setCornerRadius(dp(14));v.setBackground(d);return v;}
    private TextView label(String s,float z,int c,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(z);v.setTextColor(c);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    private LinearLayout.LayoutParams lp(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}
