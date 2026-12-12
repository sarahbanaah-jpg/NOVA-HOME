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
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public final class NotificationAdminActivity extends Activity {
    private static final int BG=0xFF080812, GOLD=0xFFE8C56A, MUTED=0xFFB9B4C4;
    private LinearLayout list;
    private EditText title, body, recipients;
    private Spinner audience;
    private TextView status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!SupabaseAuth.isAdmin(this)) {
            new AlertDialog.Builder(this).setTitle("Access restricted")
                    .setMessage("This dashboard is restricted to the registered NEXORA administrator.")
                    .setPositiveButton("OK",(d,w)->finish()).show();
            return;
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(1); root.setPadding(dp(18),dp(24),dp(18),dp(24)); root.setBackgroundColor(BG);
        scroll.addView(root); setContentView(scroll);
        root.addView(label("NEXORA · NOTIFICATION ADMIN",22,GOLD,true));
        root.addView(label("Announcements are authenticated and delivered through the NEXORA Supabase backend.",13,MUTED,false),lp(-1,-2,0,8));
        title=field("Notification title");
        body=field("Message (max 500 characters)"); body.setMinLines(3); body.setGravity(Gravity.TOP);
        root.addView(title,lp(-1,54,0,18)); root.addView(body,lp(-1,110,0,10));
        audience=new Spinner(this);
        audience.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
                new String[]{"All registered devices","Selected user IDs"}));
        root.addView(audience,lp(-1,52,0,10));
        recipients=field("User IDs separated by commas");
        root.addView(recipients,lp(-1,54,0,8));
        recipients.setVisibility(android.view.View.GONE);
        audience.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,android.view.View v,int pos,long id){recipients.setVisibility(pos==1?android.view.View.VISIBLE:android.view.View.GONE);}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });
        TextView send=button("SEND PUSH NOTIFICATION"); root.addView(send,lp(-1,54,0,14));
        status=label("",13,MUTED,false); root.addView(status,lp(-1,-2,0,8));
        root.addView(label("NOTIFICATION HISTORY",16,GOLD,true),lp(-1,-2,0,24));
        list=new LinearLayout(this); list.setOrientation(1); root.addView(list,lp(-1,-2,0,8));
        send.setOnClickListener(v->sendAnnouncement()); loadHistory();
    }

    private void sendAnnouncement() {
        String t=title.getText().toString().trim(), b=body.getText().toString().trim();
        if(t.length()<3||t.length()>80||b.isEmpty()||b.length()>500){
            status.setText("Title must be 3–80 characters and message 1–500 characters."); return;
        }
        JSONObject data=new JSONObject();
        try {
            data.put("action","send"); data.put("title",t); data.put("body",b);
            data.put("target",audience.getSelectedItemPosition()==0?"all":"selected");
            if(audience.getSelectedItemPosition()==1){
                JSONArray ids=new JSONArray();
                for(String id:recipients.getText().toString().split(",")){String value=id.trim();if(!value.isEmpty())ids.put(value);}
                if(ids.length()==0||ids.length()>500){status.setText("Enter 1–500 user IDs.");return;}
                data.put("user_ids",ids);
            }
        } catch(Exception e){status.setText("Could not prepare notification.");return;}
        status.setText("Sending securely through Supabase…");
        runFunction(data,(result,error)->{
            if(error!=null){status.setText("Send failed: "+error);return;}
            status.setText(result.optString("message",
                    "Announcement saved · sent "+result.optInt("sent")+" · failed "+result.optInt("failed")));
            loadHistory();
        });
    }

    private void loadHistory() {
        list.removeAllViews();
        JSONObject data=new JSONObject();
        try{data.put("action","list");}catch(Exception ignored){}
        runFunction(data,(result,error)->{
            if(error!=null){list.addView(label("History unavailable: "+error,12,MUTED,false));return;}
            JSONArray rows=result.optJSONArray("announcements");
            if(rows==null||rows.length()==0){list.addView(label("No announcements yet.",13,MUTED,false));return;}
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.optJSONObject(i); if(row==null)continue;
                String heading=row.optString("title","Announcement");
                String message=row.optString("message","");
                String created=row.optString("created_at","");
                list.addView(label(heading+"\n"+message+"\n"+created,13,Color.WHITE,false),lp(-1,-2,0,12));
            }
        });
    }

    private interface ResultCallback { void complete(JSONObject result,String error); }
    private void runFunction(JSONObject payload,ResultCallback callback) {
        new Thread(()->{
            JSONObject result=null; String error=null;
            HttpURLConnection c=null;
            try {
                String access=SupabaseAuth.getAccessToken(this);
                if(access==null)throw new IllegalStateException("Your session expired. Sign in again.");
                c=(HttpURLConnection)new URL(SupabaseAuth.PROJECT_URL+"/functions/v1/nexora-admin").openConnection();
                c.setRequestMethod("POST"); c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setDoOutput(true);
                c.setRequestProperty("apikey",SupabaseAuth.PUBLISHABLE_KEY);
                c.setRequestProperty("Authorization","Bearer "+access);
                c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                try(OutputStream out=c.getOutputStream()){out.write(payload.toString().getBytes(StandardCharsets.UTF_8));}
                int code=c.getResponseCode();
                InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                if(in!=null){byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1)bytes.write(buffer,0,n);in.close();}
                String raw=bytes.toString("UTF-8");
                result=raw.isEmpty()?new JSONObject():new JSONObject(raw);
                if(code<200||code>=300)error=result.optString("error","Request failed (HTTP "+code+").");
            } catch(Exception e){error=e.getMessage()==null?"Could not connect to Supabase.":e.getMessage();}
            finally{if(c!=null)c.disconnect();}
            JSONObject value=result; String problem=error;
            runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())callback.complete(value,problem);});
        },"nexora-admin-api").start();
    }

    private EditText field(String hint){
        EditText e=new EditText(this);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(MUTED);
        e.setPadding(dp(14),dp(10),dp(14),dp(10));GradientDrawable d=new GradientDrawable();
        d.setColor(0xFF191925);d.setCornerRadius(dp(14));d.setStroke(dp(1),0xFF6D5A31);e.setBackground(d);return e;
    }
    private TextView button(String s){TextView v=label(s,14,0xFF1A1208,true);v.setGravity(Gravity.CENTER);
        GradientDrawable d=new GradientDrawable();d.setColor(GOLD);d.setCornerRadius(dp(14));v.setBackground(d);v.setClickable(true);return v;}
    private TextView label(String s,float z,int c,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(z);v.setTextColor(c);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    private LinearLayout.LayoutParams lp(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
