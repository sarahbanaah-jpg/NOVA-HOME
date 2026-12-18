package com.novahome.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Premium local music experience for NEXORA. */
public final class MusicPlayerActivity extends Activity {
    private static final int BG=0xFF070610, PANEL=0xFF171326, PINK=0xFFFF5CB8, VIOLET=0xFF9B75FF, MUTED=0xFFB7AEC9;
    private static final int AUDIO_PERMISSION=7301, NOTIFICATION_PERMISSION=7302;
    private final ArrayList<Track> library=new ArrayList<>(), queue=new ArrayList<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean receiverRegistered=false;
    private final BroadcastReceiver transportReceiver=new BroadcastReceiver(){@Override public void onReceive(Context context,Intent intent){String action=intent.getStringExtra("action");if(MusicPlaybackService.ACTION_NEXT.equals(action))nextTrack();else if(MusicPlaybackService.ACTION_PREVIOUS.equals(action))playAt(Math.max(0,current-1));else if("completed".equals(action)){if(repeat)playAt(current);else nextTrack();}}};
    private int current=-1;
    private boolean shuffle=false, repeat=false, dragging=false;
    private LinearLayout root, trackList;
    private TextView title, artist, playButton, timeLabel, durationLabel, countLabel;
    private SeekBar seek;
    private EditText search;
    private Nexora3DVisualizer visualizer;
    private SharedPreferences saved;
    private final Runnable ticker=new Runnable(){@Override public void run(){updateProgress();handler.postDelayed(this,500);}};

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        saved=getSharedPreferences("nexora_music",MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        buildScreen();
        IntentFilter transport=new IntentFilter("com.novahome.launcher.music.TRANSPORT");
        if(Build.VERSION.SDK_INT>=33)registerReceiver(transportReceiver,transport,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(transportReceiver,transport);
        receiverRegistered=true;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&hasAudioPermission())requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATION_PERMISSION);
        if(hasAudioPermission())scanLibrary(); else requestAudioPermission();
    }

    private boolean hasAudioPermission(){
        if(Build.VERSION.SDK_INT>=33)return checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO)==PackageManager.PERMISSION_GRANTED;
        return Build.VERSION.SDK_INT<23||checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED;
    }
    private void requestAudioPermission(){
        if(Build.VERSION.SDK_INT<23)return;
        java.util.ArrayList<String> missing=new java.util.ArrayList<>();
        String audio=Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_AUDIO:Manifest.permission.READ_EXTERNAL_STORAGE;
        if(checkSelfPermission(audio)!=PackageManager.PERMISSION_GRANTED)missing.add(audio);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)missing.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!missing.isEmpty())requestPermissions(missing.toArray(new String[0]),AUDIO_PERMISSION);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==AUDIO_PERMISSION){if(hasAudioPermission())scanLibrary();else showEmpty("Allow music access to browse songs stored on your phone.");}
    }

    private void buildScreen(){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(14),dp(18),dp(24));root.setBackgroundColor(BG);
        ScrollView pageScroll=new ScrollView(this);pageScroll.setFillViewport(true);pageScroll.setClipToPadding(false);pageScroll.setVerticalScrollBarEnabled(false);pageScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);pageScroll.addView(root,new ScrollView.LayoutParams(-1,-2));setContentView(pageScroll);
        TextView back=text("‹  NEXORA",14,VIOLET,true);back.setGravity(Gravity.CENTER_VERTICAL);root.addView(back,new LinearLayout.LayoutParams(-1,dp(36)));back.setOnClickListener(v->finish());
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView name=text("Your soundtrack",25,Color.WHITE,true);heading.addView(name,new LinearLayout.LayoutParams(0,-2,1f));
        TextView tag=chip("NEXORA  ·  MUSIC");heading.addView(tag,margin(112,dp(32),0,0));root.addView(heading);
        root.addView(text("A calmer space for everything you love to hear.",12,MUTED,false),margin(-1,-2,5,12));
        LinearLayout stage=new LinearLayout(this);stage.setOrientation(LinearLayout.VERTICAL);stage.setGravity(Gravity.CENTER);
        stage.setPadding(dp(14),dp(12),dp(14),dp(12));stage.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xFF30204A,0xFF171326,0xFF10101B}));
        stage.setElevation(dp(3));root.addView(stage,margin(-1,dp(182),0,12));
        visualizer=new Nexora3DVisualizer(this);stage.addView(visualizer,new LinearLayout.LayoutParams(-1,dp(150)));
        TextView live=text("✦   LIVE VISUALIZER",10,0xFFD8B7FF,true);live.setGravity(Gravity.CENTER);stage.addView(live);
        LinearLayout now=new LinearLayout(this);now.setOrientation(LinearLayout.VERTICAL);now.setGravity(Gravity.CENTER);
        title=text("Choose a song",20,Color.WHITE,true);artist=text("Your local music library",12,MUTED,false);now.addView(title);now.addView(artist,margin(-1,-2,4,0));root.addView(now,margin(-1,-2,0,12));
        seek=new SeekBar(this);seek.setMax(1000);root.addView(seek,margin(-1,dp(28),0,0));
        LinearLayout times=new LinearLayout(this);times.setGravity(Gravity.CENTER_VERTICAL);timeLabel=text("0:00",11,MUTED,false);durationLabel=text("0:00",11,MUTED,false);times.addView(timeLabel,new LinearLayout.LayoutParams(0,dp(22),1));times.addView(durationLabel);root.addView(times);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){if(user&&MusicPlaybackService.duration()>0)timeLabel.setText(format(MusicPlaybackService.duration()*p/1000));}public void onStartTrackingTouch(SeekBar b){dragging=true;}public void onStopTrackingTouch(SeekBar b){dragging=false;if(MusicPlaybackService.duration()>0)MusicPlaybackService.seekTo(MusicPlaybackService.duration()*b.getProgress()/1000);}});
        LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER);controls.setPadding(0,dp(8),0,dp(12));
        TextView shuffleButton=control("⤨"),previous=control("◀"),play=control("▶"),next=control("▶"),repeatButton=control("↻");
        play.setTextSize(22);play.setTextColor(Color.WHITE);play.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{PINK,VIOLET}));play.setElevation(dp(5));
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(58),dp(54));pp.setMargins(dp(7),0,dp(7),0);play.setLayoutParams(pp);
        controls.addView(shuffleButton);controls.addView(previous);controls.addView(play);controls.addView(next);controls.addView(repeatButton);root.addView(controls);
        playButton=play;shuffleButton.setOnClickListener(v->{shuffle=!shuffle;shuffleButton.setTextColor(shuffle?PINK:Color.WHITE);});repeatButton.setOnClickListener(v->{repeat=!repeat;repeatButton.setTextColor(repeat?PINK:Color.WHITE);});
        previous.setOnClickListener(v->playAt(Math.max(0,current-1)));next.setOnClickListener(v->nextTrack());play.setOnClickListener(v->togglePlayback());
        LinearLayout libraryHeader=new LinearLayout(this);libraryHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView libraryTitle=text("YOUR LIBRARY",12,PINK,true);libraryHeader.addView(libraryTitle,new LinearLayout.LayoutParams(0,dp(36),1));
        countLabel=text("0 TRACKS",10,MUTED,true);libraryHeader.addView(countLabel);TextView playlists=chip("PLAYLISTS");libraryHeader.addView(playlists,margin(84,dp(32),8,0));playlists.setOnClickListener(v->showPlaylists());root.addView(libraryHeader);
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(0xFF8D849F);search.setHint("⌕   Search your music");search.setTextSize(14);search.setPadding(dp(15),0,dp(15),0);search.setBackground(panel());root.addView(search,margin(-1,dp(48),0,9));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){renderTracks(s.toString());}public void afterTextChanged(Editable e){}});
        trackList=new LinearLayout(this);trackList.setOrientation(LinearLayout.VERTICAL);trackList.setPadding(0,dp(2),0,dp(18));root.addView(trackList,new LinearLayout.LayoutParams(-1,-2));
    }

    private void scanLibrary(){
        library.clear();String[] cols={MediaStore.Audio.Media._ID,MediaStore.Audio.Media.TITLE,MediaStore.Audio.Media.ARTIST,MediaStore.Audio.Media.ALBUM};
        try(Cursor c=getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,cols,MediaStore.Audio.Media.IS_MUSIC+"!=0",null,MediaStore.Audio.Media.TITLE+" COLLATE NOCASE ASC")){
            if(c!=null)while(c.moveToNext()){long id=c.getLong(0);String t=value(c,1,"Unknown track"),a=value(c,2,"Unknown artist"),album=value(c,3,"");Uri uri=ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,id);library.add(new Track(uri,t,a,album));}
        }catch(Exception e){showEmpty("Couldn't scan music: "+e.getMessage());return;}
        countLabel.setText(library.size()+" TRACKS");renderTracks("");
        String active=MusicPlaybackService.currentUri();if(active!=null){for(int i=0;i<library.size();i++)if(library.get(i).uri.toString().equals(active)){current=i;title.setText(MusicPlaybackService.currentTitle());artist.setText(MusicPlaybackService.currentArtist());break;}}
        if(library.isEmpty())showEmpty("No music found yet. Add audio files to your phone and scan again.");
    }
    private String value(Cursor c,int index,String fallback){String v=c.getString(index);return v==null||v.trim().isEmpty()?fallback:v;}
    private void showEmpty(String message){trackList.removeAllViews();TextView t=text(message,13,MUTED,false);t.setPadding(dp(10),dp(18),dp(10),dp(18));trackList.addView(t);TextView rescan=chip("SCAN AGAIN");trackList.addView(rescan,margin(-1,dp(44),0,8));rescan.setOnClickListener(v->{if(hasAudioPermission())scanLibrary();else requestAudioPermission();});}
    private void renderTracks(String query){
        if(trackList==null)return;trackList.removeAllViews();String q=query.toLowerCase(Locale.ROOT);int shown=0;
        for(int i=0;i<library.size();i++){Track t=library.get(i);if(!q.isEmpty()&&!t.title.toLowerCase(Locale.ROOT).contains(q)&&!t.artist.toLowerCase(Locale.ROOT).contains(q))continue;final int index=i;
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(9),dp(10),dp(9));row.setBackground(panel());row.setOrientation(LinearLayout.HORIZONTAL);
            TextView art=text("♫",21,shown%2==0?PINK:VIOLET,true);art.setGravity(Gravity.CENTER);art.setBackground(artwork());row.addView(art,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout meta=new LinearLayout(this);meta.setOrientation(LinearLayout.VERTICAL);meta.setPadding(dp(10),0,dp(4),0);meta.addView(text(t.title,13,Color.WHITE,true));meta.addView(text(t.artist,11,MUTED,false));row.addView(meta,new LinearLayout.LayoutParams(0,-2,1));
            TextView fav=text(saved.getStringSet("favourites",Collections.<String>emptySet()).contains(t.uri.toString())?"♥":"♡",21,PINK,true);row.addView(fav);fav.setContentDescription("Toggle favourite");
            fav.setOnClickListener(v->toggleFavourite(t,fav));row.setOnClickListener(v->playAt(index));row.setOnLongClickListener(v->{showTrackActions(t);return true;});trackList.addView(row,margin(-1,-2,0,7));shown++;
        }
        if(shown==0)trackList.addView(text(library.isEmpty()?"Scan your phone to find music.":"No matching songs.",12,MUTED,false),margin(-1,-2,8,8));
    }

    private java.util.Set<String> playlistNames(){return new java.util.HashSet<>(saved.getStringSet("playlist_names",Collections.<String>emptySet()));}
    private void savePlaylistNames(java.util.Set<String> names){saved.edit().putStringSet("playlist_names",names).apply();}
    private void showPlaylists(){
        java.util.ArrayList<String> names=new java.util.ArrayList<>(playlistNames());Collections.sort(names);
        String[] items=new String[names.size()+1];items[0]="＋  Create playlist";for(int i=0;i<names.size();i++)items[i+1]=names.get(i);
        new android.app.AlertDialog.Builder(this).setTitle("YOUR PLAYLISTS").setItems(items,(d,which)->{if(which==0)createPlaylist();else managePlaylist(names.get(which-1));}).setNegativeButton("CLOSE",null).show();
    }
    private void createPlaylist(){
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Playlist name");
        new android.app.AlertDialog.Builder(this).setTitle("NEW PLAYLIST").setView(input).setNegativeButton("CANCEL",null).setPositiveButton("CREATE",(d,w)->{
            String name=input.getText().toString().trim();if(name.isEmpty()){toast("Enter a playlist name.");return;}
            java.util.Set<String> names=playlistNames();if(names.contains(name)){toast("That playlist already exists.");return;}names.add(name);savePlaylistNames(names);saved.edit().putStringSet("playlist_"+name,new java.util.HashSet<String>()).apply();toast("Playlist created.");
        }).show();
    }
    private void managePlaylist(String name){
        new android.app.AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"Play playlist","Rename","Delete"},(d,w)->{
            if(w==0){java.util.Set<String> ids=saved.getStringSet("playlist_"+name,Collections.<String>emptySet());queue.clear();int first=-1;for(int i=0;i<library.size();i++)if(ids.contains(library.get(i).uri.toString())){if(first<0)first=i;else queue.add(library.get(i));}if(first>=0)playAt(first);else toast("No available tracks in this playlist.");}
            else if(w==1){EditText input=new EditText(this);input.setText(name);new android.app.AlertDialog.Builder(this).setTitle("RENAME PLAYLIST").setView(input).setNegativeButton("CANCEL",null).setPositiveButton("SAVE",(x,y)->{String next=input.getText().toString().trim();if(next.isEmpty()||next.equals(name))return;java.util.Set<String> names=playlistNames();names.remove(name);names.add(next);savePlaylistNames(names);saved.edit().putStringSet("playlist_"+next,new java.util.HashSet<>(saved.getStringSet("playlist_"+name,Collections.<String>emptySet()))).remove("playlist_"+name).apply();toast("Playlist renamed.");}).show();}
            else{java.util.Set<String> names=playlistNames();names.remove(name);savePlaylistNames(names);saved.edit().remove("playlist_"+name).apply();toast("Playlist deleted.");}
        }).show();
    }
    private void showTrackActions(Track track){
        new android.app.AlertDialog.Builder(this).setTitle(track.title).setItems(new String[]{"Add to queue","Add to playlist"},(d,w)->{
            if(w==0){queue.add(track);toast("Added to queue ("+queue.size()+").");}
            else{java.util.ArrayList<String> names=new java.util.ArrayList<>(playlistNames());if(names.isEmpty()){createPlaylist();return;}String[] labels=names.toArray(new String[0]);new android.app.AlertDialog.Builder(this).setTitle("ADD TO PLAYLIST").setItems(labels,(x,y)->{java.util.Set<String> ids=new java.util.HashSet<>(saved.getStringSet("playlist_"+labels[y],Collections.<String>emptySet()));ids.add(track.uri.toString());saved.edit().putStringSet("playlist_"+labels[y],ids).apply();toast("Added to "+labels[y]);}).show();}
        }).show();
    }

    private void toggleFavourite(Track t,TextView view){java.util.Set<String> fav=new java.util.HashSet<>(saved.getStringSet("favourites",Collections.<String>emptySet()));if(!fav.add(t.uri.toString()))fav.remove(t.uri.toString());saved.edit().putStringSet("favourites",fav).apply();view.setText(fav.contains(t.uri.toString())?"♥":"♡");}
    private void playAt(int index){
        if(index<0||index>=library.size())return;
        current=index;Track t=library.get(index);
        Intent i=new Intent(this,MusicPlaybackService.class).setAction(MusicPlaybackService.ACTION_PLAY);
        i.putExtra(MusicPlaybackService.EXTRA_URI,t.uri.toString());
        i.putExtra(MusicPlaybackService.EXTRA_TITLE,t.title);
        i.putExtra(MusicPlaybackService.EXTRA_ARTIST,t.artist);
        try{if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
            title.setText(t.title);artist.setText(t.artist+"  •  "+t.album);playButton.setText("Ⅱ");
            durationLabel.setText("…");seek.setProgress(0);visualizer.setPlaying(true);
            handler.removeCallbacks(ticker);handler.post(ticker);
        }catch(Exception e){toast("Playback couldn't start: "+e.getMessage());}
    }
    private void nextTrack(){if(!queue.isEmpty()){Track queued=queue.remove(0);for(int i=0;i<library.size();i++)if(library.get(i).uri.equals(queued.uri)){playAt(i);return;}}if(library.isEmpty())return;int n;if(shuffle){n=new Random().nextInt(library.size());if(library.size()>1&&n==current)n=(n+1)%library.size();}else n=(current+1)%library.size();playAt(n);}
    private void togglePlayback(){if(current<0){if(!library.isEmpty())playAt(0);return;}MusicPlaybackService.command(this,MusicPlaybackService.ACTION_TOGGLE);handler.postDelayed(()->{boolean playing=MusicPlaybackService.isPlaying();playButton.setText(playing?"Ⅱ":"▶");visualizer.setPlaying(playing);},180);}
    private void updateProgress(){int d=MusicPlaybackService.duration(),p=MusicPlaybackService.position();if(d>0){if(!dragging){seek.setProgress(p*1000/d);timeLabel.setText(format(p));}durationLabel.setText(format(d));}boolean playing=MusicPlaybackService.isPlaying();if(current>=0){playButton.setText(playing?"Ⅱ":"▶");visualizer.setPlaying(playing);}}
    private String format(int ms){int sec=Math.max(0,ms/1000);return String.format(Locale.US,"%d:%02d",sec/60,sec%60);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}

    private TextView control(String s){TextView t=text(s,19,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setBackground(panel());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(46),dp(46));p.setMargins(dp(4),0,dp(4),0);t.setLayoutParams(p);return t;}
    private TextView chip(String s){TextView t=text(s,11,PINK,true);t.setGravity(Gravity.CENTER);t.setBackground(panel());return t;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD);return t;}
    private android.graphics.drawable.GradientDrawable panel(){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xFF201832,0xFF11101D});d.setCornerRadius(dp(16));d.setStroke(dp(1),0x554E3D70);return d;}
    private android.graphics.drawable.GradientDrawable artwork(){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xFFFF72C4,0xFF7A5BDA,0xFF25203B});d.setCornerRadius(dp(12));return d;}
    private LinearLayout.LayoutParams margin(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    @Override protected void onResume(){super.onResume();if(visualizer!=null)visualizer.onResume();handler.post(ticker);if(visualizer!=null)visualizer.setPlaying(MusicPlaybackService.isPlaying());}
    @Override protected void onPause(){handler.removeCallbacks(ticker);if(visualizer!=null){visualizer.setPlaying(false);visualizer.onPause();}super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(receiverRegistered){unregisterReceiver(transportReceiver);receiverRegistered=false;}super.onDestroy();}

    private static final class Track{final Uri uri;final String title,artist,album;Track(Uri u,String t,String a,String b){uri=u;title=t;artist=a;album=b;}}
}
