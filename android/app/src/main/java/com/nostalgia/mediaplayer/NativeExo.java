package com.nostalgia.mediaplayer;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebView;
import android.widget.FrameLayout;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import java.util.Collections;
import org.json.JSONObject;

@UnstableApi
final class NativeExo {
    private static final int PICK=127;
    private final Activity activity;
    private final FrameLayout root;
    private final WebView web;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private ExoPlayer player;
    private PlayerView video;
    private FrameLayout viewport;
    private boolean picking, resumeAfterPick, active;
    private final Runnable ticker=new Runnable(){
        public void run(){
            if(!active||player==null)return;
            sendState();
            handler.postDelayed(this,400);
        }
    };

    NativeExo(Activity a,FrameLayout r,WebView w){activity=a;root=r;web=w;}
    boolean isActive(){return active;}
    void install(){
        if(!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER))return;
        WebViewCompat.addWebMessageListener(web,"NostalgiaExo",
            Collections.singleton("https://appassets.androidplatform.net"),
            (view,message,origin,mainFrame,reply)->{
                if(!mainFrame||!"https".equals(origin.getScheme())||
                    !"appassets.androidplatform.net".equals(origin.getHost()))return;
                try{
                    String raw=message.getData();if(raw==null||raw.length()>2048)return;
                    JSONObject d=new JSONObject(raw);String action=d.optString("action");
                    if("pick".equals(action)){pick();return;}
                    if(!active||player==null)return;
                    switch(action){
                        case "rect":rect(d);break;
                        case "toggle":
                            if(player.getPlaybackState()==Player.STATE_ENDED){player.seekTo(0);player.play();}
                            else if(player.getPlayWhenReady())player.pause();else player.play();
                            break;
                        case "seek":
                            if(player.isCurrentMediaItemSeekable()&&player.getDuration()>0)
                                player.seekTo((long)(player.getDuration()*Math.max(0,Math.min(1,d.optDouble("fraction",0)))));
                            break;
                        case "skip":
                            if(player.isCurrentMediaItemSeekable())
                                player.seekTo(Math.max(0,Math.min(player.getDuration()>0?player.getDuration():Long.MAX_VALUE,
                                    player.getCurrentPosition()+Math.max(-60000,Math.min(60000,d.optLong("ms"))))));
                            break;
                        case "volume":player.setVolume((float)Math.max(0,Math.min(1,d.optDouble("value",100)/100)));break;
                        case "speed":player.setPlaybackSpeed((float)Math.max(.5,Math.min(2,d.optDouble("value",1))));break;
                        case "close":close();break;
                    }
                }catch(Exception ignored){}
            });
    }
    private void pick(){
        if(picking)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        resumeAfterPick=active&&player!=null&&player.getPlayWhenReady();
        if(player!=null)player.pause();
        try{picking=true;activity.startActivityForResult(i,PICK);}
        catch(Exception e){picking=false;if(resumeAfterPick&&player!=null)player.play();event("error","File picker unavailable.");}
    }
    boolean onActivityResult(int request,int result,Intent data){
        if(request!=PICK)return false;
        picking=false;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null){
            if(resumeAfterPick&&player!=null)player.play();
            event("cancel","");return true;
        }
        Uri uri=data.getData();
        if(!"content".equals(uri.getScheme())){
            if(resumeAfterPick&&player!=null)player.play();
            event("error","Choose a file using the system picker.");return true;
        }
        start(uri);return true;
    }
    private void start(Uri uri){
        close();
        try{
            String name="Local media";
            try(Cursor c=activity.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)name=c.getString(0);
            }catch(Exception ignored){}
            DefaultRenderersFactory renderers=new DefaultRenderersFactory(activity).setEnableDecoderFallback(true);
            ExoPlayer current=new ExoPlayer.Builder(activity,renderers).build();
            player=current;
            current.setAudioAttributes(AudioAttributes.DEFAULT,true);
            current.setHandleAudioBecomingNoisy(true);
            // The native texture is the BACK layer. WebView draws rooms, glass and menus above it.
            viewport=new FrameLayout(activity){
                @Override public boolean dispatchTouchEvent(MotionEvent event){return false;}
            };
            viewport.setBackgroundColor(Color.BLACK);
            viewport.setClipChildren(true);viewport.setClipToPadding(true);
            viewport.setAlpha(0f);viewport.setFocusable(false);viewport.setClickable(false);
            video=(PlayerView)activity.getLayoutInflater().inflate(R.layout.native_exo_view,viewport,false);
            viewport.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
            root.addView(viewport,0,new FrameLayout.LayoutParams(1,1,Gravity.TOP|Gravity.LEFT));
            video.setPlayer(current);
            active=true;
            current.addListener(new Player.Listener(){
                @Override public void onPlayerError(PlaybackException error){
                    if(player!=current)return;
                    String detail=error.getErrorCodeName();
                    close();event("error","Android player: "+detail+". Try the original player or another file.");
                }
            });
            current.setMediaItem(MediaItem.fromUri(uri));
            current.prepare();
            event("opened",name);
            current.play();
            handler.post(ticker);
        }catch(Exception|LinkageError e){close();event("error","Android playback could not start.");}
    }
    private void rect(JSONObject d){
        if(viewport==null||video==null)return;
        String mode=d.optString("aspect","fit");
        int resize="stretch".equals(mode)?AspectRatioFrameLayout.RESIZE_MODE_FILL:
            "fill".equals(mode)?AspectRatioFrameLayout.RESIZE_MODE_ZOOM:AspectRatioFrameLayout.RESIZE_MODE_FIT;
        if(video.getResizeMode()!=resize)video.setResizeMode(resize);
        double vw=d.optDouble("viewportWidth",0),vh=d.optDouble("viewportHeight",0);
        if(!d.optBoolean("visible",false)||vw<=0||vh<=0||web.getWidth()<=0||web.getHeight()<=0){
            // Only an unavailable viewport or hidden document affects visibility. Menus never do.
            viewport.setAlpha(0f);return;
        }
        double sx=web.getWidth()/vw,sy=web.getHeight()/vh;
        int x=Math.max(0,Math.min(web.getWidth(),(int)Math.round(d.optDouble("x",0)*sx)));
        int y=Math.max(0,Math.min(web.getHeight(),(int)Math.round(d.optDouble("y",0)*sy)));
        int w=Math.min(web.getWidth()-x,(int)Math.round(d.optDouble("width",0)*sx));
        int h=Math.min(web.getHeight()-y,(int)Math.round(d.optDouble("height",0)*sy));
        if(w<8||h<8){viewport.setAlpha(0f);return;}
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)viewport.getLayoutParams();
        if(p.width!=w||p.height!=h||p.leftMargin!=x||p.topMargin!=y){
            p.width=w;p.height=h;p.leftMargin=x;p.topMargin=y;
            viewport.setLayoutParams(p);
        }
        viewport.setAlpha(1f);
    }
    private void sendState(){
        if(player==null)return;
        try{
            JSONObject d=new JSONObject();d.put("type","state");
            d.put("time",Math.max(0,player.getCurrentPosition()));
            long len=player.getDuration();d.put("length",len==C.TIME_UNSET?0:Math.max(0,len));
            d.put("playing",player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED);
            d.put("seekable",player.isCurrentMediaItemSeekable());
            int s=player.getPlaybackState();
            d.put("state",s==Player.STATE_BUFFERING?"Buffering":s==Player.STATE_ENDED?"Finished":s==Player.STATE_READY?(player.isPlaying()?"Playing":"Paused"):"Opening");
            VideoSize size=player.getVideoSize();d.put("width",size.width);d.put("height",size.height);
            if(player.getVideoFormat()!=null)d.put("codec",player.getVideoFormat().sampleMimeType);
            send(d);
        }catch(Exception ignored){}
    }
    private void event(String type,String message){
        try{JSONObject d=new JSONObject();d.put("type",type);d.put("message",message);send(d);}catch(Exception ignored){}
    }
    private void send(JSONObject d){web.evaluateJavascript("window.NostalgiaExoEvent && window.NostalgiaExoEvent("+d.toString()+")",null);}
    void pauseForActivity(){if(player!=null&&!picking)player.pause();}
    void close(){
        boolean was=active;active=false;handler.removeCallbacks(ticker);
        if(video!=null){video.setPlayer(null);video=null;}
        if(player!=null){player.release();player=null;}
        if(viewport!=null){root.removeView(viewport);viewport=null;}
        if(was)event("closed","");
    }
    void destroy(){close();}
}
