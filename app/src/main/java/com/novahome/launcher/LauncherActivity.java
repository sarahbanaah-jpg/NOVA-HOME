package com.novahome.launcher;

import android.app.*;
import android.media.MediaPlayer;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.StatFs;
import java.io.File;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.content.ContentUris;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import java.text.DecimalFormat;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

public class LauncherActivity extends Activity {
    private boolean shuffleMusic = false;
    private boolean repeatMusic = false;
    private static final int PICK_STORAGE=41;
    private static final int BG=0xFF07070D, SURFACE=0xFF151321, VIOLET=0xFF9B78FF, MUTED=0xFFAAA5BD;
    private static final String PREFS="nova_files", TREE="tree_uri";
    private Uri treeUri, currentUri;
    private String currentName="Storage";
    private LinearLayout root, list, content, browserTools, homePanel, dock, playerBar;
    private MediaPlayer mediaPlayer;
    private TextView playerTitle, playerToggle;
    private String activePage="Home", categoryFilter="";
    private EditText search;
    private TextView pathText, storageText, emptyText;
    private final ArrayList<Entry> entries=new ArrayList<>();
    private UpdateManager updateManager;
    private WebView movieWebView;
    private ProgressBar movieProgress;
    private View movieCustomView;
    private WebChromeClient.CustomViewCallback movieCustomViewCallback;
    private LinearLayout modeChooser;
    private TextView pageTitle;
    private boolean aiAccessGranted=false;
    private static final int REQ_WEB_MEDIA=94, REQ_WEB_LOCATION=95, REQ_WEB_FILE=96;
    private static class PendingWebMediaRequest {
        final PermissionRequest request;
        final String origin;
        final String[] resources;
        PendingWebMediaRequest(PermissionRequest request,String origin,String[] resources){
            this.request=request;this.origin=origin;this.resources=resources;
        }
    }
    private final ArrayList<PendingWebMediaRequest> pendingWebMediaRequests=new ArrayList<>();
    private boolean webMediaPermissionDialogPending=false;
    private final java.util.HashSet<String> webMediaPermissionsAsked=new java.util.HashSet<>();
    private GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;
    private ValueCallback<Uri[]> pendingFileChooser;
    private String currentBrowserUrl="";
    private static final String ENTERTAINMENT_PREFS="grimy_entertainment";
    private boolean dataSaverEnabled=false;
    private int orientationBeforeMovieFullscreen=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private static final String AI_ACCESS_KEY="2120212";
    private static final String AI_SITE_URL="https://www.nuancelabs.ai/";
    private static final String AI_WHATSAPP_URL="https://wa.me/254702678294?text=Hello%2C%20I%20would%20like%20to%20request%20the%20GRIMY%20MOVIES%20AI%20access%20key.";
    private BetaAccessManager betaAccess;
    private boolean shellInitialized=false;
    private static class Entry {
        Uri uri; String name,mime; boolean directory; long size;
        Entry(Uri u,String n,String m,boolean d,long s){uri=u;name=n;mime=m;directory=d;size=s;}
    }

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        initializeMainApp();
    }
    private void handleAccessResult(JSONObject result){
        if(isFinishing())return;
        if(result.optBoolean("allowed",false)){initializeMainApp();return;}
        String message=result.optString("error","");
        if(!message.isEmpty()&&message.toLowerCase(Locale.ROOT).contains("session"))betaAccess.signOut();
        showAccessGate(message.isEmpty()?accessMessage(result.optString("status","not_requested")):message);
    }
    private String accessMessage(String status){
        if("pending".equals(status))return "Your beta request is waiting for developer approval.";
        if("rejected".equals(status))return "Your beta request was not approved. You may submit another request.";
        if("revoked".equals(status))return "Your beta licence has been revoked. Contact the developer.";
        if("expired".equals(status))return "Your beta licence has expired. Request access again.";
        if("device_limit".equals(status))return "Your approved device limit has been reached. Contact the developer.";
        return "Sign in or create an account to request GRIMY MOVIES beta access.";
    }
    private void initializeMainApp(){
        if(shellInitialized)return;shellInitialized=true;
        UpdateWorkScheduler.schedule(getApplicationContext());
        DeviceCommunityActivity.registerIfDue(getApplicationContext());
        String saved=getSharedPreferences(PREFS,0).getString(TREE,null);
        if(saved!=null){treeUri=Uri.parse(saved);currentUri=DocumentsContract.buildDocumentUriUsingTree(treeUri,rootDocumentId(treeUri));}
        dataSaverEnabled=getSharedPreferences(ENTERTAINMENT_PREFS,0).getBoolean("data_saver",false);
        buildMovieShell();
        updateManager=new UpdateManager(this,new UpdateManager.Listener(){
            public void onMessage(String message){toast(message);}
            public void onUpdateAvailable(String version,String notes,Runnable download){}
            public void onDownloadProgress(int percent,long downloaded,long total){}
            public void onDownloadComplete(){}
        });
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},92);
        showModeChooser();
        updateManager.showWhatsNewIfNeeded();
        new Handler(Looper.getMainLooper()).postDelayed(()->updateManager.check(false),1800);
    }

    // TEMPORARY STUB: full LauncherActivity body is being restored in next commit.
    // Keep app launchable while full source is re-uploaded.
    private void buildMovieShell(){
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(24),dp(48),dp(24),dp(24));
        TextView t=new TextView(this);
        t.setText("GRIMY MOVIES");
        t.setTextColor(Color.WHITE);
        t.setTextSize(22);
        t.setTypeface(null,Typeface.BOLD);
        root.addView(t);
        TextView m=new TextView(this);
        m.setText("Restoring full UI… Check for updates uses the new in-app screen.");
        m.setTextColor(MUTED);
        m.setTextSize(14);
        m.setPadding(0,dp(12),0,0);
        root.addView(m);
        TextView btn=new TextView(this);
        btn.setText("CHECK FOR UPDATES");
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(15);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(16),dp(16),dp(16),dp(16));
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(VIOLET);
        bg.setCornerRadius(dp(16));
        btn.setBackground(bg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(28);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(v->{if(updateManager!=null)updateManager.check(true);});
        root.addView(btn);
        setContentView(root);
    }
    private void showModeChooser(){}
    private void showAccessGate(String message){toast(message);}
    private String rootDocumentId(Uri tree){return DocumentsContract.getTreeDocumentId(tree);}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override protected void onResume(){super.onResume();if(updateManager!=null)updateManager.resumeInstall();}
}
