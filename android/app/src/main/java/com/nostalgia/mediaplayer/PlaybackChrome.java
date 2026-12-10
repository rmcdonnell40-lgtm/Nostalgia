package com.nostalgia.mediaplayer;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.KeyEvent;
import java.util.ArrayList;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** Native overlay: never changes the underlying video viewport or decoder. */
final class PlaybackChrome {
    interface Actions { void action(String name); void seek(int progress); }
    private final Activity activity;
    private final FrameLayout root;
    private final Actions actions;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final LinearLayout top,bottom;
    private final TextView play,time,info;
    private final SeekBar seek;
    private final ArrayList<View> upper=new ArrayList<>();
    private View selected;
    private boolean blocked,dragging,released;
    private final Runnable hide=()->{
        if(!dragging&&!released){topVisibility(View.GONE);}
    };

    PlaybackChrome(Activity a,FrameLayout r,Actions callbacks){
        activity=a;root=r;actions=callbacks;
        top=new LinearLayout(a);top.setOrientation(LinearLayout.HORIZONTAL);top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(28),dp(15),dp(28),dp(5));
        top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xB8000000,0x00000000}));
        top.setElevation(dp(10));
        TextView themes=control("‹ Themes","Choose theme",()->actions.action("rooms"),true);
        top.addView(themes,new LinearLayout.LayoutParams(dp(120),dp(48)));upper.add(themes);
        View spacer=new View(a);top.addView(spacer,new LinearLayout.LayoutParams(0,1,1f));
        addTop("▱","Add media","media");
        addTop("⚙","Picture settings","options");
        addTop("⛶","Fullscreen","full");
        root.addView(top,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));

        bottom=new LinearLayout(a);bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(28),dp(3),dp(28),dp(16));
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00000000,0xD9000000}));
        bottom.setElevation(dp(10));
        LinearLayout row=new LinearLayout(a);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
        play=control("▶","Play",()->actions.action("toggle"),false);
        row.addView(play,new LinearLayout.LayoutParams(dp(55),dp(44)));
        time=new TextView(a);time.setTextColor(Color.WHITE);time.setTextSize(16);time.setText("0:00 / 0:00");time.setPadding(dp(5),0,0,0);
        row.addView(time,new LinearLayout.LayoutParams(0,-2,1));
        info=new TextView(a);info.setTextColor(0xFFDDDDDD);info.setTextSize(13);info.setText("V29");info.setPadding(0,0,dp(4),0);row.addView(info);
        bottom.addView(row,new LinearLayout.LayoutParams(-1,dp(44)));
        seek=new SeekBar(a);seek.setMax(1000);seek.setProgress(0);
        seek.setContentDescription("Video progress");seek.setPadding(dp(2),0,dp(2),0);
        seek.setProgressTintList(ColorStateList.valueOf(0xFFF0F0F5));seek.setProgressBackgroundTintList(ColorStateList.valueOf(0x70FFFFFF));
        seek.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        seek.setSplitTrack(false);seek.setFocusable(true);seek.setBackground(focusBg(false));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar b){dragging=true;poke();}
            @Override public void onProgressChanged(SeekBar b,int p,boolean fromUser){if(fromUser&&!dragging){actions.seek(p);poke();}}
            @Override public void onStopTrackingTouch(SeekBar b){actions.seek(b.getProgress());dragging=false;poke();}
        });
        bottom.addView(seek,new LinearLayout.LayoutParams(-1,dp(36)));
        root.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
    }
    private int dp(float n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    private TextView control(String text,String description,Runnable click,boolean pill){
        TextView t=new TextView(activity);t.setText(text);t.setGravity(Gravity.CENTER);
        t.setTextColor(Color.WHITE);t.setTextSize(pill?14:22);t.setTypeface(Typeface.DEFAULT,Typeface.NORMAL);
        t.setContentDescription(description);t.setFocusable(true);t.setClickable(true);
        t.setBackground(focusBg(pill));
        t.setOnClickListener(v->{poke();click.run();});return t;
    }
    private void addTop(String text,String description,String action){
        TextView b=control(text,description,()->actions.action(action),false);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(55),dp(48));p.leftMargin=dp(9);top.addView(b,p);upper.add(b);
    }
    private StateListDrawable focusBg(boolean pill){
        GradientDrawable focused=new GradientDrawable();focused.setColor(0xFF34405A);focused.setCornerRadius(dp(9));focused.setStroke(dp(3),Color.WHITE);
        GradientDrawable normal=new GradientDrawable();normal.setColor(pill?0xB51B202C:0x551B202C);normal.setCornerRadius(dp(9));
        StateListDrawable result=new StateListDrawable();result.addState(new int[]{android.R.attr.state_focused},focused);result.addState(new int[]{},normal);return result;
    }
    private void focus(View v){if(v!=null){selected=v;v.requestFocus();}}
    boolean remote(int key,int repeat){
        if(blocked||released)return false;
        boolean hidden=top.getVisibility()!=View.VISIBLE;
        poke();
        if(hidden||selected==null||!selected.hasFocus()){focus(play);return true;}
        int i=upper.indexOf(selected);
        if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER){if(repeat==0){if(selected==seek)focus(play);else selected.performClick();}return true;}
        if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){
            int dir=key==KeyEvent.KEYCODE_DPAD_LEFT?-1:1;
            if(i>=0)focus(upper.get(Math.max(0,Math.min(upper.size()-1,i+dir))));
            else if(selected==seek&&seek.isEnabled()){int p=Math.max(0,Math.min(1000,seek.getProgress()+dir*20));seek.setProgress(p);actions.seek(p);}
            return true;
        }
        if(key==KeyEvent.KEYCODE_DPAD_UP){if(selected==seek)focus(play);else if(i<0)focus(upper.get(0));}
        else if(key==KeyEvent.KEYCODE_DPAD_DOWN){if(i>=0)focus(play);else if(selected==play&&seek.isEnabled())focus(seek);}
        return true;
    }
    private void topVisibility(int visibility){top.setVisibility(visibility);bottom.setVisibility(visibility);}
    void poke(){
        if(released||blocked)return;
        topVisibility(View.VISIBLE);
        handler.removeCallbacks(hide);if(!dragging)handler.postDelayed(hide,3000);
    }
    void setBlocked(boolean value){
        if(blocked==value)return;blocked=value;
        handler.removeCallbacks(hide);
        if(value)topVisibility(View.GONE);else{poke();focus(play);}
    }
    void update(long pos,long duration,boolean playing,boolean canSeek,int width,int height){
        if(released)return;
        play.setText(playing?"Ⅱ":"▶");play.setContentDescription(playing?"Pause":"Play");
        time.setText(fmt(pos)+" / "+fmt(duration));
        seek.setEnabled(canSeek&&duration>0);
        if(!dragging)seek.setProgress(duration>0?(int)Math.min(1000,Math.max(0,pos*1000.0/duration)):0);
        info.setText(width>0&&height>0?"Fire TV · "+width+"×"+height:"Fire TV");
    }
    private String fmt(long ms){
        long s=Math.max(0,ms/1000),h=s/3600,m=(s%3600)/60;
        return h>0?String.format(Locale.ROOT,"%d:%02d:%02d",h,m,s%60):String.format(Locale.ROOT,"%d:%02d",m,s%60);
    }
    void release(){released=true;handler.removeCallbacks(hide);root.removeView(top);root.removeView(bottom);}
}
