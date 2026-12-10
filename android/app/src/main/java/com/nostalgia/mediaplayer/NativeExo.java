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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.graphics.drawable.GradientDrawable;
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
    private TvMaskLayout viewport;
    private ScrollView optionsPanel;
    private PlaybackChrome chrome;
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
                        case "options":showOptions(d);break;
                        case "dismissOptions":dismissOptions();break;
                        case "toggle":togglePlayback();break;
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
            // Room artwork, then native TextureView, then native options overlay.
            viewport=new TvMaskLayout(activity);
            viewport.setBackgroundColor(Color.BLACK);
            viewport.setClipChildren(true);viewport.setClipToPadding(true);
            viewport.setAlpha(0f);viewport.setFocusable(false);viewport.setClickable(false);viewport.setDescendantFocusability(FrameLayout.FOCUS_BLOCK_DESCENDANTS);
            video=(PlayerView)activity.getLayoutInflater().inflate(R.layout.native_exo_view,viewport,false);
            video.setFocusable(false);video.setClickable(false);
            viewport.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
            root.addView(viewport,new FrameLayout.LayoutParams(1,1,Gravity.TOP|Gravity.LEFT));
            video.setPlayer(current);
            active=true;
            chrome=new PlaybackChrome(activity,root,new PlaybackChrome.Actions(){
                @Override public void action(String action){
                    if(!active||player==null)return;
                    if("toggle".equals(action))togglePlayback();
                    else if("rooms".equals(action)||"media".equals(action)||"options".equals(action)||"full".equals(action))
                        web.evaluateJavascript("window.NostalgiaExoAction && window.NostalgiaExoAction("+JSONObject.quote(action)+")",null);
                }
                @Override public void seek(int progress){
                    if(player!=null&&player.isCurrentMediaItemSeekable()&&player.getDuration()>0)
                        player.seekTo((long)(player.getDuration()*progress/1000.0));
                }
            });
            chrome.poke();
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
        if(chrome!=null)chrome.setBlocked(d.optBoolean("menu",false));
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
        int x=(int)Math.round(d.optDouble("x",0)*sx);
        int y=(int)Math.round(d.optDouble("y",0)*sy);
        int w=(int)Math.round(d.optDouble("width",0)*sx);
        int h=(int)Math.round(d.optDouble("height",0)*sy);
        if(w>web.getWidth()*4||h>web.getHeight()*4||Math.abs((long)x)>web.getWidth()*4L||Math.abs((long)y)>web.getHeight()*4L){viewport.setAlpha(0f);return;}
        viewport.setTvMask(d.optString("mask","rect"),(float)(Math.max(0,d.optDouble("radius",0))*sx),(float)(Math.max(0,d.optDouble("radius",0))*sy));
        if(w<8||h<8){viewport.setAlpha(0f);return;}
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)viewport.getLayoutParams();
        if(p.width!=w||p.height!=h||p.leftMargin!=x||p.topMargin!=y){
            p.width=w;p.height=h;p.leftMargin=x;p.topMargin=y;
            viewport.setLayoutParams(p);
        }
        viewport.setAlpha(1f);
    }
    private void togglePlayback(){
        if(player==null)return;
        if(player.getPlaybackState()==Player.STATE_ENDED){player.seekTo(0);player.play();}
        else if(player.getPlayWhenReady())player.pause();else player.play();
        sendState();
    }
    void onUserInteraction(){if(chrome!=null)chrome.poke();}
    private int dp(float v){return Math.round(v*activity.getResources().getDisplayMetrics().density);}
    private void dismissOptions(){
        if(optionsPanel!=null){root.removeView(optionsPanel);optionsPanel=null;event("optionsClosed","");if(chrome!=null)chrome.poke();}
    }
    boolean closeOptionsIfOpen(){if(optionsPanel==null)return false;dismissOptions();return true;}
    private void showOptions(JSONObject d){
        if(!active)return;
        if(optionsPanel!=null){dismissOptions();return;}
        JSONObject values=d.optJSONObject("values");if(values==null)values=new JSONObject();
        JSONObject flags=d.optJSONObject("flags");if(flags==null)flags=new JSONObject();
        ScrollView scroll=new ScrollView(activity);
        scroll.setFillViewport(false);scroll.setClickable(true);
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xF2151724);bg.setCornerRadius(dp(12));bg.setStroke(dp(1),0xFF5A5E78);scroll.setBackground(bg);
        scroll.setElevation(dp(18));
        LinearLayout list=new LinearLayout(activity);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(12),dp(9),dp(12),dp(12));
        scroll.addView(list,new ScrollView.LayoutParams(-1,-2));
        TextView title=new TextView(activity);title.setText("Picture settings • V29");title.setTextColor(Color.WHITE);title.setTextSize(18);list.addView(title);
        Button done=new Button(activity);done.setText("Done");done.setAllCaps(false);done.setOnClickListener(v->dismissOptions());list.addView(done,new LinearLayout.LayoutParams(-1,-2));
        addChoice(list,"Video aspect ratio","aspect",new String[]{"Fit","Fill / crop","Stretch"},new String[]{"fit","fill","stretch"},values.optString("aspect","fit"));
        if(!flags.optBoolean("standard"))addChoice(list,"Room aspect ratio","roomAspect",new String[]{"Fit","Fill / crop","Stretch"},new String[]{"fit","fill","stretch"},values.optString("roomAspect","fit"));
        addChoice(list,"Playback speed","speed",new String[]{"0.5×","0.75×","1×","1.25×","1.5×","2×"},new String[]{".5",".75","1","1.25","1.5","2"},values.optString("speed","1"));
        if(!flags.optBoolean("standard"))addCheck(list,d.optString("weatherLabel","Room animation"),"rainToggle",values.optBoolean("rainToggle",true));
        if(flags.optBoolean("dayNight"))addChoice(list,"Time of day","rainDayNight",new String[]{"Day","Night"},new String[]{"day","night"},values.optString("rainDayNight","day"));
        if(flags.optBoolean("lightning"))addCheck(list,"Lightning flashes","lightningToggle",values.optBoolean("lightningToggle",true));
        if(flags.optBoolean("horror")){addCheck(list,"Window apparitions","scareToggle",values.optBoolean("scareToggle",true));addCheck(list,"Thunder sound","thunderToggle",values.optBoolean("thunderToggle",true));}
        TextView note=new TextView(activity);note.setText("Video-reactive lighting and CRT glass are not available in native mode in this test.");note.setTextColor(0xFFB8BED3);note.setTextSize(12);list.addView(note);
        int width=Math.min(dp(315),Math.max(dp(180),(int)(root.getWidth()*.38)));
        width=Math.min(width,Math.max(1,root.getWidth()-dp(16)));
        int height=Math.max(dp(100),root.getHeight()-dp(24));
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(width,height,Gravity.TOP|Gravity.RIGHT);p.topMargin=dp(12);p.rightMargin=dp(8);
        optionsPanel=scroll;root.addView(scroll,p);event("optionsOpened","");
    }
    private void addChoice(LinearLayout list,String title,String id,String[] labels,String[] vals,String selected){
        TextView label=new TextView(activity);label.setText(title);label.setTextColor(Color.WHITE);label.setTextSize(14);list.addView(label);
        Spinner spinner=new Spinner(activity);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(activity,android.R.layout.simple_spinner_item,labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(adapter);
        int initial=0;for(int i=0;i<vals.length;i++)if(vals[i].equals(selected)){initial=i;break;}
        final String[] previous={vals[initial]};spinner.setSelection(initial,false);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,View view,int pos,long row){if(!vals[pos].equals(previous[0])){previous[0]=vals[pos];option(id,vals[pos]);}}
            @Override public void onNothingSelected(AdapterView<?> parent){}
        });
        list.addView(spinner,new LinearLayout.LayoutParams(-1,dp(42)));
    }
    private void addCheck(LinearLayout list,String title,String id,boolean checked){
        CheckBox box=new CheckBox(activity);box.setText(title);box.setTextColor(Color.WHITE);box.setChecked(checked);box.setOnCheckedChangeListener((v,on)->option(id,on));list.addView(box);
    }
    private void option(String id,Object value){
        try{JSONObject d=new JSONObject();d.put("type","option");d.put("id",id);d.put("value",value);send(d);}catch(Exception ignored){}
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
            if(chrome!=null)chrome.update(Math.max(0,player.getCurrentPosition()),len==C.TIME_UNSET?0:Math.max(0,len),player.getPlayWhenReady()&&s!=Player.STATE_ENDED,player.isCurrentMediaItemSeekable(),size.width,size.height);
            send(d);
        }catch(Exception ignored){}
    }
    private void event(String type,String message){
        try{JSONObject d=new JSONObject();d.put("type",type);d.put("message",message);send(d);}catch(Exception ignored){}
    }
    private void send(JSONObject d){web.evaluateJavascript("window.NostalgiaExoEvent && window.NostalgiaExoEvent("+d.toString()+")",null);}
    void pauseForActivity(){if(player!=null&&!picking)player.pause();}
    void close(){
        dismissOptions();
        boolean was=active;active=false;handler.removeCallbacks(ticker);
        if(chrome!=null){chrome.release();chrome=null;}
        if(video!=null){video.setPlayer(null);video=null;}
        if(player!=null){player.release();player=null;}
        if(viewport!=null){root.removeView(viewport);viewport=null;}
        if(was)event("closed","");
    }
    void destroy(){close();}
}
