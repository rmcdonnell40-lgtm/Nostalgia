package com.nostalgia.mediaplayer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.widget.FrameLayout;

/** Clips the existing Media3 TextureView and its letterbox background to the
 * original web TV silhouettes. No decoder or frame-copy changes. */
final class TvMaskLayout extends FrameLayout {
    private final Path p=new Path();
    private String shape="rect";
    private float radiusX,radiusY;
    TvMaskLayout(Context context){super(context);}
    void setTvMask(String name,float rx,float ry){
        if(shape.equals(name)&&radiusX==rx&&radiusY==ry)return;
        shape=name;radiusX=rx;radiusY=ry;
        rebuild();invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        super.onSizeChanged(w,h,oldw,oldh);rebuild();
    }
    private void rebuild(){
        float w=getWidth(),h=getHeight();
        p.reset();if(w<=0||h<=0)return;
        switch(shape){
            case "crtMask":
                p.moveTo(0.025f*w,0.055f*h);
                p.quadTo(0.13f*w,0.003f*h,0.5f*w,0.004f*h);
                p.quadTo(0.86f*w,0.003f*h,0.973f*w,0.055f*h);
                p.quadTo(0.999f*w,0.22f*h,0.999f*w,0.5f*h);
                p.quadTo(0.999f*w,0.8f*h,0.976f*w,0.955f*h);
                p.quadTo(0.9f*w,0.998f*h,0.5f*w,0.998f*h);
                p.quadTo(0.1f*w,0.998f*h,0.025f*w,0.955f*h);
                p.quadTo(0.001f*w,0.8f*h,0.001f*w,0.5f*h);
                p.quadTo(0.001f*w,0.22f*h,0.025f*w,0.055f*h);
                p.close();
                break;
            case "sakuraMask":
                p.moveTo(0.035f*w,0.055f*h);
                p.quadTo(0.13f*w,0.004f*h,0.5f*w,0.004f*h);
                p.quadTo(0.86f*w,0.003f*h,0.965f*w,0.055f*h);
                p.quadTo(0.998f*w,0.2f*h,0.998f*w,0.5f*h);
                p.quadTo(0.998f*w,0.82f*h,0.965f*w,0.945f*h);
                p.quadTo(0.9f*w,0.998f*h,0.5f*w,0.998f*h);
                p.quadTo(0.1f*w,0.998f*h,0.035f*w,0.945f*h);
                p.quadTo(0.002f*w,0.82f*h,0.002f*w,0.5f*h);
                p.quadTo(0.002f*w,0.2f*h,0.035f*w,0.055f*h);
                p.close();
                break;
            case "cabinMask":
                p.moveTo(0.035f*w,0.073f*h);
                p.quadTo(0.09f*w,0.006f*h,0.5f*w,0.006f*h);
                p.quadTo(0.91f*w,0.006f*h,0.966f*w,0.073f*h);
                p.quadTo(0.999f*w,0.19f*h,0.999f*w,0.5f*h);
                p.quadTo(0.999f*w,0.82f*h,0.968f*w,0.947f*h);
                p.quadTo(0.91f*w,0.997f*h,0.5f*w,0.997f*h);
                p.quadTo(0.09f*w,0.997f*h,0.034f*w,0.947f*h);
                p.quadTo(0.001f*w,0.82f*h,0.001f*w,0.5f*h);
                p.quadTo(0.001f*w,0.19f*h,0.035f*w,0.073f*h);
                p.close();
                break;
            case "bunkerMask":
                p.moveTo(0.035f*w,0.065f*h);
                p.quadTo(0.1f*w,0.005f*h,0.5f*w,0.003f*h);
                p.quadTo(0.9f*w,0.005f*h,0.965f*w,0.065f*h);
                p.quadTo(0.999f*w,0.22f*h,0.999f*w,0.5f*h);
                p.quadTo(0.999f*w,0.83f*h,0.966f*w,0.947f*h);
                p.quadTo(0.88f*w,0.995f*h,0.5f*w,0.998f*h);
                p.quadTo(0.12f*w,0.995f*h,0.034f*w,0.947f*h);
                p.quadTo(0.001f*w,0.83f*h,0.001f*w,0.5f*h);
                p.quadTo(0.001f*w,0.22f*h,0.035f*w,0.065f*h);
                p.close();
                break;
            case "caravanMask":
                p.moveTo(0.035f*w,0.095f*h);
                p.quadTo(0.055f*w,0.013f*h,0.5f*w,0.008f*h);
                p.quadTo(0.94f*w,0.008f*h,0.965f*w,0.085f*h);
                p.quadTo(0.997f*w,0.22f*h,0.997f*w,0.5f*h);
                p.quadTo(0.997f*w,0.84f*h,0.965f*w,0.943f*h);
                p.quadTo(0.94f*w,0.995f*h,0.5f*w,0.997f*h);
                p.quadTo(0.08f*w,0.997f*h,0.035f*w,0.945f*h);
                p.quadTo(0.002f*w,0.84f*h,0.002f*w,0.5f*h);
                p.quadTo(0.002f*w,0.22f*h,0.035f*w,0.095f*h);
                p.close();
                break;
            case "cosy":
                p.addRoundRect(new RectF(0,0,w,h),w*.11f,h*.12f,Path.Direction.CW);break;
            case "horror":
                p.addRoundRect(new RectF(0,0,w,h),w*.003f,h*.003f,Path.Direction.CW);break;
            case "rainglass":
                p.addRoundRect(new RectF(0,0,w,h),radiusX,radiusY,Path.Direction.CW);break;
            case "zen":
                p.moveTo(0,0);p.lineTo(w,0);p.lineTo(w,h);p.lineTo(w*.60f,h);
                p.lineTo(w*.59f,h*.98f);p.lineTo(w*.57f,h*.97f);p.lineTo(w*.55f,h*.96f);
                p.lineTo(w*.53f,h*.94f);p.lineTo(w*.51f,h*.95f);p.lineTo(w*.49f,h*.93f);
                p.lineTo(w*.47f,h*.95f);p.lineTo(w*.45f,h*.95f);p.lineTo(w*.43f,h*.97f);
                p.lineTo(w*.41f,h*.98f);p.lineTo(w*.40f,h);p.lineTo(0,h);p.close();break;
            default:p.addRect(0,0,w,h,Path.Direction.CW);
        }
    }
    @Override public void draw(Canvas canvas){
        if("rect".equals(shape)||p.isEmpty()){super.draw(canvas);return;}
        int saved=canvas.save();
        canvas.clipPath(p);
        super.draw(canvas);
        canvas.restoreToCount(saved);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){return false;}
}
