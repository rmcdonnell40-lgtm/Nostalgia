package com.nostalgia.mediaplayer;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebView;
import android.widget.FrameLayout;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.util.ArrayList;
import java.util.Collections;
import org.json.JSONObject;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;

/** An opt-in, local-file-only native player. No file paths or URLs accepted from JS. */
final class NativeVlc {
    private static final int PICK = 126;
    private final Activity activity;
    private final FrameLayout root;
    private final WebView web;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LibVLC vlc;
    private MediaPlayer player;
    private VLCVideoLayout video;
    private FrameLayout viewport;
    private String aspectMode = "fit";
    private ParcelFileDescriptor descriptor;
    private boolean picking, active, ended;
    private String name = "";
    private String state = "";
    private final Runnable ticker = new Runnable() {
        public void run() {
            if (!active || player == null) return;
            sendState();
            handler.postDelayed(this, 450);
        }
    };

    NativeVlc(Activity activity, FrameLayout root, WebView web) {
        this.activity = activity; this.root = root; this.web = web;
    }

    void install() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return;
        WebViewCompat.addWebMessageListener(web, "NostalgiaVLC",
            Collections.singleton("https://appassets.androidplatform.net"),
            (view, message, origin, mainFrame, reply) -> {
                if (!mainFrame || !"https".equals(origin.getScheme())
                    || !"appassets.androidplatform.net".equals(origin.getHost())) return;
                try {
                    String raw = message.getData();
                    if (raw == null || raw.length() > 2048) return;
                    JSONObject msg = new JSONObject(raw);
                    String action = msg.optString("action");
                    if ("pick".equals(action)) { pick(); return; }
                    if (!active || player == null) return;
                    switch (action) {
                        case "rect": updateRect(msg); break;
                        case "toggle":
                            if (ended) { ended = false; player.stop(); player.play(); }
                            else if (player.isPlaying()) player.pause(); else player.play();
                            break;
                        case "seek":
                            if (player.isSeekable() && player.getLength() > 0) {
                                double fraction = Math.max(0, Math.min(1, msg.optDouble("fraction",0)));
                                player.setTime((long)(player.getLength()*fraction));
                            }
                            break;
                        case "skip":
                            if (player.isSeekable() && player.getLength() > 0)
                                player.setTime(Math.max(0, Math.min(player.getLength(),
                                    player.getTime() + Math.max(-60000, Math.min(60000,msg.optLong("ms"))))));
                            break;
                        case "volume":
                            player.setVolume(Math.max(0, Math.min(100,msg.optInt("value",100))));
                            break;
                        case "close": close(); break;
                    }
                } catch (Exception ignored) { }
            });
    }

    private void pick() {
        if (picking) return;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { picking = true; activity.startActivityForResult(i,PICK); }
        catch (Exception e) { picking = false; event("error","No file picker available."); }
    }

    boolean onActivityResult(int request,int result,Intent data) {
        if (request != PICK) return false;
        picking = false;
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) {
            event("cancel",""); return true;
        }
        Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) { event("error","Choose a local media file."); return true; }
        start(uri); return true;
    }

    private void start(Uri uri) {
        close();
        try {
            name = "Local media";
            try (Cursor c = activity.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                if (c != null && c.moveToFirst()) name = c.getString(0);
            } catch (Exception ignored) {}
            if (name == null) name = "Local media";
            descriptor = activity.getContentResolver().openFileDescriptor(uri,"r");
            if (descriptor == null) throw new IllegalStateException("File could not be opened");
            if (vlc == null) vlc = new LibVLC(activity,new ArrayList<String>());
            player = new MediaPlayer(vlc);
            video = new VLCVideoLayout(activity);
            viewport = new FrameLayout(activity);
            viewport.setBackgroundColor(Color.BLACK);
            viewport.setClipChildren(true);
            viewport.setClipToPadding(true);
            viewport.setAlpha(0f);
            viewport.setFocusable(false);
            video.setFocusable(false);
            viewport.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
            root.addView(viewport,new FrameLayout.LayoutParams(1,1,Gravity.TOP|Gravity.LEFT));
            player.attachViews(video,null,false,true);
            active = true; ended = false; state = "Opening"; aspectMode="fit";
            Media media = new Media(vlc,descriptor.getFileDescriptor());
            try {
                media.setHWDecoderEnabled(true,false);
                player.setMedia(media);
            } finally { media.release(); }
            player.setEventListener(e -> {
                if (!active) return;
                switch (e.type) {
                    case MediaPlayer.Event.Playing: state="Playing"; ended=false; handler.post(() -> applyAspect()); break;
                    case MediaPlayer.Event.Paused: state="Paused"; break;
                    case MediaPlayer.Event.EndReached: state="Finished"; ended=true; break;
                    case MediaPlayer.Event.EncounteredError:
                        handler.post(() -> { if (active) { close(); event("error","VLC could not play this file. Try the original player or a different file."); }});
                        return;
                    case MediaPlayer.Event.Buffering: if (!ended) state="Buffering"; break;
                }
            });
            event("opened",name);
            player.play();
            handler.post(ticker);
        } catch (Exception | LinkageError e) {
            close(); event("error","Native playback could not start. The original player is still available.");
        }
    }

    private void updateRect(JSONObject m) {
        if (video == null || viewport == null || player == null) return;
        String mode = m.optString("aspect","fit");
        if (!mode.equals(aspectMode)) { aspectMode=mode; applyAspect(); }
        double vw=m.optDouble("viewportWidth",0), vh=m.optDouble("viewportHeight",0);
        if (!m.optBoolean("visible",false) || vw <= 0 || vh <= 0 || web.getWidth()<=0 || web.getHeight()<=0) {
            viewport.setAlpha(0f); return;
        }
        double sx=web.getWidth()/vw, sy=web.getHeight()/vh;
        int x=Math.max(0,Math.min(web.getWidth(),(int)Math.round(m.optDouble("x",0)*sx)));
        int y=Math.max(0,Math.min(web.getHeight(),(int)Math.round(m.optDouble("y",0)*sy)));
        int w=Math.min(web.getWidth()-x,(int)Math.round(m.optDouble("width",0)*sx));
        int h=Math.min(web.getHeight()-y,(int)Math.round(m.optDouble("height",0)*sy));
        if(w<8 || h<8){viewport.setAlpha(0f);return;}
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)viewport.getLayoutParams();
        if(p.width!=w||p.height!=h||p.leftMargin!=x||p.topMargin!=y){
            p.width=w;p.height=h;p.leftMargin=x;p.topMargin=y;
            viewport.setLayoutParams(p);
            viewport.post(() -> {if(active)applyAspect();});
        }
        viewport.setAlpha(1f);
    }

    private void applyAspect() {
        if (player == null || !active) return;
        try {
            MediaPlayer.ScaleType type = "stretch".equals(aspectMode) ? MediaPlayer.ScaleType.SURFACE_FILL :
                "fill".equals(aspectMode) ? MediaPlayer.ScaleType.SURFACE_FIT_SCREEN : MediaPlayer.ScaleType.SURFACE_BEST_FIT;
            player.setVideoScale(type);
        } catch (Exception ignored) {}
    }
    boolean isActive(){return active;}
    private void sendState() {
        if (player == null) return;
        try {
            JSONObject d=new JSONObject();
            d.put("type","state"); d.put("time",Math.max(0,player.getTime()));
            d.put("length",Math.max(0,player.getLength()));
            d.put("playing",player.isPlaying()); d.put("seekable",player.isSeekable());
            d.put("state",state); d.put("volume",player.getVolume());
            send(d);
        } catch (Exception ignored) {}
    }
    private void event(String type,String message) {
        try { JSONObject d=new JSONObject();d.put("type",type);d.put("message",message);send(d); }
        catch(Exception ignored){}
    }
    private void send(JSONObject d) {
        if (web != null) web.evaluateJavascript("window.NostalgiaVLCEvent && window.NostalgiaVLCEvent("+d.toString()+")",null);
    }
    void pause(){if(active&&player!=null&&player.isPlaying())player.pause();}
    boolean closeIfActive(){if(!active)return false;close();return true;}
    private void close(){
        boolean was=active;active=false;ended=false;handler.removeCallbacks(ticker);
        if(player!=null){
            try{player.setEventListener(null);}catch(Exception ignored){}
            try{player.stop();}catch(Exception ignored){}
            try{player.detachViews();}catch(Exception ignored){}
            try{player.release();}catch(Exception ignored){}
            player=null;
        }
        if(viewport!=null){root.removeView(viewport);viewport=null;}
        video=null;
        if(descriptor!=null){try{descriptor.close();}catch(Exception ignored){}descriptor=null;}
        if(was)event("closed","");
    }
    void destroy(){close();if(vlc!=null){vlc.release();vlc=null;}}
}
