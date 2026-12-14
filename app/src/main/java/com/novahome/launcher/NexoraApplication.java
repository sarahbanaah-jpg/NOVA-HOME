package com.novahome.launcher;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.Random;

/** Adds a lightweight, non-interactive seasonal accent to every NEXORA screen. */
public final class NexoraApplication extends Application implements Application.ActivityLifecycleCallbacks {
    private static final Object TAG = new Object();

    @Override public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }

    private boolean festive() {
        java.util.Calendar c=java.util.Calendar.getInstance();
        int month=c.get(java.util.Calendar.MONTH), day=c.get(java.util.Calendar.DAY_OF_MONTH);
        return month==11 || (month==0 && day<=2);
    }

    private void update(Activity activity, boolean animate) {
        if (!(activity.getWindow().getDecorView() instanceof FrameLayout)) return;
        FrameLayout decor=(FrameLayout)activity.getWindow().getDecorView();
        View existing=null;
        for(int i=0;i<decor.getChildCount();i++){
            View child=decor.getChildAt(i);
            if(child.getTag()==TAG){existing=child;break;}
        }
        if(!festive()){
            if(existing!=null) decor.removeView(existing);
            return;
        }
        SeasonalSnowOverlay overlay;
        if(existing instanceof SeasonalSnowOverlay) overlay=(SeasonalSnowOverlay)existing;
        else {
            overlay=new SeasonalSnowOverlay(activity);
            overlay.setTag(TAG);
            overlay.setClickable(false);
            overlay.setFocusable(false);
            overlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            overlay.setElevation(100f);
            decor.addView(overlay,new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        }
        overlay.setRunning(animate);\n        overlay.bringToFront();
    }

    @Override public void onActivityCreated(Activity a,Bundle b){update(a,false);}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityResumed(Activity a){update(a,true);}
    @Override public void onActivityPaused(Activity a){
        View decor=a.getWindow().getDecorView();
        if(decor instanceof ViewGroup){
            ViewGroup group=(ViewGroup)decor;
            for(int i=0;i<group.getChildCount();i++){
                View child=group.getChildAt(i);
                if(child.getTag()==TAG && child instanceof SeasonalSnowOverlay){
                    ((SeasonalSnowOverlay)child).setRunning(false); break;
                }
            }
        }
    }
    @Override public void onActivityStopped(Activity a){}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
    @Override public void onActivityDestroyed(Activity a){}

    private static final class SeasonalSnowOverlay extends View {
        private static final int COUNT=34;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] x=new float[COUNT],y=new float[COUNT],r=new float[COUNT],speed=new float[COUNT],sway=new float[COUNT];
        private boolean running;
        private long lastFrame;

        SeasonalSnowOverlay(Activity context){
            super(context);
            setLayerType(View.LAYER_TYPE_HARDWARE,null);
            Random random=new Random(20261225L);
            for(int i=0;i<COUNT;i++){
                x[i]=random.nextFloat(); y[i]=random.nextFloat();
                r[i]=1.2f+random.nextFloat()*2.1f;
                speed[i]=0.35f+random.nextFloat()*0.8f;
                sway[i]=random.nextFloat()*6.28f;
            }
        }

        void setRunning(boolean value){
            running=value;
            if(value){lastFrame=System.nanoTime();postInvalidateOnAnimation();}
            else removeCallbacks(invalidator);
        }

        private final Runnable invalidator=()->{
            if(running) postInvalidateOnAnimation();
        };

        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(!running || getWidth()==0 || getHeight()==0) return;
            long now=System.nanoTime();
            float dt=Math.min(0.05f,(now-lastFrame)/1000000000f);
            lastFrame=now;
            float w=getWidth(),h=getHeight();
            java.util.Calendar c=java.util.Calendar.getInstance();
            boolean newYear=c.get(java.util.Calendar.MONTH)==11 && c.get(java.util.Calendar.DAY_OF_MONTH)>=27
                    || c.get(java.util.Calendar.MONTH)==0;
            for(int i=0;i<COUNT;i++){
                y[i]+=speed[i]*dt*(newYear?0.18f:0.23f);
                x[i]+=(float)Math.sin(now/1.0e9+sway[i])*dt*0.018f;
                if(y[i]>1.03f){y[i]=-0.03f;x[i]=(x[i]+0.37f)%1f;}
                if(x[i]<0)x[i]=1f;if(x[i]>1)x[i]=0f;
                int alpha= newYear ? 85+(i%5)*12 : 75+(i%6)*10;
                paint.setColor(newYear?Color.argb(alpha,255,205,118):Color.argb(alpha,238,244,255));
                canvas.drawCircle(x[i]*w,y[i]*h,r[i],paint);
                if(newYear && i%5==0){
                    canvas.drawLine(x[i]*w-r[i]*2,y[i]*h,x[i]*w+r[i]*2,y[i]*h,paint);
                    canvas.drawLine(x[i]*w,y[i]*h-r[i]*2,x[i]*w,y[i]*h+r[i]*2,paint);
                }
            }
            postInvalidateOnAnimation();
        }
    }
}
