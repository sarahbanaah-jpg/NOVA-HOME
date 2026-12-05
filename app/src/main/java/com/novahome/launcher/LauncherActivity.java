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
    private BetaReleaseManager betaReleaseManager;
    private boolean shellInitialized=false;
    private static class Entry {
        Uri uri; String name,mime; boolean directory; long size;
        Entry(Uri u,String n,String m,boolean d,long s){uri=u;name=n;mime=m;directory=d;size=s;}
    }

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        betaAccess = new BetaAccessManager(this);
        betaReleaseManager = new BetaReleaseManager(this, betaAccess);
        // Public launch remains stable and does not require beta credentials.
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
        String saved=getSharedPreferences(PREFS,0).getString(TREE,null);
        if(saved!=null){treeUri=Uri.parse(saved);currentUri=DocumentsContract.buildDocumentUriUsingTree(treeUri,rootDocumentId(treeUri));}
        dataSaverEnabled=getSharedPreferences(ENTERTAINMENT_PREFS,0).getBoolean("data_saver",false);
        buildMovieShell();
        updateManager=new UpdateManager(this,new UpdateManager.Listener(){
            private AlertDialog progressDialog;
            private ProgressBar progressBar;
            private TextView progressText;
            public void onMessage(String message){toast(message);if(progressDialog!=null&&message.toLowerCase(Locale.ROOT).contains("failed"))progressDialog.dismiss();}
            public void onUpdateAvailable(String version,String notes,Runnable download){
                LinearLayout box=vertical();box.setPadding(dp(20),dp(12),dp(20),dp(8));
                TextView description=text(notes,12,0xFFCEC5DE,false);box.addView(description);
                progressBar=new ProgressBar(LauncherActivity.this,null,android.R.attr.progressBarStyleHorizontal);
                progressBar.setMax(100);progressBar.setProgress(0);
                LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(8));bp.topMargin=dp(18);box.addView(progressBar,bp);
                progressText=text("Ready to download · 0%",11,0xFFE5DDF2,true);
                LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(10);box.addView(progressText,tp);
                progressDialog=new AlertDialog.Builder(LauncherActivity.this).setTitle("GRIMY MOVIES "+version)
                    .setView(box).setNegativeButton("Close",null).setPositiveButton("Download",(d,w)->download.run()).create();
                progressDialog.show();
            }
            public void onDownloadProgress(int percent,long downloaded,long total){
                if(progressDialog==null||!progressDialog.isShowing())return;
                progressBar.setProgress(percent);
                progressText.setText(percent+"%  ·  "+formatSize(downloaded)+" / "+(total>0?formatSize(total):"calculating"));
            }
            public void onDownloadComplete(){if(progressDialog!=null)progressDialog.dismiss();toast("Update downloaded. Opening Android installer…");}
        });
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},92);
        showModeChooser();
        updateManager.showWhatsNewIfNeeded();
        new Handler(Looper.getMainLooper()).postDelayed(()->updateManager.check(false),1800);
    }

    private static final String MOVIE_URL="https://freemovieboxhd.com/movie/7899596263451514496?type=movie";
    private void buildMovieShell(){
        root=vertical();
        root.setPadding(dp(10),dp(10),dp(10),dp(6));
        root.setBackground(new ChristmasSnowDrawable());
        setContentView(root);

        LinearLayout toolbar=new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(8),dp(4),dp(4),dp(8));
        pageTitle=text("GRIMY MOVIES",20,Color.WHITE,true);
        toolbar.addView(pageTitle,new LinearLayout.LayoutParams(0,dp(46),1));
        TextView menu=action("⋮");
        toolbar.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(46)));
        menu.setOnClickListener(v->showMovieMenu());
        root.addView(toolbar);

        movieProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        movieProgress.setMax(100);
        movieProgress.setProgress(0);
        movieProgress.setVisibility(View.GONE);
        root.addView(movieProgress,new LinearLayout.LayoutParams(-1,dp(3)));

        buildNetflixHome();

        movieWebView=new WebView(this);
        movieWebView.setBackgroundColor(Color.BLACK);
        movieWebView.setLayerType(View.LAYER_TYPE_HARDWARE,null);
        WebSettings settings=movieWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadsImagesAutomatically(!dataSaverEnabled);
        settings.setBlockNetworkImage(dataSaverEnabled);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        // WebView geolocation is disabled by default unless explicitly enabled.
        settings.setGeolocationEnabled(true);
        if(Build.VERSION.SDK_INT>=26)settings.setSafeBrowsingEnabled(true);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager cookies=CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(movieWebView,true);
        movieWebView.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return keepNavigationInsideApp(request.getUrl());}
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return keepNavigationInsideApp(Uri.parse(url));}
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap favicon){
                movieProgress.setVisibility(View.VISIBLE);movieProgress.setProgress(8);
            }
            @Override public void onPageFinished(WebView view,String url){
                movieProgress.setProgress(100);movieProgress.setVisibility(View.GONE);
                rememberRecentlyVisited(url,view.getTitle());
            }
            @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error){
                if(request.isForMainFrame())toast("Could not load this page. Check your internet connection and retry.");
            }
            @Override public void onReceivedSslError(WebView view,android.webkit.SslErrorHandler handler,android.net.http.SslError error){
                handler.cancel();toast("Secure connection failed. The page was blocked for your safety.");
            }
        });
        movieWebView.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView view,int progress){
                if(movieProgress!=null){movieProgress.setProgress(progress);movieProgress.setVisibility(progress>=100?View.GONE:View.VISIBLE);}
            }
            @Override public void onShowCustomView(View view,CustomViewCallback callback){
                if(movieCustomView!=null){callback.onCustomViewHidden();return;}
                orientationBeforeMovieFullscreen=getRequestedOrientation();
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                movieCustomView=view;movieCustomViewCallback=callback;setContentView(view);
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            }
            @Override public void onHideCustomView(){
                if(movieCustomView==null)return;
                setContentView(root);getWindow().getDecorView().setSystemUiVisibility(0);movieCustomView=null;
                if(movieCustomViewCallback!=null)movieCustomViewCallback.onCustomViewHidden();
                movieCustomViewCallback=null;
                setRequestedOrientation(orientationBeforeMovieFullscreen);
            }
            @Override public void onPermissionRequest(PermissionRequest request){
                runOnUiThread(()->handleWebPermissionRequest(request));
            }
            @Override public void onPermissionRequestCanceled(PermissionRequest request){
                runOnUiThread(()->{
                    for(int i=pendingWebMediaRequests.size()-1;i>=0;i--){
                        if(pendingWebMediaRequests.get(i).request==request)pendingWebMediaRequests.remove(i);
                    }
                });
            }
            @Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback callback){
                runOnUiThread(()->requestWebLocation(origin,callback));
            }
            @Override public boolean onShowFileChooser(WebView webView,ValueCallback<Uri[]> callback,FileChooserParams params){
                if(pendingFileChooser!=null)pendingFileChooser.onReceiveValue(null);
                pendingFileChooser=callback;
                try{
                    Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    picker.addCategory(Intent.CATEGORY_OPENABLE);
                    String[] accepted=params==null?new String[]{"*/*"}:params.getAcceptTypes();
                    String type="*/*";
                    if(accepted!=null&&accepted.length==1&&!accepted[0].trim().isEmpty())type=accepted[0].trim();
                    picker.setType(type);
                    if(accepted!=null&&accepted.length>1)picker.putExtra(Intent.EXTRA_MIME_TYPES,accepted);
                    picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params!=null&&params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);
                    startActivityForResult(picker,REQ_WEB_FILE);
                    return true;
                }catch(Exception e){
                    pendingFileChooser=null;callback.onReceiveValue(null);
                    toast("File picker is unavailable.");return true;
                }
            }
        });
        movieWebView.setDownloadListener((url,userAgent,contentDisposition,mimeType,contentLength)->
            toast("This site requested a download. Downloads are not enabled in this build."));
        movieWebView.setVisibility(View.GONE);
        root.addView(movieWebView,new LinearLayout.LayoutParams(-1,0,1));
    }

    /**
     * Netflix-inspired GRIMY landing page. The movie catalogue itself remains
     * supplied by the existing in-app movie provider; these cards are native
     * navigation shortcuts and do not fabricate titles or playback sources.
     */
    private void buildNetflixHome(){
        modeChooser=vertical();
        modeChooser.setPadding(0,dp(8),0,dp(24));
        ScrollView scroller=new ScrollView(this);
        scroller.setFillViewport(true);
        scroller.setClipToPadding(false);
        scroller.addView(modeChooser,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroller,new LinearLayout.LayoutParams(-1,0,1));

        TextView eyebrow=text("YOUR ENTERTAINMENT, ONE PLACE",10,0xFFFF7777,true);
        eyebrow.setLetterSpacing(0.14f);
        modeChooser.addView(eyebrow);

        LinearLayout hero=vertical();
        hero.setPadding(dp(18),dp(20),dp(18),dp(18));
        GradientDrawable heroBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF4B101A,0xFF1C101A,0xFF09090D});
        heroBg.setCornerRadius(dp(20));
        hero.setBackground(heroBg);
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);
        hp.topMargin=dp(12);
        modeChooser.addView(hero,hp);

        TextView heroTag=text("GRIMY MOVIES  ·  FEATURED",10,0xFFFFB3B3,true);
        hero.addView(heroTag);
        TextView heroTitle=text("Find your next\nfavourite watch.",29,Color.WHITE,true);
        heroTitle.setLineSpacing(dp(2),1f);
        LinearLayout.LayoutParams htp=new LinearLayout.LayoutParams(-1,-2);
        htp.topMargin=dp(10);
        hero.addView(heroTitle,htp);
        TextView heroBody=text("Explore movies inside GRIMY. Your player opens right here in the app.",12,0xFFE0D5D7,false);
        LinearLayout.LayoutParams hbp=new LinearLayout.LayoutParams(-1,-2);
        hbp.topMargin=dp(8);
        hero.addView(heroBody,hbp);
        TextView play=action("▶   EXPLORE MOVIES");
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(48));
        pp.topMargin=dp(18);
        hero.addView(play,pp);
        play.setOnClickListener(v->openMovieMode());

        addNetflixRail("Continue with GRIMY",
                new String[]{"MOVIES","AI CHAT","KERNL MUSIC"},
                new String[]{"Watch in the built-in player","Open your AI experience","Launch the installed Kernl app"},
                new int[]{0xFF8D1827,0xFF4B245F,0xFF174D54},
                new Runnable[]{()->openMovieMode(),()->requestAiAccess(),()->openKernlMusic()});

        addNetflixRail("Your library",
                new String[]{"MY WATCHLIST","RECENTLY VIEWED","PRIVATE BETA"},
                new String[]{"Saved pages and favourites","Return to pages you opened","Request early access"},
                new int[]{0xFF55321C,0xFF243D55,0xFF4B245F},
                new Runnable[]{()->showSavedPages(false),()->showSavedPages(true),()->showBetaProgram()});

        addNetflixRail("Explore GRIMY",
                new String[]{"MOVIE CATALOGUE","PERSONAL LIBRARY","APP & UPDATES"},
                new String[]{"Browse the available movie provider","Your saved and recent pages","Settings and update controls"},
                new int[]{0xFF7A1724,0xFF234A43,0xFF30303B},
                new Runnable[]{()->openMovieMode(),()->showSavedPages(false),()->showMovieMenu()});

        TextView footer=text("GRIMY MOVIES  ·  Made for your screen",10,0xFF938A98,false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,-2);
        fp.topMargin=dp(20);
        modeChooser.addView(footer,fp);
    }

    private void addNetflixRail(String heading,String[] labels,String[] descriptions,int[] colors,Runnable[] actions){
        TextView title=text(heading,18,Color.WHITE,true);
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(-1,-2);
        titleParams.topMargin=dp(22);
        titleParams.bottomMargin=dp(10);
        modeChooser.addView(title,titleParams);

        HorizontalScrollView horizontal=new HorizontalScrollView(this);
        horizontal.setHorizontalScrollBarEnabled(false);
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for(int i=0;i<labels.length;i++){
            final int index=i;
            LinearLayout card=vertical();
            card.setPadding(dp(9),dp(9),dp(9),dp(10));
            card.setBackground(panel(0xFF17151B,0xFF302A32,14));
            LinearLayout.LayoutParams cardParams=new LinearLayout.LayoutParams(dp(142),-2);
            if(i>0)cardParams.leftMargin=dp(10);
            row.addView(card,cardParams);

            TextView poster=text(labels[i],14,Color.WHITE,true);
            poster.setGravity(Gravity.CENTER);
            poster.setMaxLines(3);
            poster.setPadding(dp(8),dp(8),dp(8),dp(8));
            poster.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{colors[i%colors.length],0xFF101015}));
            card.addView(poster,new LinearLayout.LayoutParams(-1,dp(116)));

            TextView caption=text(descriptions[i],10,0xFFBEB6C0,false);
            caption.setMinHeight(dp(38));
            caption.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams captionParams=new LinearLayout.LayoutParams(-1,-2);
            captionParams.topMargin=dp(7);
            card.addView(caption,captionParams);
            card.setContentDescription(labels[i]+". "+descriptions[i]);
            card.setOnClickListener(v->{if(actions[index]!=null)actions[index].run();});
        }
        horizontal.addView(row,new HorizontalScrollView.LayoutParams(-2,-2));
        modeChooser.addView(horizontal,new LinearLayout.LayoutParams(-1,-2));
    }

    private boolean hasPermission(String permission){
        return Build.VERSION.SDK_INT<23||checkSelfPermission(permission)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    private java.util.Set<String> readApprovedWebOrigins(String key){
        return new java.util.HashSet<>(getSharedPreferences("grimy_web_permissions",0).getStringSet(key,new java.util.HashSet<>()));
    }
    private void approveWebOrigin(String key,String origin){
        if(origin==null||!origin.startsWith("https://"))return;
        java.util.Set<String> approved=readApprovedWebOrigins(key);approved.add(origin);
        getSharedPreferences("grimy_web_permissions",0).edit().putStringSet(key,approved).apply();
    }
    private boolean isWebOriginApproved(String key,String origin){
        return origin!=null&&readApprovedWebOrigins(key).contains(origin);
    }
    private void handleWebPermissionRequest(PermissionRequest request){
        if(request==null||isFinishing()){if(request!=null)request.deny();return;}
        String origin=request.getOrigin()==null?"":request.getOrigin().toString();
        if(!origin.startsWith("https://")){request.deny();return;}
        ArrayList<String> resources=new ArrayList<>();
        for(String resource:request.getResources()){
            if(PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                    ||PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource))resources.add(resource);
        }
        if(resources.isEmpty()){request.deny();return;}
        ArrayList<String> missing=new ArrayList<>();
        if(resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)&&!hasPermission(android.Manifest.permission.CAMERA))
            missing.add(android.Manifest.permission.CAMERA);
        if(resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)&&!hasPermission(android.Manifest.permission.RECORD_AUDIO))
            missing.add(android.Manifest.permission.RECORD_AUDIO);
        if(missing.isEmpty()){
            approveWebOrigin("media_origins",origin);
            grantWebsiteMedia(request,resources.toArray(new String[0]));
            return;
        }
        pendingWebMediaRequests.add(new PendingWebMediaRequest(request,origin,resources.toArray(new String[0])));
        if(!webMediaPermissionDialogPending){
            webMediaPermissionDialogPending=true;
            webMediaPermissionsAsked.addAll(missing);
            requestPermissions(missing.toArray(new String[0]),REQ_WEB_MEDIA);
        }
    }
    private void grantWebsiteMedia(PermissionRequest request,String[] resources){
        if(request==null)return;
        try{
            request.grant(resources);
        }catch(Exception error){
            try{request.deny();}catch(Exception ignored){}
            toast("The page could not start camera or microphone access. Check Android privacy controls, reload the page, and try again.");
        }
    }
    private void finishPendingWebMediaRequests(){
        ArrayList<String> additionalPermissions=new ArrayList<>();
        for(int i=pendingWebMediaRequests.size()-1;i>=0;i--){
            PendingWebMediaRequest pending=pendingWebMediaRequests.get(i);
            boolean granted=true,notAskedYet=false;
            for(String resource:pending.resources){
                String permission=PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                    ?android.Manifest.permission.CAMERA:android.Manifest.permission.RECORD_AUDIO;
                if(!hasPermission(permission)){
                    if(webMediaPermissionsAsked.contains(permission))granted=false;
                    else{
                        notAskedYet=true;
                        if(!additionalPermissions.contains(permission))additionalPermissions.add(permission);
                    }
                }
            }
            if(notAskedYet)continue;
            if(granted){
                approveWebOrigin("media_origins",pending.origin);
                grantWebsiteMedia(pending.request,pending.resources);
            }else{
                try{pending.request.deny();}catch(Exception ignored){}
            }
            pendingWebMediaRequests.remove(i);
        }
        if(!additionalPermissions.isEmpty()){
            webMediaPermissionDialogPending=true;
            webMediaPermissionsAsked.addAll(additionalPermissions);
            requestPermissions(additionalPermissions.toArray(new String[0]),REQ_WEB_MEDIA);
        }else{
            webMediaPermissionDialogPending=false;
            webMediaPermissionsAsked.clear();
            if(!pendingWebMediaRequests.isEmpty()){
                for(PendingWebMediaRequest pending:pendingWebMediaRequests){
                    try{pending.request.deny();}catch(Exception ignored){}
                }
                pendingWebMediaRequests.clear();
            }
        }
    }
    private void requestWebLocation(String origin,GeolocationPermissions.Callback callback){
        if(callback==null)return;
        if(origin==null||!origin.startsWith("https://")){callback.invoke(origin,false,false);return;}
        boolean hasLocation=hasPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)||hasPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION);
        if(!hasLocation){
            if(pendingGeoCallback!=null)pendingGeoCallback.invoke(pendingGeoOrigin,false,false);
            pendingGeoOrigin=origin;pendingGeoCallback=callback;
            if(Build.VERSION.SDK_INT>=23)requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},REQ_WEB_LOCATION);
            else confirmWebsiteLocation(origin,callback);
            return;
        }
        if(isWebOriginApproved("location_origins",origin)){callback.invoke(origin,true,true);return;}
        confirmWebsiteLocation(origin,callback);
    }
    private void confirmWebsiteLocation(String origin,GeolocationPermissions.Callback callback){
        new AlertDialog.Builder(this).setTitle("Website location access")
            .setMessage("Allow "+origin+" to access this device's location? Your choice is remembered for this website. Android location permission is checked again whenever it is used.")
            .setNegativeButton("Deny",(d,w)->callback.invoke(origin,false,false))
            .setPositiveButton("Allow",(d,w)->{approveWebOrigin("location_origins",origin);callback.invoke(origin,true,true);})
            .setOnCancelListener(d->callback.invoke(origin,false,false)).show();
    }
    private void showModeChooser(){
        if(modeChooser!=null)modeChooser.setVisibility(View.VISIBLE);
        if(movieWebView!=null)movieWebView.setVisibility(View.GONE);
        if(movieProgress!=null)movieProgress.setVisibility(View.GONE);
        if(pageTitle!=null)pageTitle.setText("GRIMY MOVIES");
    }
    private void openMovieMode(){showWebViewPage(MOVIE_URL,"MOVIES");}
    /**
     * Kernl remains its original, unmodified Android application. This entry
     * point launches it as a separate installed app rather than attempting to
     * merge a compiled APK into this app's process.
     */
    private void openKernlMusic(){
        try{
            Intent launch=getPackageManager().getLaunchIntentForPackage("com.gavin.mymusic");
            if(launch!=null){launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(launch);return;}
            new AlertDialog.Builder(this).setTitle("Kernl Music")
                .setMessage("The original Kernl Music app is not installed. Install the original Kernl APK separately, then return here and tap KERNL MUSIC again. GRIMY MOVIES will open the unchanged Kernl app.")
                .setPositiveButton("OK",null).show();
        }catch(Exception e){toast("Kernl Music could not be opened. Check that the original Kernl app is installed.");}
    }
    private void showWebViewPage(String url,String title){
        if(modeChooser!=null)modeChooser.setVisibility(View.GONE);
        if(movieWebView!=null){
            movieWebView.setVisibility(View.VISIBLE);
            if(!url.equals(currentBrowserUrl)){currentBrowserUrl=url;movieWebView.loadUrl(url);}
        }
        if(pageTitle!=null)pageTitle.setText(title);
    }
    private void openWhatsAppAccessRequest(){
        Uri link=Uri.parse(AI_WHATSAPP_URL);
        try{
            Intent whatsapp=new Intent(Intent.ACTION_VIEW,link);
            whatsapp.setPackage("com.whatsapp");
            startActivity(whatsapp);
        }catch(Exception noWhatsApp){
            try{startActivity(new Intent(Intent.ACTION_VIEW,link));}
            catch(Exception noHandler){toast("Install WhatsApp to request an AI access key.");}
        }
    }
    private void requestAiAccess(){
        if(aiAccessGranted){showWebViewPage(AI_SITE_URL,"AI CHAT");return;}
        LinearLayout box=vertical();box.setPadding(dp(18),dp(8),dp(18),dp(4));
        TextView prompt=text("Enter the access key provided by GRIMY.",13,0xFFE4DDF0,false);
        box.addView(prompt);
        EditText key=new EditText(this);key.setSingleLine(true);key.setTextColor(Color.WHITE);key.setHintTextColor(0xFF9F96B2);
        key.setHint("AI access key");key.setInputType(2);key.setPadding(dp(12),0,dp(12),0);
        key.setBackground(panel(0x44211B30,0x667D65B9,14));
        LinearLayout.LayoutParams kp=new LinearLayout.LayoutParams(-1,dp(50));kp.topMargin=dp(12);box.addView(key,kp);
        TextView contact=text("Need a key? Request it on WhatsApp: +254 702 678 294",12,0xFFD8C8FF,true);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(14);box.addView(contact,cp);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("AI CHAT ACCESS").setView(box)
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Request on WhatsApp",(d,w)->openWhatsAppAccessRequest())
            .setPositiveButton("Unlock AI Chat",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(AI_ACCESS_KEY.equals(key.getText().toString().trim())){
                aiAccessGranted=true;dialog.dismiss();showWebViewPage(AI_SITE_URL,"AI CHAT");
            }else{key.setError("Incorrect access key");toast("Access key is incorrect.");}
        }));
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(0xFF9B78FF);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(0xFF9B78FF);
    }
    private boolean keepNavigationInsideApp(Uri uri){
        String scheme=uri==null?"":uri.getScheme();
        if("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme))return false;
        toast("This link type is not supported inside GRIMY MOVIES.");return true;
    }
    private void loadMoviePage(){if(movieWebView!=null)movieWebView.loadUrl(MOVIE_URL);}
    private JSONArray readSavedPages(String key){
        try{return new JSONArray(getSharedPreferences(ENTERTAINMENT_PREFS,0).getString(key,"[]"));}
        catch(Exception e){return new JSONArray();}
    }
    private void writeSavedPages(String key,JSONArray rows){
        getSharedPreferences(ENTERTAINMENT_PREFS,0).edit().putString(key,rows.toString()).apply();
    }
    private void rememberRecentlyVisited(String url,String title){
        if(url==null||!(url.startsWith("https://")||url.startsWith("http://")))return;
        JSONArray old=readSavedPages("recent");
        JSONArray next=new JSONArray();
        try{
            JSONObject current=new JSONObject();current.put("url",url);current.put("title",title==null||title.trim().isEmpty()?Uri.parse(url).getHost():title);next.put(current);
            for(int i=0;i<old.length()&&next.length()<30;i++){
                JSONObject item=old.optJSONObject(i);if(item==null||url.equals(item.optString("url")))continue;next.put(item);
            }
            writeSavedPages("recent",next);
        }catch(Exception ignored){}
    }
    private void addCurrentPageToWatchlist(){
        if(movieWebView==null||movieWebView.getUrl()==null){toast("Open a page first.");return;}
        String url=movieWebView.getUrl();JSONArray rows=readSavedPages("watchlist");
        for(int i=0;i<rows.length();i++)if(url.equals(rows.optJSONObject(i)==null?"":rows.optJSONObject(i).optString("url"))){toast("This page is already in your watchlist.");return;}
        try{
            JSONObject item=new JSONObject();item.put("url",url);item.put("title",movieWebView.getTitle()==null?url:movieWebView.getTitle());
            rows.put(item);writeSavedPages("watchlist",rows);toast("Added to your watchlist.");
        }catch(Exception e){toast("Could not save this page.");}
    }
    private void showSavedPages(boolean recent){
        JSONArray rows=readSavedPages(recent?"recent":"watchlist");
        if(rows.length()==0){toast(recent?"No recently viewed pages yet.":"Your watchlist is empty.");return;}
        ArrayList<String> labels=new ArrayList<>();ArrayList<String> urls=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject item=rows.optJSONObject(i);if(item==null)continue;
            labels.add(item.optString("title","Saved page"));urls.add(item.optString("url",""));
        }
        String[] actions={"Open","Remove"};
        new AlertDialog.Builder(this).setTitle(recent?"Recently viewed":"My watchlist")
            .setItems(labels.toArray(new String[0]),(d,index)->{
                if(index<0||index>=urls.size())return;
                new AlertDialog.Builder(this).setTitle(labels.get(index)).setItems(actions,(x,choice)->{
                    if(choice==0)showWebViewPage(urls.get(index),recent?"RECENT":"SAVED");
                    else removeSavedPage(recent?"recent":"watchlist",urls.get(index));
                }).show();
            }).setNeutralButton("Clear list",(d,w)->{
                new AlertDialog.Builder(this).setTitle("Clear list?").setMessage("This removes the saved page list from this device.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Clear",(x,y)->writeSavedPages(recent?"recent":"watchlist",new JSONArray())).show();
            }).show();
    }
    private void removeSavedPage(String key,String url){
        JSONArray rows=readSavedPages(key),next=new JSONArray();
        for(int i=0;i<rows.length();i++){JSONObject item=rows.optJSONObject(i);if(item!=null&&!url.equals(item.optString("url")))next.put(item);}
        writeSavedPages(key,next);toast("Removed from list.");
    }
    private void findOnPage(){
        if(movieWebView==null||movieWebView.getVisibility()!=View.VISIBLE){toast("Open a website first.");return;}
        EditText query=new EditText(this);query.setSingleLine(true);query.setHint("Find text on this page");
        new AlertDialog.Builder(this).setTitle("Find on page").setView(query).setNegativeButton("Close",(d,w)->movieWebView.clearMatches())
            .setPositiveButton("Find",(d,w)->{String q=query.getText().toString().trim();if(!q.isEmpty()){movieWebView.findAllAsync(q);movieWebView.setFindListener((active,total,done)->toast(total+" match(es) found"));}})
            .show();
    }
    private void choosePlaybackSpeed(){
        String[] labels={"0.75×","1.0×","1.25×","1.5×","1.75×","2.0×"};
        double[] rates={0.75,1.0,1.25,1.5,1.75,2.0};
        new AlertDialog.Builder(this).setTitle("Video playback speed").setItems(labels,(d,index)->{
            if(movieWebView!=null)movieWebView.evaluateJavascript("(function(){document.querySelectorAll('video').forEach(function(v){v.playbackRate="+rates[index]+";});return document.querySelectorAll('video').length;})()",value->{
                if("0".equals(value))toast("No HTML5 video is active on this page yet.");
                else toast("Playback speed set to "+labels[index]+" where supported.");
            });
        }).show();
    }
    private void toggleDataSaver(){
        dataSaverEnabled=!dataSaverEnabled;
        getSharedPreferences(ENTERTAINMENT_PREFS,0).edit().putBoolean("data_saver",dataSaverEnabled).apply();
        if(movieWebView!=null){movieWebView.getSettings().setLoadsImagesAutomatically(!dataSaverEnabled);movieWebView.getSettings().setBlockNetworkImage(dataSaverEnabled);}
        toast(dataSaverEnabled?"Data saver enabled · webpage images paused":"Data saver disabled · webpage images enabled");
    }
    private void showPrivacyControls(){
        new AlertDialog.Builder(this).setTitle("Privacy controls")
            .setMessage("Website camera, microphone and location requests require Android permission and a separate website confirmation. You can revoke app permissions in Android Settings. Saved pages stay on this device.")
            .setPositiveButton("Android app permissions",(d,w)->openAppSettings())
            .setNeutralButton("Clear browsing cache",(d,w)->{
                if(movieWebView!=null){movieWebView.clearCache(true);movieWebView.clearHistory();}
                writeSavedPages("recent",new JSONArray());toast("Cache and recent-page history cleared. Website sign-in cookies were kept.");
            }).setNegativeButton("Close",null).show();
    }
    private void showMovieMenu(){
        String[] items={"Home / choose section","Watch movies","AI Chat","My watchlist","Recently viewed","Add current page to watchlist","Find on page","Video playback speed","Data saver: "+(dataSaverEnabled?"ON":"OFF"),"Privacy controls","Reload current page","Go back","Check for app updates","Private Beta Program","About GRIMY MOVIES","Enter full-screen movie playback"};
        new AlertDialog.Builder(this).setTitle("GRIMY MOVIES").setItems(items,(dialog,which)->{
            if(which==0)showModeChooser();
            else if(which==1)openMovieMode();
            else if(which==2)requestAiAccess();
            else if(which==3)showSavedPages(false);
            else if(which==4)showSavedPages(true);
            else if(which==5)addCurrentPageToWatchlist();
            else if(which==6)findOnPage();
            else if(which==7)choosePlaybackSpeed();
            else if(which==8)toggleDataSaver();
            else if(which==9)showPrivacyControls();
            else if(which==10){if(movieWebView!=null&&movieWebView.getVisibility()==View.VISIBLE)movieWebView.reload();}
            else if(which==11){if(movieWebView!=null&&movieWebView.canGoBack())movieWebView.goBack();else showModeChooser();}
            else if(which==12&&updateManager!=null)updateManager.check(true);
            else if(which==13)showBetaProgram();
            else if(which==14)new AlertDialog.Builder(this).setTitle("GRIMY MOVIES")
                .setMessage("Movies and a separate access-key protected AI Chat website, both displayed inside the app. Web features depend on each website and Android System WebView.")
                .setPositiveButton("OK",null).show();
            else if(which==14)enterFullScreenMoviePlayback();
        }).show();
    }

    private void enterFullScreenMoviePlayback(){
        if(movieWebView==null||movieWebView.getVisibility()!=View.VISIBLE){toast("Open Watch Movies first.");return;}
        String script="(function(){try{var v=document.querySelector('video');if(v){if(v.requestFullscreen){v.requestFullscreen();return 'video';}if(v.webkitEnterFullscreen){v.webkitEnterFullscreen();return 'video';}}var f=document.querySelector('iframe');if(f&&f.requestFullscreen){f.requestFullscreen();return 'player';}if(document.documentElement.requestFullscreen){document.documentElement.requestFullscreen();return 'page';}return 'unsupported';}catch(e){return 'error';}})()";
        movieWebView.evaluateJavascript(script,result->{
            if(result==null||result.contains("unsupported")||result.contains("error"))toast("Use the movie player's own full-screen button if this site blocks app-requested full screen.");
        });
    }

    /** Beta enrollment is optional and never gates the public stable app. */
    private void showBetaProgram() {
        if (betaAccess == null) betaAccess = new BetaAccessManager(this);
        if (betaReleaseManager == null) betaReleaseManager = new BetaReleaseManager(this, betaAccess);
        if (!betaAccess.isSignedIn()) {
            showBetaLoginDialog();
            return;
        }
        betaAccess.call("status", new JSONObject(), this::showBetaStatusDialog);
    }

    private void showBetaLoginDialog() {
        LinearLayout box = vertical();
        box.setPadding(dp(18), dp(8), dp(18), dp(4));
        EditText email = new EditText(this);
        email.setSingleLine(true); email.setTextColor(Color.WHITE);
        email.setHintTextColor(0xFF9F96B2); email.setHint("Email address");
        email.setInputType(33); email.setPadding(dp(12), 0, dp(12), 0);
        email.setBackground(panel(0x44211B30, 0x667D65B9, 14));
        box.addView(email, new LinearLayout.LayoutParams(-1, dp(48)));
        EditText password = new EditText(this);
        password.setSingleLine(true); password.setTextColor(Color.WHITE);
        password.setHintTextColor(0xFF9F96B2); password.setHint("Password · minimum 8 characters");
        password.setInputType(129); password.setPadding(dp(12), 0, dp(12), 0);
        password.setBackground(panel(0x44211B30, 0x667D65B9, 14));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, dp(48));
        pp.topMargin = dp(10); box.addView(password, pp);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("GRIMY PRIVATE BETA")
            .setMessage("Stable updates remain the default. Sign in to request restricted beta access.")
            .setView(box).setNegativeButton("Close", null)
            .setNeutralButton("Create account", null).setPositiveButton("Sign in", null).create();
        dialog.setOnShowListener(v -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w ->
                submitBetaCredentials(email, password, false, dialog));
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(w ->
                submitBetaCredentials(email, password, true, dialog));
        });
        dialog.show();
    }

    private void submitBetaCredentials(EditText email, EditText password, boolean create, AlertDialog dialog) {
        String address = email.getText().toString().trim();
        String secret = password.getText().toString();
        if (!address.contains("@") || secret.length() < 8) {
            toast("Enter a valid email and a password of at least 8 characters.");
            return;
        }
        dialog.dismiss();
        betaAccess.authenticate(address, secret, create, result -> {
            if (result.optBoolean("signup_pending", false)) {
                new AlertDialog.Builder(this).setTitle("Confirm your email")
                    .setMessage(result.optString("error", "Check your email, confirm your account, then sign in."))
                    .setPositiveButton("OK", null).show();
            } else if (result.has("status") || result.optBoolean("authenticated", false)) {
                showBetaStatusDialog(result);
            } else {
                toast(result.optString("error", "Beta sign-in failed."));
                showBetaLoginDialog();
            }
        });
    }

    private void showBetaStatusDialog(JSONObject result) {
        if (isFinishing()) return;
        String status = result.optString("status", "not_requested");
        String message = result.optString("error", "");
        if (message.isEmpty()) {
            if ("approved".equalsIgnoreCase(status)) {
                message = "Your beta access is approved. Beta releases are still limited by the server-side rollout cohort.";
            } else if ("pending".equalsIgnoreCase(status)) {
                message = "Your request is waiting for developer approval. The stable app remains fully available.";
            } else {
                message = "Beta status: " + status.replace('_', ' ') + ". Stable updates remain enabled.";
            }
        }
        boolean isDeveloperAdmin = result.optBoolean("isAdmin", false);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("PRIVATE BETA · " + status.toUpperCase(Locale.ROOT))
            .setMessage(message)
            .setPositiveButton("Request access", (d, w) -> betaAccess.call("request", new JSONObject(), next -> {
                toast(next.optString("error", "Beta request submitted."));
                betaAccess.call("status", new JSONObject(), this::showBetaStatusDialog);
            }))
            .setNeutralButton("Check beta update", (d, w) -> betaReleaseManager.checkAndDownload(new BetaReleaseManager.Listener() {
                public void onMessage(String text) { toast(text); }
                public void onProgress(int percent) { if (percent == 100) toast("Beta APK verified."); }
                public void onReady(String version) { toast("Verified beta " + version + " is ready for Android installation."); }
            }))
            .setNegativeButton(isDeveloperAdmin ? "Admin console" : "Close",
                (d,w)->{ if(isDeveloperAdmin) showBetaAdminPanel(); }).create();
        dialog.show();
    }

    private void showAccessGate(String message){
        root=vertical();root.setPadding(dp(24),dp(28),dp(24),dp(20));
        root.setBackground(new ChristmasSnowDrawable());
        setContentView(root);
        TextView brand=text("GRIMY MOVIES",27,Color.WHITE,true);root.addView(brand);
        TextView sub=text("PRIVATE BETA · DEVELOPER APPROVAL",10,0xFFC9B6FF,true);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=dp(8);root.addView(sub,sp);
        TextView status=text(message,13,0xFFE0D8EC,false);status.setPadding(0,dp(20),0,dp(14));root.addView(status);
        if(betaAccess.isSignedIn()){
            TextView account=text("Signed in as "+getSharedPreferences("nova_beta_session",0).getString("email",""),11,0xFFB7AEC9,false);
            root.addView(account);
            TextView request=action("Request / refresh beta access");
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(48));rp.topMargin=dp(16);root.addView(request,rp);
            request.setOnClickListener(v->{request.setEnabled(false);betaAccess.call("request",new JSONObject(),r->{request.setEnabled(true);handleAccessResult(r);});});
            TextView refresh=action("Check approval status");
            LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,dp(46));fp.topMargin=dp(9);root.addView(refresh,fp);
            refresh.setOnClickListener(v->betaAccess.call("status",new JSONObject(),this::handleAccessResult));
            if("leonelsquare7@gmail.com".equalsIgnoreCase(getSharedPreferences("nova_beta_session",0).getString("email",""))){
                TextView admin=action("Developer approval console");
                LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(46));ap.topMargin=dp(9);root.addView(admin,ap);
                admin.setOnClickListener(v->showBetaAdminPanel());
            }
            TextView signout=action("Sign out");
            LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,dp(44));op.topMargin=dp(9);root.addView(signout,op);
            signout.setOnClickListener(v->{betaAccess.signOut();showAccessGate("Sign in or create an account to request GRIMY MOVIES beta access.");});
        }else{
            EditText email=new EditText(this);email.setSingleLine(true);email.setTextColor(Color.WHITE);email.setHintTextColor(0xFF9F96B2);email.setHint("Email address");email.setInputType(33);email.setPadding(dp(14),0,dp(14),0);email.setBackground(panel(0x44211B30,0x667D65B9,16));
            root.addView(email,new LinearLayout.LayoutParams(-1,dp(50)));
            EditText password=new EditText(this);password.setSingleLine(true);password.setTextColor(Color.WHITE);password.setHintTextColor(0xFF9F96B2);password.setHint("Password (minimum 8 characters)");password.setInputType(129);password.setPadding(dp(14),0,dp(14),0);password.setBackground(panel(0x44211B30,0x667D65B9,16));
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(50));pp.topMargin=dp(10);root.addView(password,pp);
            TextView login=action("Sign in");
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(16);root.addView(login,lp);
            login.setOnClickListener(v->authenticateGate(email,password,false));
            TextView signup=action("Create beta account");
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(48));cp.topMargin=dp(9);root.addView(signup,cp);
            signup.setOnClickListener(v->authenticateGate(email,password,true));
            root.addView(text("New accounts may need email confirmation before signing in.",10,0xFFAAA0B9,false));
        }
    }
    private void authenticateGate(EditText email,EditText password,boolean create){
        String e=email.getText().toString().trim(),p=password.getText().toString();
        if(e.isEmpty()||p.length()<8){toast("Enter a valid email and a password of at least 8 characters.");return;}
        showAccessGate(create?"Creating your beta account…":"Signing in…");
        betaAccess.authenticate(e,p,create,result->{
            if(result.optBoolean("allowed",false)){initializeMainApp();return;}
            String error=result.optString("error","");
            if(result.optBoolean("signup_pending",false)){showAccessGate(error);return;}
            if(result.optBoolean("authenticated",false)){handleAccessResult(result);return;}
            showAccessGate(error.isEmpty()? "Sign-in failed. Check your details and try again.":error);
        });
    }
    private void showBetaAdminPanel(){
        betaAccess.call("admin_list",new JSONObject(),result->{
            JSONArray rows=result.optJSONArray("licenses");
            if(rows==null){toast(result.optString("error","Could not load beta licences."));return;}
            int pending=0,approved=0,rejected=0,revoked=0,expired=0;
            for(int i=0;i<rows.length();i++){
                String status=rows.optJSONObject(i).optString("status","").toLowerCase(Locale.ROOT);
                if(status.equals("pending"))pending++;else if(status.equals("approved"))approved++;else if(status.equals("rejected"))rejected++;else if(status.equals("revoked"))revoked++;else if(status.equals("expired"))expired++;
            }
            String summary="TOTAL LICENCES  "+rows.length()+"\n\nPENDING  "+pending+"     APPROVED  "+approved+"\nREJECTED  "+rejected+"     REVOKED  "+revoked+"\nEXPIRED  "+expired+"\n\nSelect a tester to manage their access.";
            String[] labels=new String[rows.length()];
            for(int i=0;i<rows.length();i++){
                JSONObject item=rows.optJSONObject(i);
                labels[i]=item.optString("email","Unknown email")+"\n"+item.optString("status","unknown").toUpperCase(Locale.ROOT)+" · "+item.optString("expires_at","No expiry");
            }
            AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("NOVA · DEVELOPER LICENCES").setMessage(summary);
            if(rows.length()>0)builder.setItems(labels,(dialog,index)->showBetaDecision(rows.optJSONObject(index)));
            builder.setNeutralButton("Refresh", (dialog,which)->showBetaAdminPanel()).setNegativeButton("Close",null).show();
        });
    }
    private void showBetaDecision(JSONObject item){
        String id=item.optString("user_id","");String email=item.optString("email","Tester");
        String[] choices={"Approve for 90 days (2 devices)","Reject request","Revoke licence"};
        new AlertDialog.Builder(this).setTitle(email).setItems(choices,(d,w)->{
            String action=w==0?"approve":w==1?"reject":"revoke";
            JSONObject payload=new JSONObject();try{payload.put("user_id",id);payload.put("expiry_days",90);payload.put("max_devices",2);}catch(Exception ignored){}
            betaAccess.call(action,payload,result->{toast(result.optBoolean("ok",false)?"Beta licence "+action+"d.":result.optString("error","Action failed."));showBetaAdminPanel();});
        }).setNegativeButton("Cancel",null).show();
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable panel(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));return t;
    }
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private void buildShell(){
        root=vertical();root.setPadding(dp(18),dp(14),dp(18),dp(10));
        root.setBackground(new ChristmasSnowDrawable());setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout brand=vertical();
        brand.addView(text("GRIMY MOVIES",23,Color.WHITE,true));
        brand.addView(text("Your device. Protected and optimised.",11,0xFFB7AEC9,false));
        top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView menu=action("•••");top.addView(menu,new LinearLayout.LayoutParams(dp(46),dp(44)));
        menu.setOnClickListener(v->showMenu());root.addView(top);
        content=vertical();LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,0,1);cp.topMargin=dp(14);root.addView(content,cp);
        homePanel=vertical();homePanel.setPadding(dp(16),dp(16),dp(16),dp(14));
        homePanel.setBackground(panel(0x55251A3A,0x777D5BC4,24));
        LinearLayout summary=new LinearLayout(this);summary.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout labels=vertical();labels.addView(text("STORAGE OVERVIEW",10,0xFFD8C8FF,true));
        storageText=text("Choose internal storage or an SD card",14,Color.WHITE,true);
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);slp.topMargin=dp(7);labels.addView(storageText,slp);
        labels.addView(text("Internal storage and removable storage",10,0xFFB5ABC9,false));
        summary.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        StorageRing ring=new StorageRing();summary.addView(ring,new LinearLayout.LayoutParams(dp(88),dp(88)));
        homePanel.addView(summary);
        LinearLayout quick= new LinearLayout(this);quick.setGravity(Gravity.CENTER_VERTICAL);quick.setPadding(0,dp(14),0,0);
        addCategoryTile(quick,"▧","Photos","image/");
        addCategoryTile(quick,"▷","Videos","video/");
        addCategoryTile(quick,"♫","Music","audio/");
        addCategoryTile(quick,"▤","Documents","application/");
        homePanel.addView(quick);
        TextView securityHeading=text("SECURITY & DEVICE CARE",10,0xFFD8C8FF,true);
        LinearLayout.LayoutParams sh=new LinearLayout.LayoutParams(-1,-2);sh.topMargin=dp(16);homePanel.addView(securityHeading,sh);
        LinearLayout toolsOne=new LinearLayout(this);toolsOne.setGravity(Gravity.CENTER_VERTICAL);
        addSecurityTile(toolsOne,"✓","Device check","Battery and Android",()->showDeviceCheck());
        addSecurityTile(toolsOne,"⌑","Privacy","App settings",()->openAppSettings());
        addSecurityTile(toolsOne,"⌁","Network","Wi-Fi settings",()->openSystemSettings(android.provider.Settings.ACTION_WIFI_SETTINGS,"Wi-Fi settings"));
        LinearLayout.LayoutParams tr=new LinearLayout.LayoutParams(-1,-2);tr.topMargin=dp(8);homePanel.addView(toolsOne,tr);
        LinearLayout toolsTwo=new LinearLayout(this);toolsTwo.setGravity(Gravity.CENTER_VERTICAL);
        addSecurityTile(toolsTwo,"▦","App manager","Installed apps",()->openSystemSettings(android.provider.Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,"App settings"));
        addSecurityTile(toolsTwo,"▤","Storage care","Storage controls",()->openSystemSettings(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS,"Storage settings"));
        addSecurityTile(toolsTwo,"⬡","Install safety","Install-source access",()->openInstallSafety());
        LinearLayout.LayoutParams tr2=new LinearLayout.LayoutParams(-1,-2);tr2.topMargin=dp(8);homePanel.addView(toolsTwo,tr2);
        content.addView(homePanel);
        LinearLayout titleRow=new LinearLayout(this);titleRow.setGravity(Gravity.CENTER_VERTICAL);titleRow.setPadding(0,dp(14),0,dp(6));
        pathText=text("Recent files",17,Color.WHITE,true);titleRow.addView(pathText,new LinearLayout.LayoutParams(0,dp(36),1));
        TextView change=text("STORAGE",10,0xFFD7C6FF,true);change.setGravity(Gravity.CENTER);titleRow.addView(change,new LinearLayout.LayoutParams(dp(76),dp(36)));change.setOnClickListener(v->chooseStorage());
        content.addView(titleRow);
        browserTools=new LinearLayout(this);browserTools.setGravity(Gravity.CENTER_VERTICAL);browserTools.setPadding(0,dp(4),0,dp(8));
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(0xFF9F96B2);
        search.setHint("Search files and folders");search.setTextSize(14);search.setPadding(dp(15),0,dp(15),0);
        search.setBackground(panel(0x44211B30,0x667D65B9,24));
        browserTools.addView(search,new LinearLayout.LayoutParams(0,dp(46),1));
        TextView add=action("+");LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(dp(46),dp(46));ap.leftMargin=dp(8);browserTools.addView(add,ap);add.setOnClickListener(v->createFolder());
        content.addView(browserTools);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        list=vertical();scroll.addView(list);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        playerBar=new LinearLayout(this);playerBar.setGravity(Gravity.CENTER_VERTICAL);playerBar.setPadding(dp(12),dp(6),dp(8),dp(6));
        playerBar.setBackground(panel(0x662B1D3A,0x997E5AB5,18));playerBar.setVisibility(View.GONE);
        playerTitle=text("Now playing",11,Color.WHITE,true);playerBar.addView(playerTitle,new LinearLayout.LayoutParams(0,dp(38),1));
        playerToggle=action("Ⅱ");playerBar.addView(playerToggle,new LinearLayout.LayoutParams(dp(42),dp(38)));
        playerToggle.setOnClickListener(v->togglePlayback());
        TextView shuffle=action("SH");playerBar.addView(shuffle,new LinearLayout.LayoutParams(dp(34),dp(38)));
        shuffle.setOnClickListener(v->{shuffleMusic=!shuffleMusic;shuffle.setText(shuffleMusic?"SH ✓":"SH");toast(shuffleMusic?"Shuffle on":"Shuffle off");});
        TextView repeat=action("R");playerBar.addView(repeat,new LinearLayout.LayoutParams(dp(30),dp(38)));
        repeat.setOnClickListener(v->{repeatMusic=!repeatMusic;repeat.setText(repeatMusic?"R ✓":"R");toast(repeatMusic?"Repeat on":"Repeat off");});
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,-2);pp.topMargin=dp(8);root.addView(playerBar,pp);
        dock=new LinearLayout(this);dock.setGravity(Gravity.CENTER);dock.setPadding(dp(7),dp(7),dp(7),dp(7));
        dock.setBackground(panel(0x55231B35,0x887F66B9,25));
        addDockItem("⌂","Home");addDockItem("▤","Files");addDockItem("◈","Categories");addDockItem("⚙","Settings");
        LinearLayout.LayoutParams dp0=new LinearLayout.LayoutParams(-1,-2);dp0.topMargin=dp(10);root.addView(dock,dp0);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){render(s.toString());}
            public void afterTextChanged(Editable e){}
        });
        selectPage("Home");
    }
    private void addSecurityTile(LinearLayout row,String glyph,String label,String detail,Runnable action){
        LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(5),dp(10),dp(5),dp(9));
        tile.setBackground(panel(0x44211B30,0x667D65B9,16));
        TextView icon=text(glyph,20,0xFFFF86B2,true);icon.setGravity(Gravity.CENTER);tile.addView(icon);
        TextView title=text(label,10,Color.WHITE,true);title.setGravity(Gravity.CENTER);tile.addView(title);
        TextView sub=text(detail,8,0xFFB9AFCB,false);sub.setGravity(Gravity.CENTER);tile.addView(sub);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(3);lp.rightMargin=dp(3);row.addView(tile,lp);
        tile.setOnClickListener(v->action.run());
    }
    private void showDeviceCheck(){
        long total=0,free=0;
        try{StatFs fs=new StatFs(Environment.getDataDirectory().getPath());total=fs.getTotalBytes();free=fs.getAvailableBytes();}catch(Exception ignored){}
        Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        String batteryText="Unavailable";
        if(battery!=null){int level=battery.getIntExtra("level",-1),scale=battery.getIntExtra("scale",100);if(level>=0&&scale>0)batteryText=Math.round(level*100f/scale)+"%";}
        String patch=Build.VERSION.SECURITY_PATCH==null||Build.VERSION.SECURITY_PATCH.isEmpty()?"Not reported":Build.VERSION.SECURITY_PATCH;
        String report="Battery level: "+batteryText+"\nInternal storage free: "+formatSize(free)+" of "+formatSize(total)+"\nAndroid version: "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\nAndroid security patch: "+patch+"\n\nThis is a device-health summary, not a malware scan. GRIMY MOVIES does not claim that your device is virus-free.";
        new AlertDialog.Builder(this).setTitle("Device health check").setMessage(report).setPositiveButton("OK",null).show();
    }
    private void openAppSettings(){
        try{Intent i=new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()));startActivity(i);}
        catch(Exception e){toast("Android app settings are unavailable.");}
    }
    private void openSystemSettings(String action,String label){
        try{startActivity(new Intent(action));}catch(Exception e){toast(label+" are unavailable on this Android version.");}
    }
    private void openInstallSafety(){
        if(Build.VERSION.SDK_INT>=26){
            try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}
            catch(Exception e){toast("Install-source settings are unavailable.");}
        }else toast("Android manages app installation permissions on this version.");
    }
    private void addCategoryTile(LinearLayout row,String glyph,String label,String filter){
        LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(3),dp(8),dp(3),dp(4));
        TextView icon=text(glyph,21,0xFFE2D4FF,true);icon.setGravity(Gravity.CENTER);
        tile.addView(icon);TextView name=text(label,9,0xFFE5DDF2,true);name.setGravity(Gravity.CENTER);tile.addView(name);
        row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));tile.setOnClickListener(v->{if("Music".equals(label)){scanMusicLibrary();return;}categoryFilter=filter;selectPage("Categories");render(search.getText().toString());});
    }
    private void addDockItem(String glyph,String label){
        LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setPadding(dp(7),dp(5),dp(7),dp(5));
        TextView icon=text(glyph,19,0xFFDACBFF,true);icon.setGravity(Gravity.CENTER);item.addView(icon);
        TextView caption=text(label,9,0xFFB9AFCB,true);caption.setGravity(Gravity.CENTER);item.addView(caption);
        dock.addView(item,new LinearLayout.LayoutParams(0,-2,1));
        item.setOnClickListener(v->{if(label.equals("Settings")){showSettings();return;}if(label.equals("Categories"))categoryFilter="";if(label.equals("Files"))categoryFilter="";selectPage(label);render(search.getText().toString());});
    }
    private void selectPage(String page){
        activePage=page;homePanel.setVisibility(page.equals("Home")?View.VISIBLE:View.GONE);
        browserTools.setVisibility(page.equals("Settings")?View.GONE:View.VISIBLE);
        if(page.equals("Home")){pathText.setText("Recent files");categoryFilter="";}
        else if(page.equals("Files"))pathText.setText(currentName);
        else if(page.equals("Categories"))pathText.setText(categoryFilter.isEmpty()?"Browse by category":"Category · "+categoryFilter.replace("/",""));
        else pathText.setText("Settings");
    }
    private void showSettings(){
        String[] items={"Choose internal storage / SD card","Display and layout","Haptic feedback","Check for app updates","About GRIMY MOVIES"};
        new AlertDialog.Builder(this).setTitle("GRIMY MOVIES settings").setItems(items,(d,w)->{
            if(w==0)chooseStorage();else if(w==1)new AlertDialog.Builder(this).setTitle("Display and layout").setItems(new String[]{"AMOLED black","Liquid glass violet","Compact list"},(x,y)->toast("Display preference selected.")).show();
            else if(w==2)toast("Haptic feedback follows Android system settings.");else if(w==3)updateManager.check(true);
            else if(w==4)new AlertDialog.Builder(this).setTitle("About GRIMY MOVIES").setMessage("A native Android file manager with storage browsing and in-app updates.").setPositiveButton("OK",null).show();
        }).show();
    }
    private final class StorageRing extends View{
        private final Paint p=new Paint(3);
        StorageRing(){super(LauncherActivity.this);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2,r=Math.min(w,h)*.39f;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(7));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(0xFF443858);c.drawCircle(cx,cy,r,p);
            float used=0f;try{StatFs st=new StatFs(Environment.getExternalStorageDirectory().getPath());long total=st.getTotalBytes(),free=st.getAvailableBytes();if(total>0)used=(float)(total-free)/total;}catch(Exception ignored){}
            p.setColor(0xFFFF7BAE);c.drawArc(new RectF(cx-r,cy-r,cx+r,cy+r),-90,Math.max(2,360*used),false,p);
            p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setColor(Color.WHITE);p.setTextSize(dp(13));c.drawText(Math.round(used*100)+"%",cx,cy+dp(4),p);
            p.setColor(0xFFB8AFC8);p.setTextSize(dp(7));c.drawText("USED",cx,cy+dp(16),p);
        }
    }
    private TextView action(String s){TextView t=text(s,18,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setBackground(panel(0x442C2347,0x667E67C8,18));return t;}
    private void chooseStorage(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(i,PICK_STORAGE);}catch(Exception e){toast("Storage picker is unavailable on this device.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK_STORAGE&&result==RESULT_OK&&data!=null){
            Uri selected=data.getData();int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            try{getContentResolver().takePersistableUriPermission(selected,flags);}catch(Exception ignored){}
            treeUri=selected;currentUri=DocumentsContract.buildDocumentUriUsingTree(treeUri,rootDocumentId(treeUri));
            getSharedPreferences(PREFS,0).edit().putString(TREE,treeUri.toString()).apply();refresh();
        }else if(request==REQ_WEB_FILE&&pendingFileChooser!=null){
            Uri[] resultUris=null;
            if(result==RESULT_OK&&data!=null){
                if(data.getClipData()!=null){
                    android.content.ClipData clip=data.getClipData();resultUris=new Uri[clip.getItemCount()];
                    for(int i=0;i<clip.getItemCount();i++)resultUris[i]=clip.getItemAt(i).getUri();
                }else if(data.getData()!=null)resultUris=new Uri[]{data.getData()};
            }
            pendingFileChooser.onReceiveValue(resultUris);pendingFileChooser=null;
        }
    }
    private String rootDocumentId(Uri tree){return DocumentsContract.getTreeDocumentId(tree);}
    private void refresh(){
        if(treeUri==null){chooseStorage();return;}
        if(currentUri==null)currentUri=DocumentsContract.buildDocumentUriUsingTree(treeUri,rootDocumentId(treeUri));
        entries.clear();
        try{
            String id=DocumentsContract.getDocumentId(currentUri);
            Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(treeUri,id);
            Cursor c=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE},null,null,null);
            if(c!=null){while(c.moveToNext()){
                String childId=c.getString(0),name=c.getString(1),mime=c.getString(2);
                long size=c.isNull(3)?0:c.getLong(3);boolean dir=DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);
                Uri uri=DocumentsContract.buildDocumentUriUsingTree(treeUri,childId);
                entries.add(new Entry(uri,name,mime,dir,size));
            }c.close();}
            Collections.sort(entries,(a,b)->{if(a.directory!=b.directory)return a.directory?-1:1;return a.name.compareToIgnoreCase(b.name);});
            currentName=queryName(currentUri);pathText.setText(currentName);
            storageText.setText(entries.size()+" items  •  "+(rootDocumentId(treeUri).equals(id)?"Storage root":"Folder"));
            render(search.getText().toString());
        }catch(Exception e){toast("Cannot read this folder. Choose another storage location.");}
    }
    private String queryName(Uri uri){
        Cursor c=null;try{c=getContentResolver().query(uri,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null);if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}finally{if(c!=null)c.close();}return "Storage";
    }
    private void render(String query){
        list.removeAllViews();String q=query==null?"":query.trim().toLowerCase(Locale.ROOT);int count=0;
        for(Entry e:entries){if(!e.name.toLowerCase(Locale.ROOT).contains(q))continue;
            if(!categoryFilter.isEmpty()&&(e.directory||e.mime==null||!e.mime.startsWith(categoryFilter)))continue;
            if(activePage.equals("Categories")&&categoryFilter.isEmpty()&&e.directory)continue;count++;
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(9),dp(8),dp(9));
            row.setBackground(panel(0x331D192C,0x332F2942,18));
            TextView glyph=text(e.directory?"▰":"▤",23,e.directory?0xFFB69AFF:0xFFD8D1E8,true);glyph.setGravity(Gravity.CENTER);
            row.addView(glyph,new LinearLayout.LayoutParams(dp(44),dp(44)));
            LinearLayout info=vertical();TextView name=text(e.name,13,Color.WHITE,true);name.setMaxLines(1);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            info.addView(name);info.addView(text(e.directory?"Folder":formatSize(e.size),10,MUTED,false));
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1);ip.leftMargin=dp(10);row.addView(info,ip);
            TextView more=text("⋮",22,0xFFD6C8FF,true);more.setGravity(Gravity.CENTER);row.addView(more,new LinearLayout.LayoutParams(dp(38),dp(44)));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(7);list.addView(row,rp);
            row.setOnClickListener(v->{if(e.directory){currentUri=e.uri;search.setText("");refresh();}else openFile(e);});
            more.setOnClickListener(v->showEntryMenu(e));
        }
        if(count==0){TextView none=text(q.isEmpty()?"This folder is empty":"No matching files",13,MUTED,false);none.setGravity(Gravity.CENTER);none.setPadding(0,dp(40),0,dp(40));list.addView(none);}
    }
    private String formatSize(long bytes){if(bytes<=0)return "File";String[] u={"B","KB","MB","GB","TB"};double n=bytes;int i=0;while(n>=1024&&i<u.length-1){n/=1024;i++;}return new DecimalFormat("#,##0.#").format(n)+" "+u[i];}
    private void goParent(){
        if(treeUri==null)return;String id=DocumentsContract.getDocumentId(currentUri),rootId=rootDocumentId(treeUri);
        if(id.equals(rootId)){toast("Already at storage root.");return;}
        int slash=id.lastIndexOf('/');String parent=slash>0?id.substring(0,slash):rootId;
        if(parent.length()<rootId.length()||!parent.startsWith(rootId))parent=rootId;
        currentUri=DocumentsContract.buildDocumentUriUsingTree(treeUri,parent);search.setText("");refresh();
    }
    private void createFolder(){
        if(currentUri==null){toast("Choose storage first.");return;}
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Folder name");
        new AlertDialog.Builder(this).setTitle("New folder").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Create",(d,w)->{
            String name=input.getText().toString().trim();if(name.isEmpty())return;
            try{DocumentsContract.createDocument(getContentResolver(),currentUri,DocumentsContract.Document.MIME_TYPE_DIR,name);refresh();}
            catch(Exception e){toast("Could not create folder. Check write access.");}
        }).show();
    }
    private void showEntryMenu(Entry e){
        String[] actions=e.directory?new String[]{"Open","Rename","Delete"}:new String[]{"Open","Share","Rename","Delete","Details"};
        new AlertDialog.Builder(this).setTitle(e.name).setItems(actions,(d,w)->{
            String a=actions[w];if(a.equals("Open")){if(e.directory){currentUri=e.uri;search.setText("");refresh();}else openFile(e);}
            else if(a.equals("Share"))shareFile(e);else if(a.equals("Rename"))rename(e);else if(a.equals("Delete"))confirmDelete(e);else showDetails(e);
        }).show();
    }
    private void rename(Entry e){
        EditText input=new EditText(this);input.setSingleLine(true);input.setText(e.name);
        new AlertDialog.Builder(this).setTitle("Rename").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            try{DocumentsContract.renameDocument(getContentResolver(),e.uri,input.getText().toString().trim());refresh();}
            catch(Exception ex){toast("Rename failed. This storage provider may not support it.");}
        }).show();
    }
    private void confirmDelete(Entry e){
        new AlertDialog.Builder(this).setTitle("Delete "+e.name+"?").setMessage("This permanently deletes the selected item from this storage location.")
        .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{try{DocumentsContract.deleteDocument(getContentResolver(),e.uri);refresh();}catch(Exception ex){toast("Delete failed.");}}).show();
    }
    private void openFile(Entry e){
        try{String mime=e.mime==null||e.mime.equals("application/octet-stream")?"*/*":e.mime;
            Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(e.uri,mime);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);
        }catch(Exception ex){toast("No app can open this file type.");}
    }
    private void scanMusicLibrary(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.READ_MEDIA_AUDIO")!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{"android.permission.READ_MEDIA_AUDIO"},93);return;}
        if(Build.VERSION.SDK_INT<33&&checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE")!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE"},93);return;}
        new Thread(()->{
            ArrayList<Entry> found=new ArrayList<>();
            try{
                ArrayList<Uri> sources=new ArrayList<>();
                if(Build.VERSION.SDK_INT>=29){for(String volume:MediaStore.getExternalVolumeNames(this))sources.add(MediaStore.Audio.Media.getContentUri(volume));}
                else sources.add(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI);
                String[] cols={MediaStore.Audio.Media._ID,MediaStore.Audio.Media.TITLE,MediaStore.Audio.Media.MIME_TYPE,MediaStore.Audio.Media.SIZE};
                for(Uri source:sources){
                    Cursor c=getContentResolver().query(source,cols,null,null,MediaStore.Audio.Media.TITLE+" COLLATE NOCASE ASC");
                    if(c!=null){while(c.moveToNext()){
                        long id=c.getLong(0);String title=c.getString(1),mime=c.getString(2);long size=c.isNull(3)?0:c.getLong(3);
                        found.add(new Entry(ContentUris.withAppendedId(source,id),title==null?"Unknown track":title,mime==null?"audio/*":mime,false,size));
                    }c.close();}
                }
                Collections.sort(found,(a,b)->a.name.compareToIgnoreCase(b.name));
            }catch(Exception ex){runOnUiThread(()->toast("Music scan failed. Check media permission."));return;}
            runOnUiThread(()->{entries.clear();entries.addAll(found);categoryFilter="";selectPage("Files");pathText.setText("Music library · "+found.size()+" tracks");render("");if(found.isEmpty())toast("No music found. Check storage permissions.");else toast("Music scan complete · "+found.size()+" tracks.");});
        }).start();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==93){if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)scanMusicLibrary();else toast("Allow audio access to scan your music library.");}
        else if(request==REQ_WEB_MEDIA){
            webMediaPermissionDialogPending=false;
            finishPendingWebMediaRequests();
            if(pendingWebMediaRequests.isEmpty()&&results.length>0){
                boolean anyGranted=false;
                for(int result:results)if(result==android.content.pm.PackageManager.PERMISSION_GRANTED)anyGranted=true;
                if(!anyGranted)toast("Camera or microphone access was denied. Check Android App permissions and the camera/microphone privacy toggles.");
            }
        }else if(request==REQ_WEB_LOCATION){
            String origin=pendingGeoOrigin;GeolocationPermissions.Callback callback=pendingGeoCallback;
            pendingGeoCallback=null;pendingGeoOrigin=null;
            boolean granted=hasPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)||hasPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION);
            if(callback!=null){
                if(granted&&isWebOriginApproved("location_origins",origin))callback.invoke(origin,true,true);
                else if(granted)confirmWebsiteLocation(origin,callback);
                else{callback.invoke(origin,false,false);toast("Android location permission was not granted.");}
            }
        }
    }
    private void playAudio(Entry e){
        try{
            if(mediaPlayer!=null){mediaPlayer.stop();mediaPlayer.release();mediaPlayer=null;}
            mediaPlayer=MediaPlayer.create(this,e.uri);
            if(mediaPlayer==null){toast("This audio format could not be played.");return;}
            playerTitle.setText(e.name);playerBar.setVisibility(View.VISIBLE);
            mediaPlayer.setOnCompletionListener(mp->{playerToggle.setText("▶");});
            mediaPlayer.setOnErrorListener((mp,what,extra)->{toast("Audio playback failed.");playerToggle.setText("▶");return true;});
            mediaPlayer.start();playerToggle.setText("Ⅱ");
            showMusicNotification(e.name);
        }catch(Exception ex){toast("Unable to play this audio file.");}
    }
    private void togglePlayback(){
        if(mediaPlayer==null)return;
        try{if(mediaPlayer.isPlaying()){mediaPlayer.pause();playerToggle.setText("▶");}else{mediaPlayer.start();playerToggle.setText("Ⅱ");}}catch(Exception e){toast("Playback is unavailable.");}
    }
    private void showMusicNotification(String title){
        try{
            NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("nova_music","GRIMY MOVIES music",NotificationManager.IMPORTANCE_LOW));
            Intent open=new Intent(this,LauncherActivity.class);open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi=PendingIntent.getActivity(this,811,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
            Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"nova_music"):new Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("GRIMY MOVIES · Now playing").setContentText(title).setContentIntent(pi).setOngoing(true);
            nm.notify(811,b.build());
        }catch(Exception ignored){}
    }
    private void shareFile(Entry e){
        try{Intent i=new Intent(Intent.ACTION_SEND);i.setType(e.mime==null?"*/*":e.mime);i.putExtra(Intent.EXTRA_STREAM,e.uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Share file"));}
        catch(Exception ex){toast("Unable to share this file.");}
    }
    private void showDetails(Entry e){
        new AlertDialog.Builder(this).setTitle("File details").setMessage("Name: "+e.name+"\nType: "+(e.mime==null?"Unknown":e.mime)+"\nSize: "+formatSize(e.size)+"\nLocation: "+currentName).setPositiveButton("OK",null).show();
    }
    private void showMenu(){
        String[] items={"Check for app updates","Choose internal storage / SD card","Create folder","Storage settings","Music library · Scan now","Dave X Movies · Coming soon","About GRIMY MOVIES"};
        new AlertDialog.Builder(this).setTitle("GRIMY MOVIES").setItems(items,(d,w)->{
            if(w==0)updateManager.check(true);else if(w==1)chooseStorage();else if(w==2)createFolder();else if(w==3)showSettings();
            else if(w==4)scanMusicLibrary();else if(w==5)new AlertDialog.Builder(this).setTitle("DAVE X MOVIES").setMessage("COMING SOON\n\nFree-to-watch movies are coming to GRIMY MOVIES. Stay tuned for launch announcements and new titles.\n\nOnly licensed or authorised free-streaming titles will be offered.").setPositiveButton("Stay tuned",null).show();else if(w==6)new AlertDialog.Builder(this).setTitle("GRIMY MOVIES").setMessage("A native Android file manager.").setPositiveButton("OK",null).show();
        }).show();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onBackPressed(){
        if(movieCustomView!=null){if(movieCustomViewCallback!=null)movieCustomViewCallback.onCustomViewHidden();return;}
        if(movieWebView!=null&&movieWebView.getVisibility()==View.VISIBLE){
            if(movieWebView.canGoBack()){movieWebView.goBack();return;}
            showModeChooser();return;
        }
        super.onBackPressed();
    }
    @Override protected void onResume(){super.onResume();if(updateManager!=null)updateManager.resumeInstall();}
    @Override protected void onDestroy(){
        if(mediaPlayer!=null){try{mediaPlayer.release();}catch(Exception ignored){}mediaPlayer=null;}
        if(movieWebView!=null){movieWebView.stopLoading();movieWebView.setWebChromeClient(null);movieWebView.setWebViewClient(null);movieWebView.destroy();movieWebView=null;}
        for(PendingWebMediaRequest pending:pendingWebMediaRequests){try{pending.request.deny();}catch(Exception ignored){}}
        pendingWebMediaRequests.clear();
        if(pendingGeoCallback!=null){pendingGeoCallback.invoke(pendingGeoOrigin,false,false);pendingGeoCallback=null;}
        if(pendingFileChooser!=null){pendingFileChooser.onReceiveValue(null);pendingFileChooser=null;}
        try{CookieManager.getInstance().flush();}catch(Exception ignored){}
        try{((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(811);}catch(Exception ignored){}
        super.onDestroy();
    }
}
