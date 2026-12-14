package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;
import java.io.File;

/** GRIMY feature hub: device dashboard, connectivity, storage, privacy and appearance shortcuts. */
public final class GrimyFeaturesActivity extends Activity {
    private static final int BG=0xFF080812, GOLD=0xFFE8C56A;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(34),dp(18),dp(24));root.setBackgroundColor(BG);setContentView(root);
        TextView title=label("GRIMY CONTROL CENTER",22,GOLD,true);root.addView(title);
        TextView sub=label("Your device, connected and organized.",13,0xFFB9B4C4,false);root.addView(sub,lp(-1,-2,6,20));
        addCard(root,"DEVICE DASHBOARD",dashboard(),"Battery, storage and Android diagnostics.");
        addCard(root,"NETWORK CENTER",networkSummary(),"Connection details and Android network settings.");
        addCard(root,"SMART FILE MANAGER","Browse and select files, including SD-card locations.","Use Android's secure document picker.");
        addCard(root,"APP LOCK","Use your phone's screen lock to protect GRIMY.","Requires a PIN, pattern or password configured on this device.");
        addCard(root,"PERSONALIZATION","Choose a GRIMY accent and display preferences.","Appearance settings are stored on this device.");
        addCard(root,"GRIMY SHARE","Send files nearby or to people far away.","Private cloud share codes; up to 50 MB per file.");
    }
    private void addCard(LinearLayout root,String title,String action,String desc){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(16),dp(14),dp(16),dp(14));
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xFF171725);bg.setCornerRadius(dp(18));bg.setStroke(dp(1),0x665B5137);card.setBackground(bg);
        card.addView(label(title,15,GOLD,true));card.addView(label(desc,12,0xFFB7B2C0,false),lp(-1,-2,4,0));
        root.addView(card,lp(-1,-2,0,12));card.setClickable(true);card.setOnClickListener(v->open(title));
    }
    private void open(String title){
        if(title.equals("GRIMY SHARE")){startActivity(new Intent(this,GrimyShareActivity.class));return;}
        if(title.equals("SMART FILE MANAGER")){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivity(i);return;}
        if(title.equals("NETWORK CENTER")){new AlertDialog.Builder(this).setTitle(title).setMessage(networkSummary()).setPositiveButton("NETWORK SETTINGS",(d,w)->startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS))).setNegativeButton("CLOSE",null).show();return;}
        if(title.equals("DEVICE DASHBOARD")){new AlertDialog.Builder(this).setTitle(title).setMessage(dashboard()).setPositiveButton("OK",null).show();return;}
        if(title.equals("APP LOCK")){android.app.KeyguardManager km=(android.app.KeyguardManager)getSystemService(Context.KEYGUARD_SERVICE);if(km!=null&&km.isDeviceSecure()){new AlertDialog.Builder(this).setTitle("App Lock").setMessage("Your phone already has a secure screen lock. GRIMY's in-app lock integration will be enabled in the next security pass; this shortcut does not yet lock individual screens.").setPositiveButton("SCREEN LOCK SETTINGS",(d,w)->startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS))).setNegativeButton("CLOSE",null).show();}else new AlertDialog.Builder(this).setTitle("Set up device security").setMessage("Set a PIN, pattern or password in Android Settings before enabling app protection.").setPositiveButton("OPEN SETTINGS",(d,w)->startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS))).setNegativeButton("CLOSE",null).show();return;}
        if(title.equals("PERSONALIZATION")){String[] opts={"Gold (default)","AMOLED black","Violet accent"};new AlertDialog.Builder(this).setTitle("Personalization").setItems(opts,(d,w)->{getSharedPreferences("grimy_appearance",0).edit().putInt("accent_choice",w).apply();Toast.makeText(this,"Appearance preference saved.",Toast.LENGTH_SHORT).show();}).show();}
    }
    private String dashboard(){
        BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);int level=bm==null?-1:bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        StatFs fs=new StatFs(Environment.getDataDirectory().getAbsolutePath());long free=fs.getAvailableBytes()/1073741824L,total=fs.getTotalBytes()/1073741824L;
        return "Battery: "+(level<0?"Unavailable":level+"%")+"\nInternal storage free: "+free+" GB of "+total+" GB\nAndroid: "+android.os.Build.VERSION.RELEASE+" (API "+android.os.Build.VERSION.SDK_INT+")\nDevice: "+android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL;
    }
    private String networkSummary(){
        ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);Network n=cm==null?null:cm.getActiveNetwork();NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
        if(c==null)return "No active network connection detected.";
        String type=c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobile data":c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":"Other";
        return "Connected through: "+type+"\nInternet validated: "+(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?"Yes":"Not confirmed");
    }
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,1);return t;}
    private LinearLayout.LayoutParams lp(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
}
