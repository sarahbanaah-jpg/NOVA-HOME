package com.novahome.launcher;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import java.text.DecimalFormat;
import java.util.*;

public class LauncherActivity extends Activity {
    private static final int PICK_STORAGE=41;
    private static final int BG=0xFF07070D, SURFACE=0xFF151321, VIOLET=0xFF9B78FF, MUTED=0xFFAAA5BD;
    private static final String PREFS="nova_files", TREE="tree_uri";
    private Uri treeUri, currentUri;
    private String currentName="Storage";
    private LinearLayout root, list;
    private EditText search;
    private TextView pathText, storageText, emptyText;
    private final ArrayList<Entry> entries=new ArrayList<>();
    private UpdateManager updateManager;
    private static class Entry {
        Uri uri; String name,mime; boolean directory; long size;
        Entry(Uri u,String n,String m,boolean d,long s){uri=u;name=n;mime=m;directory=d;size=s;}
    }

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        String saved=getSharedPreferences(PREFS,0).getString(TREE,null);
        if(saved!=null){treeUri=Uri.parse(saved);currentUri=DocumentsContract.buildDocumentUriUsingTree(treeUri,rootDocumentId(treeUri));}
        buildShell();
        updateManager=new UpdateManager(this,new UpdateManager.Listener(){
            public void onMessage(String message){toast(message);}
            public void onUpdateAvailable(String version,String notes,Runnable download){
                new AlertDialog.Builder(LauncherActivity.this).setTitle("NOVA FILES update "+version+" available")
                    .setMessage(notes).setNegativeButton("Later",null).setPositiveButton("Download update",(d,w)->download.run()).show();
            }
        });
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},92);
        if(treeUri==null) chooseStorage(); else refresh();
        updateManager.showWhatsNewIfNeeded();
        new Handler(Looper.getMainLooper()).postDelayed(()->updateManager.check(false),1800);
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
        root=vertical();root.setPadding(dp(18),dp(14),dp(18),dp(12));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF100D1D,BG,0xFF17102A});
        root.setBackground(bg);setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout brand=vertical();
        brand.addView(text("NOVA FILES",22,Color.WHITE,true));
        brand.addView(text("Your space. Under control.",11,MUTED,false));
        top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView menu=action("•••");top.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(44)));
        menu.setOnClickListener(v->showMenu());root.addView(top);
        LinearLayout storage=vertical();storage.setPadding(dp(16),dp(14),dp(16),dp(14));
        storage.setBackground(panel(0x553D2D68,0x668F72E8,22));
        storage.addView(text("STORAGE OVERVIEW",10,0xFFCFC2FF,true));
        storageText=text("Choose a storage location to get started",13,Color.WHITE,false);
        LinearLayout.LayoutParams stp=new LinearLayout.LayoutParams(-1,-2);stp.topMargin=dp(7);storage.addView(storageText,stp);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=dp(18);root.addView(storage,sp);
        LinearLayout tools=new LinearLayout(this);tools.setGravity(Gravity.CENTER_VERTICAL);tools.setPadding(0,dp(14),0,dp(8));
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(MUTED);
        search.setHint("Search files and folders");search.setTextSize(14);search.setPadding(dp(15),0,dp(15),0);
        search.setBackground(panel(0x331F1F2F,0x557E6AC0,25));
        tools.addView(search,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView add=action("+");LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(dp(48),dp(48));ap.leftMargin=dp(9);tools.addView(add,ap);
        add.setOnClickListener(v->createFolder());root.addView(tools);
        LinearLayout loc=new LinearLayout(this);loc.setGravity(Gravity.CENTER_VERTICAL);
        pathText=text("Storage",13,0xFFD9D2EC,true);loc.addView(pathText,new LinearLayout.LayoutParams(0,dp(40),1));
        TextView change= text("CHANGE",10,0xFFBFAAFF,true);change.setGravity(Gravity.CENTER);loc.addView(change,new LinearLayout.LayoutParams(dp(68),dp(40)));
        change.setOnClickListener(v->chooseStorage());root.addView(loc);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        list=vertical();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bottom=new LinearLayout(this);bottom.setGravity(Gravity.CENTER_VERTICAL);bottom.setPadding(dp(14),dp(11),dp(14),dp(11));
        bottom.setBackground(panel(0x442B2342,0x557F6BC0,24));
        TextView back=text("‹  Back",13,Color.WHITE,true);bottom.addView(back,new LinearLayout.LayoutParams(0,dp(38),1));back.setOnClickListener(v->goParent());
        TextView refresh=text("↻  Refresh",13,0xFFD8C8FF,true);refresh.setGravity(Gravity.CENTER);bottom.addView(refresh);refresh.setOnClickListener(v->refresh());
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);bp.topMargin=dp(10);root.addView(bottom,bp);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){render(s.toString());}
            public void afterTextChanged(Editable e){}
        });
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
        for(Entry e:entries){if(!e.name.toLowerCase(Locale.ROOT).contains(q))continue;count++;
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
    private void shareFile(Entry e){
        try{Intent i=new Intent(Intent.ACTION_SEND);i.setType(e.mime==null?"*/*":e.mime);i.putExtra(Intent.EXTRA_STREAM,e.uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Share file"));}
        catch(Exception ex){toast("Unable to share this file.");}
    }
    private void showDetails(Entry e){
        new AlertDialog.Builder(this).setTitle("File details").setMessage("Name: "+e.name+"\nType: "+(e.mime==null?"Unknown":e.mime)+"\nSize: "+formatSize(e.size)+"\nLocation: "+currentName).setPositiveButton("OK",null).show();
    }
    private void showMenu(){
        String[] items={"Check for app updates","Choose internal storage / SD card","Create folder","Storage settings","About NOVA FILES"};
        new AlertDialog.Builder(this).setTitle("NOVA FILES").setItems(items,(d,w)->{
            if(w==0)updateManager.check(true);else if(w==1)chooseStorage();else if(w==2)createFolder();else if(w==3){try{startActivity(new Intent("android.settings.INTERNAL_STORAGE_SETTINGS"));}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}}
            else new AlertDialog.Builder(this).setTitle("NOVA FILES").setMessage("A native Android file manager. Storage access is granted by you through Android's system folder picker.").setPositiveButton("OK",null).show();
        }).show();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onBackPressed(){if(treeUri!=null&&!DocumentsContract.getDocumentId(currentUri).equals(rootDocumentId(treeUri)))goParent();else super.onBackPressed();}
    @Override protected void onResume(){super.onResume();if(updateManager!=null)updateManager.resumeInstall();}
    @Override protected void onDestroy(){super.onDestroy();}
}
