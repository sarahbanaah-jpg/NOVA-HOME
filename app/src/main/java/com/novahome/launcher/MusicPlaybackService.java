package com.novahome.launcher;

import android.app.*;
import android.content.*;
import android.graphics.BitmapFactory;
import android.media.*;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.*;
import android.util.Log;

/** Foreground audio engine with Android media-session and lock-screen transport controls. */
public final class MusicPlaybackService extends Service {
    public static final String ACTION_PLAY="com.novahome.launcher.music.PLAY";
    public static final String ACTION_TOGGLE="com.novahome.launcher.music.TOGGLE";
    public static final String ACTION_NEXT="com.novahome.launcher.music.NEXT";
    public static final String ACTION_PREVIOUS="com.novahome.launcher.music.PREVIOUS";
    public static final String ACTION_STOP="com.novahome.launcher.music.STOP";
    public static final String EXTRA_URI="uri", EXTRA_TITLE="title", EXTRA_ARTIST="artist";
    private static final String CHANNEL="nexora_music_playback";
    private static volatile MusicPlaybackService instance;
    private MediaPlayer player;
    private MediaSession session;
    private String trackTitle="NEXORA Music", trackArtist="Ready to play";
    private Uri trackUri;
    private boolean prepared=false, resumeOnFocusGain=false;
    private AudioManager audioManager;
    private boolean noisyRegistered=false;
    private AudioFocusRequest focusRequest;
    private final AudioManager.OnAudioFocusChangeListener focusListener=change->{if(change==AudioManager.AUDIOFOCUS_GAIN){if(resumeOnFocusGain){resumeOnFocusGain=false;resume();}else if(player!=null)player.setVolume(1f,1f);}else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){if(player!=null&&player.isPlaying())player.setVolume(0.25f,0.25f);}else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){resumeOnFocusGain=isPlaying();pause();}else if(change==AudioManager.AUDIOFOCUS_LOSS){resumeOnFocusGain=false;pause();}};
    private final BroadcastReceiver noisyReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){pause();}};

    public static boolean available(){return instance!=null;}
    public static boolean isPlaying(){MusicPlaybackService s=instance;return s!=null&&s.player!=null&&s.prepared&&s.player.isPlaying();}
    public static int duration(){MusicPlaybackService s=instance;try{return s!=null&&s.player!=null&&s.prepared?s.player.getDuration():0;}catch(Exception e){return 0;}}
    public static int position(){MusicPlaybackService s=instance;try{return s!=null&&s.player!=null&&s.prepared?s.player.getCurrentPosition():0;}catch(Exception e){return 0;}}
    public static String currentUri(){MusicPlaybackService s=instance;return s==null||s.trackUri==null?null:s.trackUri.toString();}
    public static String currentTitle(){MusicPlaybackService s=instance;return s==null?null:s.trackTitle;}
    public static String currentArtist(){MusicPlaybackService s=instance;return s==null?null:s.trackArtist;}
    public static void seekTo(int ms){MusicPlaybackService s=instance;try{if(s!=null&&s.player!=null&&s.prepared)s.player.seekTo(ms);}catch(Exception ignored){}}
    public static void command(Context c,String action){Intent i=new Intent(c,MusicPlaybackService.class).setAction(action);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}
    @Override public void onCreate(){super.onCreate();instance=this;audioManager=(AudioManager)getSystemService(AUDIO_SERVICE);IntentFilter noisyFilter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);if(Build.VERSION.SDK_INT>=33)registerReceiver(noisyReceiver,noisyFilter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisyReceiver,noisyFilter);noisyRegistered=true;createChannel();session=new MediaSession(this,"NEXORA-Music");session.setCallback(new MediaSession.Callback(){
        @Override public void onPlay(){resume();}
        @Override public void onPause(){pause();}
        @Override public void onSkipToNext(){sendTransport(ACTION_NEXT);}
        @Override public void onSkipToPrevious(){sendTransport(ACTION_PREVIOUS);}
        @Override public void onStop(){stopPlayback();}
        @Override public void onSeekTo(long pos){seekTo((int)pos);}
    });session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);session.setActive(true);}
    private void sendTransport(String action){sendBroadcast(new Intent("com.novahome.launcher.music.TRANSPORT").putExtra("action",action));}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null)return START_NOT_STICKY;
        String action=intent.getAction();
        if(ACTION_PLAY.equals(action)){String raw=intent.getStringExtra(EXTRA_URI);if(raw!=null)startTrack(Uri.parse(raw),intent.getStringExtra(EXTRA_TITLE),intent.getStringExtra(EXTRA_ARTIST));}
        else if(ACTION_TOGGLE.equals(action)){if(isPlaying())pause();else resume();}
        else if(ACTION_NEXT.equals(action)||ACTION_PREVIOUS.equals(action)){sendBroadcast(new Intent("com.novahome.launcher.music.TRANSPORT").putExtra("action",action));}
        else if(ACTION_STOP.equals(action))stopPlayback();
        updateNotification();return START_NOT_STICKY;
    }
    private void startTrack(Uri uri,String title,String artist){
        releasePlayer();trackUri=uri;trackTitle=title==null?"Unknown track":title;trackArtist=artist==null?"Unknown artist":artist;prepared=false;
        try{if(!requestAudioFocus()){stopPlayback();return;}player=new MediaPlayer();player.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());player.setDataSource(this,uri);player.setOnPreparedListener(mp->{prepared=true;mp.start();updateSession();updateNotification();});player.setOnCompletionListener(mp->{PlaybackState state=new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,mp.getDuration(),1f).build();session.setPlaybackState(state);sendBroadcast(new Intent("com.novahome.launcher.music.TRANSPORT").putExtra("action","completed"));});player.setOnErrorListener((mp,what,extra)->{stopPlayback();return true;});startForeground(7,notification());player.prepareAsync();updateSession();}
        catch(Exception e){Log.e("NEXORA-Music","Unable to play track",e);stopPlayback();}
    }
    private boolean requestAudioFocus(){if(audioManager==null)return true;AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();if(Build.VERSION.SDK_INT>=26){focusRequest=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs).setOnAudioFocusChangeListener(focusListener).setWillPauseWhenDucked(false).build();return audioManager.requestAudioFocus(focusRequest)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;}return audioManager.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;}
    private void abandonAudioFocus(){if(audioManager==null)return;if(Build.VERSION.SDK_INT>=26&&focusRequest!=null)audioManager.abandonAudioFocusRequest(focusRequest);else audioManager.abandonAudioFocus(focusListener);}
    private void resume(){try{if(player!=null&&prepared&&!player.isPlaying()){if(requestAudioFocus())player.start();}updateSession();updateNotification();}catch(Exception ignored){}}
    private void pause(){try{if(player!=null&&prepared&&player.isPlaying())player.pause();updateSession();updateNotification();}catch(Exception ignored){}}
    private void stopPlayback(){releasePlayer();abandonAudioFocus();if(session!=null){session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,0,0).build());session.setMetadata(null);}stopForeground(true);stopSelf();}
    private void releasePlayer(){if(player!=null){try{player.stop();}catch(Exception ignored){}try{player.release();}catch(Exception ignored){}player=null;}prepared=false;}
    private void updateSession(){if(session==null)return;long actions=PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_STOP;int state=isPlaying()?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED;long pos=position();session.setPlaybackState(new PlaybackState.Builder().setActions(actions).setState(state,pos,1f).build());session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,trackTitle).putString(MediaMetadata.METADATA_KEY_ARTIST,trackArtist).putLong(MediaMetadata.METADATA_KEY_DURATION,duration()).build());}
    private void createChannel(){if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel(CHANNEL,"Music playback",NotificationManager.IMPORTANCE_LOW);c.setDescription("Playback controls for NEXORA Music");c.setShowBadge(false);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}}
    private PendingIntent action(String a,int request){Intent i=new Intent(this,MusicPlaybackService.class).setAction(a);return PendingIntent.getService(this,request,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    private Notification notification(){boolean playing=isPlaying();Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(trackTitle).setContentText(trackArtist).setOngoing(playing).setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous,"Previous",action(ACTION_PREVIOUS,1)).build()).addAction(new Notification.Action.Builder(playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,playing?"Pause":"Play",action(ACTION_TOGGLE,2)).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next,"Next",action(ACTION_NEXT,3)).build());if(session!=null)b.setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2));return b.build();}
    private void updateNotification(){if(player!=null) {updateSession();((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(7,notification());}}
    @Override public void onTaskRemoved(Intent rootIntent){if(!isPlaying())stopPlayback();super.onTaskRemoved(rootIntent);}
    @Override public void onDestroy(){releasePlayer();if(session!=null){session.setActive(false);session.release();}if(noisyRegistered){try{unregisterReceiver(noisyReceiver);}catch(Exception ignored){}noisyRegistered=false;}abandonAudioFocus();instance=null;super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}