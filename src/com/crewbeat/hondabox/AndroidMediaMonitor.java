package com.crewbeat.hondabox;

import android.app.PendingIntent;
import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import java.util.*;

/** Event-driven metadata shared by the existing track and vehicle-volume overlays. */
public final class AndroidMediaMonitor {
    private static AndroidMediaMonitor instance;
    private static volatile AndroidTrack current=AndroidTrack.EMPTY;
    private final Context context;
    private final MediaSessionManager manager;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Map<MediaSession.Token,Watch> watches=new LinkedHashMap<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions=this::sessions;
    private MediaController selected;
    private boolean stopped, initialized;
    private long activationSequence;

    private AndroidMediaMonitor(Context c){context=c.getApplicationContext();manager=(MediaSessionManager)c.getSystemService(Context.MEDIA_SESSION_SERVICE);}
    public static AndroidTrack current(){return current;}
    public static void refresh(Context c){
        if(Looper.myLooper()!=Looper.getMainLooper()){new Handler(Looper.getMainLooper()).post(()->refresh(c));return;}
        if(!ProbeState.INSTANCE.overlaySnapshot().running||!AndroidMediaSettings.enabled(c)||!AndroidMediaSettings.access(c)){stop();return;}
        if(instance!=null)return;
        AndroidMediaMonitor next=new AndroidMediaMonitor(c);instance=next;
        try{
            ComponentName component=new ComponentName(c,AndroidMediaListener.class);
            next.manager.addOnActiveSessionsChangedListener(next.sessions,component,next.ui);
            next.sessions(next.manager.getActiveSessions(component));
        }catch(RuntimeException e){stop();ProbeState.INSTANCE.log("ANDROID METADATA: session access unavailable ("+e.getClass().getSimpleName()+")");}
    }
    public static void stop(){
        if(Looper.myLooper()!=Looper.getMainLooper()){new Handler(Looper.getMainLooper()).post(AndroidMediaMonitor::stop);return;}
        AndroidMediaMonitor old=instance;instance=null;current=AndroidTrack.EMPTY;
        if(old==null)return;old.stopped=true;
        try{old.manager.removeOnActiveSessionsChangedListener(old.sessions);}catch(RuntimeException ignored){}
        for(Watch w:old.watches.values())w.close();old.watches.clear();old.selected=null;
    }

    private final class Watch extends MediaController.Callback {
        final MediaController controller;
        MediaMetadata metadata;
        PlaybackState playback;
        long activated;
        boolean closed;
        Watch(MediaController c){controller=c;}
        void seed(long discovery){
            // Register first: metadata published between a pre-registration read
            // and registerCallback would otherwise be missed indefinitely.
            metadata=controller.getMetadata();playback=controller.getPlaybackState();
            activated=playing(playback)?discovery:0;
        }
        void close(){closed=true;try{controller.unregisterCallback(this);}catch(RuntimeException ignored){}}
        @Override public void onMetadataChanged(MediaMetadata next){if(closed||stopped)return;metadata=next;publish();}
        @Override public void onPlaybackStateChanged(PlaybackState next){
            if(closed||stopped)return;
            // Position/seek callbacks are not new playback intent. Only an actual
            // transition into playing may take ownership from another playing app.
            if(!playing(playback)&&playing(next))activated=++activationSequence;
            playback=next;publish();
        }
        @Override public void onSessionDestroyed(){if(closed||stopped)return;watches.remove(controller.getSessionToken());close();publish();}
    }
    private void sessions(List<MediaController> controllers){
        if(stopped)return;
        Map<MediaSession.Token,Watch> ordered=new LinkedHashMap<>();
        long discovery=initialized?++activationSequence:0;
        // Android supplies priority order. Retain it for equally ranked sessions
        // discovered together, especially when attaching to existing playback.
        if(controllers!=null)for(MediaController controller:controllers){
            MediaSession.Token token=controller.getSessionToken();Watch watch=watches.get(token);
            if(watch==null){watch=new Watch(controller);try{controller.registerCallback(watch,ui);watch.seed(discovery);}catch(RuntimeException ignored){watch.close();continue;}}
            ordered.put(token,watch);
        }
        for(Map.Entry<MediaSession.Token,Watch> old:watches.entrySet())if(!ordered.containsKey(old.getKey()))old.getValue().close();
        watches.clear();watches.putAll(ordered);initialized=true;publish();
    }
    private static boolean playing(PlaybackState state){
        if(state==null)return false;int value=state.getState();
        return value==PlaybackState.STATE_PLAYING||value==PlaybackState.STATE_FAST_FORWARDING||value==PlaybackState.STATE_REWINDING;
    }
    private static int rank(PlaybackState state){
        if(playing(state))return 3;if(state==null)return 0;
        int value=state.getState();
        return value==PlaybackState.STATE_BUFFERING||value==PlaybackState.STATE_CONNECTING?2:value==PlaybackState.STATE_PAUSED?1:0;
    }
    private void publish(){
        if(stopped)return;Watch best=null;int bestRank=0;long bestActivation=-1;
        // Do not rank getPlaybackState().getLastPositionUpdateTime(): Android
        // advances that timestamp while extrapolating a playing session's position.
        // Cache callback data and use observed starts, not read-time timestamps.
        for(Watch watch:watches.values()){
            int candidateRank=rank(watch.playback);if(candidateRank==0)continue;
            if(candidateRank>bestRank||candidateRank==bestRank&&(watch.activated>bestActivation)){
                best=watch;bestRank=candidateRank;bestActivation=watch.activated;
            }
        }
        selected=best==null?null:best.controller;
        if(best==null||best.metadata==null){current=AndroidTrack.EMPTY;return;}
        try{
        MediaMetadata metadata=best.metadata;
        String title=metadata.getString(MediaMetadata.METADATA_KEY_TITLE);
        if(title==null||title.trim().isEmpty())title=metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        String artist=metadata.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if(artist==null||artist.trim().isEmpty())artist=metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        String pkg=best.controller.getPackageName(),name=current.packageName.equals(pkg)?current.appName:pkg;
        if(name.equals(pkg))try{name=context.getPackageManager().getApplicationLabel(context.getPackageManager().getApplicationInfo(pkg,0)).toString();}catch(Exception ignored){}
        current=new AndroidTrack(pkg,name,metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),title,artist,playing(best.playback));
        }catch(RuntimeException e){current=AndroidTrack.EMPTY;}
    }
    /** Only an explicit tap opens a player; no media controls are sent. */
    public static void open(Context context,String expectedPackage){
        AndroidMediaMonitor monitor=instance;
        if(monitor==null||monitor.selected==null||!current.packageName.equals(expectedPackage))return;
        try{
            PendingIntent launch=monitor.selected.getSessionActivity();if(launch!=null){launch.send();return;}
            Intent intent=context.getPackageManager().getLaunchIntentForPackage(expectedPackage);
            if(intent!=null)context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }catch(PendingIntent.CanceledException|RuntimeException e){ProbeState.INSTANCE.log("ANDROID PLAYER OPEN: "+e.getClass().getSimpleName());}
    }
}
