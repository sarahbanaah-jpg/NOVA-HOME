package com.novahome.launcher;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;
import java.util.*;

public class OrbitStudioActivity extends Activity {
    private static final String PREF="orbit_studio";
    private LinearLayout list;
    private final int BG=0xFF050711, CYAN=0xFF5CE1FF, PURPLE=0xFF9B78FF;
    private static final String[][] FEATURES={
      {"MEMORY VAULT","Save and manage facts Orbit may use in future conversations."},
      {"AGENT MODE","Turn a goal into an ordered plan; review steps before taking action."},
      {"VOICE LAB","Choose speech output, hands-free listening and voice speed."},
      {"APP DEVELOPMENT STUDIO","Use Orbit to plan app features, inspect code and prepare changes."},
      {"VISION & DOCUMENTS","Share an image or document with an assistant that supports the format."},
      {"SMART ROUTINES","Create alarms and timers using Android's supported clock interface."},
      {"MODEL ROUTER","Groq is the active provider. Other providers require secure server configuration."},
      {"KNOWLEDGE CENTRE","Keep searchable notes and project information on this device."},
      {"DEVICE INTELLIGENCE","Review battery, storage and network settings on this phone."},
      {"SECURITY & AUDIT","Review Orbit permissions and clear locally stored Orbit data."},
      {"LIVE CONTEXT","Explicitly share readable screen content with Orbit when accessibility is enabled."},
      {"PREDICTIVE ASSISTANT","Explore suggested next steps; suggestions never execute silently."},
      {"OFFLINE MINI-BRAIN","Use built-in help and local phone commands without an AI connection."},
      {"SPECIALIST MODES","Prepare focused prompts for research, coding, study and writing."},
      {"WEB RESEARCH","Open a web search for a question; live browsing is not performed by Orbit itself."},
      {"DOCUMENT SUMMARIZER","Choose a document to share with an assistant or compatible app."},
      {"TRANSLATION","Translate text through Orbit using the shared AI service."},
      {"STUDY MODE","Ask Orbit to explain, quiz and review a topic."},
      {"WRITING STUDIO","Draft, rewrite and polish messages and documents with Orbit."},
      {"CODE ASSISTANT","Ask Orbit to explain errors, review snippets and suggest code changes."},
      {"CLIPBOARD ASSISTANT","Read or save clipboard text using explicit user action."},
      {"QUICK ACTIONS","Open common Android settings and phone tools."},
      {"PRIVACY CONTROLS","Manage saved memories and inspect the permissions Orbit relies on."}
    };
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
      ScrollView sc=new ScrollView(this); LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(24),dp(16),dp(20));root.setBackgroundColor(BG);sc.addView(root);setContentView(sc);
      TextView back=txt("←  BACK",14,CYAN,true);root.addView(back);back.setOnClickListener(v->finish());
      root.addView(txt("ORBIT INTELLIGENCE STUDIO",21,Color.WHITE,true));root.addView(txt("23 capabilities · Groq shared backend · on-device controls",12,0xFF9BAAC2,false));
      list=new LinearLayout(this);list.setOrientation(1);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(14);root.addView(list,lp);
      for(int i=0;i<FEATURES.length;i++){final int n=i;LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(14),dp(12),dp(14),dp(12));GradientDrawable bg=new GradientDrawable();bg.setColor(0xFF101626);bg.setCornerRadius(dp(16));bg.setStroke(dp(1),0x665CE1FF);card.setBackground(bg);
        TextView title=txt(String.format(Locale.US,"%02d  %s",i+1,FEATURES[i][0]),14,CYAN,true);card.addView(title);TextView desc=txt(FEATURES[i][1],12,0xFFD3DCEC,false);LinearLayout.LayoutParams d=new LinearLayout.LayoutParams(-1,-2);d.topMargin=dp(5);card.addView(desc,d);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(9);list.addView(card,cp);card.setOnClickListener(v->openFeature(n));}
    }
    private void openFeature(int n){
      switch(n){
        case 0: memoryDialog();break;
        case 1: prompt("Act as my task agent. Break this goal into clear steps, identify risks and ask for approval before consequential actions.");break;
        case 2: voiceDialog();break;
        case 3: prompt("Open App Development Studio mode. Help me plan and review an Android app change without claiming to publish it.");break;
        case 4: chooseDocument();break;
        case 5: routineDialog();break;
        case 6: new AlertDialog.Builder(this).setTitle("Model router").setMessage("Active provider: Groq via the shared GRIMI Edge Function. Additional providers are not enabled until their credentials and routing are configured securely on the server.").setPositiveButton("OK",null).show();break;
        case 7: memoryDialog();break;
        case 8: deviceDialog();break;
        case 9: securityDialog();break;
        case 10: new AlertDialog.Builder(this).setTitle("Live context").setMessage("Use Orbit → SETUP → Accessibility. When enabled, Orbit can read supported on-screen text. You choose when to ask it to read or share context.").setPositiveButton("Accessibility", (d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Cancel",null).show();break;
        case 11: prompt("Based only on what I tell you, suggest useful next steps. Do not execute anything without my approval.");break;
        case 12: new AlertDialog.Builder(this).setTitle("Offline mini-brain").setMessage("Available locally: battery status, time, volume, flashlight, brightness, media controls, alarms, timers, app launching, clipboard, Home, Back and accessibility actions. AI answers require internet.").setPositiveButton("OK",null).show();break;
        case 13: specialistDialog();break;
        case 14: searchDialog();break;
        case 15: chooseDocument();break;
        case 16: prompt("Translate the following text. Detect its language, preserve meaning and explain ambiguous phrases: ");break;
        case 17: prompt("Enter Study Mode. Teach me step by step, then quiz me and explain my mistakes.");break;
        case 18: prompt("Open Writing Studio. Help me draft, rewrite or polish a piece of writing.");break;
        case 19: prompt("Open Code Assistant. Help me review code, diagnose errors and propose safe changes.");break;
        case 20: new AlertDialog.Builder(this).setTitle("Clipboard").setMessage("Open Orbit and ask: read clipboard, or copy followed by the text you want saved. Clipboard access is only used when you request it.").setPositiveButton("Open Orbit",(d,w)->startActivity(new Intent(this,OrbitActivity.class))).setNegativeButton("Cancel",null).show();break;
        case 21: quickActions();break;
        case 22: securityDialog();break;
      }
    }
    private void memoryDialog(){String saved=getSharedPreferences(PREF,0).getString("memories","");EditText e=new EditText(this);e.setText(saved);e.setHint("Add or edit your private on-device notes");e.setMinLines(4);new AlertDialog.Builder(this).setTitle("Memory Vault · on this phone").setView(e).setPositiveButton("Save",(d,w)->getSharedPreferences(PREF,0).edit().putString("memories",e.getText().toString()).apply()).setNeutralButton("Delete all",(d,w)->getSharedPreferences(PREF,0).edit().remove("memories").apply()).setNegativeButton("Cancel",null).show();}
    private void voiceDialog(){boolean voice=getSharedPreferences("orbit_prefs",0).getBoolean("orbit_voice_out",true);boolean hands=getSharedPreferences("orbit_prefs",0).getBoolean("orbit_hands_free",false);CheckBox a=new CheckBox(this);a.setText("Speak replies aloud");a.setTextColor(Color.WHITE);a.setChecked(voice);CheckBox b=new CheckBox(this);b.setText("Hands-free listen after replies");b.setTextColor(Color.WHITE);b.setChecked(hands);LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.addView(a);box.addView(b);new AlertDialog.Builder(this).setTitle("Voice Lab").setView(box).setPositiveButton("Save",(d,w)->getSharedPreferences("orbit_prefs",0).edit().putBoolean("orbit_voice_out",a.isChecked()).putBoolean("orbit_hands_free",b.isChecked()).apply()).setNegativeButton("Cancel",null).show();}
    private void routineDialog(){EditText h=new EditText(this);h.setHint("Hour (0–23)");h.setInputType(2);EditText m=new EditText(this);m.setHint("Minute (0–59)");m.setInputType(2);LinearLayout box=new LinearLayout(this);box.addView(h,new LinearLayout.LayoutParams(0,-2,1));box.addView(m,new LinearLayout.LayoutParams(0,-2,1));new AlertDialog.Builder(this).setTitle("Create alarm routine").setView(box).setPositiveButton("Open Clock",(d,w)->{try{int hour=Integer.parseInt(h.getText().toString()),min=Integer.parseInt(m.getText().toString());if(hour<0||hour>23||min<0||min>59)throw new Exception();startActivity(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,hour).putExtra(AlarmClock.EXTRA_MINUTES,min).putExtra(AlarmClock.EXTRA_SKIP_UI,false));}catch(Exception ex){Toast.makeText(this,"Enter a valid hour and minute.",0).show();}}).setNegativeButton("Cancel",null).show();}
    private void deviceDialog(){android.os.BatteryManager bm=(android.os.BatteryManager)getSystemService(BATTERY_SERVICE);int p=bm==null?-1:bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);String msg="Battery: "+(p<0?"Unavailable":p+"%")+".\nStorage and network diagnostics can be reviewed in Android Settings.";new AlertDialog.Builder(this).setTitle("Device Intelligence").setMessage(msg).setPositiveButton("Battery settings",(d,w)->startActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))).setNegativeButton("Storage",(d,w)->startActivity(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))).show();}
    private void securityDialog(){String msg="Orbit stores its optional Memory Vault locally in app preferences. Groq credentials remain on the Supabase server.\n\nReview microphone, accessibility and overlay permissions in Android Settings. Clear the Memory Vault from its own screen.";new AlertDialog.Builder(this).setTitle("Security & Privacy Audit").setMessage(msg).setPositiveButton("App permissions",(d,w)->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).setNeutralButton("Clear memory",(d,w)->getSharedPreferences(PREF,0).edit().remove("memories").apply()).setNegativeButton("Close",null).show();}
    private void specialistDialog(){String[] modes={"Research","Coding","Study","Writing","Planning"};new AlertDialog.Builder(this).setTitle("Choose specialist mode").setItems(modes,(d,w)->{String[] p={"Research this topic carefully and separate verified facts from uncertainty: ","Review this code and identify bugs and safer alternatives: ","Teach me this topic with examples and a short quiz: ","Help me write a clear, polished draft about: ","Plan this goal into practical steps and ask before important actions: "};prompt(p[w]);}).show();}
    private void searchDialog(){EditText e=new EditText(this);e.setHint("Search the web");new AlertDialog.Builder(this).setTitle("Web Research").setView(e).setPositiveButton("Search",(d,w)->{String q=e.getText().toString().trim();if(!q.isEmpty())startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/search?q="+Uri.encode(q))));}).setNegativeButton("Cancel",null).show();}
    private void chooseDocument(){try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,82);}catch(Exception e){Toast.makeText(this,"No document picker is available.",0).show();}}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==82&&c==RESULT_OK&&d!=null&&d.getData()!=null){Intent share=new Intent(Intent.ACTION_SEND);share.setType(getContentResolver().getType(d.getData())==null?"*/*":getContentResolver().getType(d.getData()));share.putExtra(Intent.EXTRA_STREAM,d.getData());share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(share,"Share document with"));}}
    private void quickActions(){String[] a={"Wi-Fi settings","Bluetooth settings","Display settings","Sound settings","Accessibility","App permissions"};new AlertDialog.Builder(this).setTitle("Quick Actions").setItems(a,(d,w)->{Intent i;switch(w){case 0:i=new Intent(Settings.ACTION_WIFI_SETTINGS);break;case 1:i=new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);break;case 2:i=new Intent(Settings.ACTION_DISPLAY_SETTINGS);break;case 3:i=new Intent(Settings.ACTION_SOUND_SETTINGS);break;case 4:i=new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);break;default:i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()));}startActivity(i);}).show();}
    private void prompt(String p){new AlertDialog.Builder(this).setTitle("Open Orbit").setMessage(p+"\n\nContinue in Orbit and paste this instruction into the chat.").setPositiveButton("Open Orbit",(d,w)->startActivity(new Intent(this,OrbitActivity.class))).setNegativeButton("Later",null).show();}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}