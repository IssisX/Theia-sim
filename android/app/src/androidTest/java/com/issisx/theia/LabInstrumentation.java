package com.issisx.theia;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;
import android.widget.SeekBar;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicReference;

/** Tests actual installed Android controls without relying on the external hierarchy
 *  remaining available during immersive mode or display changes. */
public final class LabInstrumentation extends Instrumentation {
    private MainActivity activity;
    @Override public void onCreate(Bundle b){super.onCreate(b);start();}
    private interface Check{boolean run()throws Exception;}
    private interface Work<T>{T run()throws Exception;}
    private <T>T ui(Work<T> w)throws Exception{
        AtomicReference<T> value=new AtomicReference<>();AtomicReference<Throwable> fail=new AtomicReference<>();
        runOnMainSync(()->{try{value.set(w.run());}catch(Throwable t){fail.set(t);}});
        if(fail.get()!=null)throw new AssertionError(fail.get());return value.get();
    }
    private static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    private void waitFor(String message,Check c,long timeout)throws Exception{
        long end=SystemClock.elapsedRealtime()+timeout;
        while(SystemClock.elapsedRealtime()<end){if(c.run())return;SystemClock.sleep(150);}
        throw new AssertionError(message);
    }
    private Object field(String key)throws Exception{Field f=MainActivity.class.getDeclaredField(key);f.setAccessible(true);return f.get(activity);}
    private View search(View v,String text,String desc){
        if(v.getVisibility()!=View.VISIBLE)return null;
        if(text!=null&&v instanceof TextView&&text.contentEquals(((TextView)v).getText()))return v;
        if(desc!=null&&v.getContentDescription()!=null&&v.getContentDescription().toString().startsWith(desc))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View hit=search(g.getChildAt(i),text,desc);if(hit!=null)return hit;}}
        return null;
    }
    private View view(String text,String desc)throws Exception{return ui(()->search(activity.getWindow().getDecorView(),text,desc));}
    private void click(String text)throws Exception{
        waitFor("Missing or disabled "+text,()->ui(()->{View v=search(activity.getWindow().getDecorView(),text,null);return v!=null&&v.isEnabled();}),15000);
        ui(()->{View v=search(activity.getWindow().getDecorView(),text,null);check(v!=null&&v.isEnabled()&&v.performClick(),"Cannot click "+text);return null;});
        SystemClock.sleep(200);
    }
    private void tap(View v)throws Exception{
        ui(()->{v.requestRectangleOnScreen(new Rect(0,0,v.getWidth(),v.getHeight()),true);return null;});
        SystemClock.sleep(200);
        Rect r=ui(()->{Rect rect=new Rect();check(v.getLocalVisibleRect(rect),"Control not visible: "+v);int[] screen=new int[2];v.getLocationOnScreen(screen);rect.offset(screen[0],screen[1]);return rect;});
        long t=SystemClock.uptimeMillis();float x=r.exactCenterX(),y=r.exactCenterY();
        android.view.MotionEvent d=android.view.MotionEvent.obtain(t,t,0,x,y,0),u=android.view.MotionEvent.obtain(t,t+80,1,x,y,0);
        sendPointerSync(d);sendPointerSync(u);d.recycle();u.recycle();SystemClock.sleep(200);
    }
    private void dialog(String text)throws Exception{
        AtomicReference<View> target=new AtomicReference<>();
        waitFor("Dialog item "+text,()->{
            View v=ui(()->{for(View window:WindowInspector.getGlobalWindowViews()){
                if(window==activity.getWindow().getDecorView())continue;
                View found=search(window,text,null);if(found!=null&&found.isShown())return found;
            }return null;});target.set(v);return v!=null;
        },15000);View chosen=target.get();boolean handled=ui(()->{View v=chosen;while(v.getParent() instanceof View){View parent=(View)v.getParent();if(parent instanceof android.widget.ListView){android.widget.ListView list=(android.widget.ListView)parent;int position=list.getPositionForView(v);if(position>=0)return list.performItemClick(v,position,list.getItemIdAtPosition(position));}v=parent;}return false;});if(!handled){if(chosen instanceof android.widget.Button){check(ui(chosen::performClick),"Dialog button did not dispatch: "+text);}else tap(chosen);}SystemClock.sleep(300);
    }
    private Rect screenRect(View v)throws Exception{
        return ui(()->{Rect r=new Rect();check(v.getLocalVisibleRect(r),"Control clipped: "+v);int[] xy=new int[2];v.getLocationOnScreen(xy);r.offset(xy[0],xy[1]);return r;});
    }
    private void awaitAppFocus()throws Exception{
        waitFor("App window did not regain focus",()->ui(activity::hasWindowFocus),15000);
    }
    private void swipeSlider(String desc)throws Exception{
        View v=view(null,desc);check(v instanceof SeekBar,"Missing "+desc);
        ui(()->{v.requestRectangleOnScreen(new Rect(0,0,v.getWidth(),v.getHeight()),true);return null;});
        SystemClock.sleep(300);
        awaitAppFocus();Rect r=screenRect(v);
        float x=r.left+r.width()*.72f,y=r.exactCenterY();long t=SystemClock.uptimeMillis();
        android.view.MotionEvent down=android.view.MotionEvent.obtain(t,t,android.view.MotionEvent.ACTION_DOWN,x,y,0);
        android.view.MotionEvent up=android.view.MotionEvent.obtain(t,t+80,android.view.MotionEvent.ACTION_UP,x,y,0);
        sendPointerSync(down);sendPointerSync(up);down.recycle();up.recycle();SystemClock.sleep(200);
    }
    private void panel(String name)throws Exception{click("Tools");click(name);}
    // Screenshots are supporting evidence, not the behavioral pass criterion.
    // SurfaceFlinger may time out while the GL surface is first being presented.
    private void capture(String name){
        android.graphics.Bitmap b=null;
        try{
            for(int attempt=0;attempt<3&&b==null;attempt++){
                b=getUiAutomation().takeScreenshot();if(b==null)SystemClock.sleep(300);
            }
            if(b==null)throw new java.io.IOException("Display capture timed out");
            java.io.File dir=getTargetContext().getExternalFilesDir("ui-evidence");
            if(dir==null)throw new java.io.IOException("No evidence directory");
            dir.mkdirs();
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(dir,name+".png"))){
                if(!b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException("PNG capture failed");
            }
        }catch(Exception e){android.util.Log.w("TheiaTest","CAPTURE_UNAVAILABLE "+name,e);}
        finally{if(b!=null)b.recycle();}
    }
    private void stage()throws Exception{click("Stage new run");waitFor("Run staged",()->view("STAGED",null)!=null,30000);}
    private void test()throws Exception{
        Intent i=new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity=(MainActivity)startActivitySync(i);waitFor("Model staged",()->view("STAGED",null)!=null,60000);awaitAppFocus();
        Simulation s=(Simulation)field("sim");
        check(s.error.get()==null,"Solver error");
        check(ui(()->((View)field("dock")).getHeight())<=ui(()->Math.round(60*activity.getResources().getDisplayMetrics().density)),"Default dock is taller than one row");capture("01-workbench");panel("Experiment");capture("02-split-editor");click("Expand");
        double before=ui(()->((double[])field("draft"))[0]);swipeSlider("Impact angle slider");
        double after=ui(()->((double[])field("draft"))[0]);check(Math.abs(after-before)>.1,"Slider didn't change draft");
        check(((double[])ui(()->field("applied")))[0]==45,"Draft changed active run");
        click("Use recommended settings");check(ui(()->((double[])field("draft"))[0])==45,"Recommendations not restored");
        // Lower sampling count through its real slider; keep physical model defaults.
        View particles=view(null,"Particle count slider");check(particles!=null,"Particle slider absent");
        ui(()->{particles.requestRectangleOnScreen(new Rect(0,0,particles.getWidth(),particles.getHeight()),true);return null;});
        SystemClock.sleep(200);
        awaitAppFocus();Rect r=screenRect(particles);
        long t=SystemClock.uptimeMillis();float x=r.left+24,y=r.exactCenterY();
        android.view.MotionEvent d=android.view.MotionEvent.obtain(t,t,0,x,y,0),u=android.view.MotionEvent.obtain(t,t+80,1,x,y,0);
        sendPointerSync(d);sendPointerSync(u);d.recycle();u.recycle();SystemClock.sleep(300);
        check(ui(()->((double[])field("draft"))[3])<=1200,"Particle slider did not reduce count");
        stage();click("Launch");waitFor("Rate calibration",()->s.clock.reference>0,90000);
        SpaceRenderer visual=(SpaceRenderer)field("renderer");
        waitFor("Buffered real presentation starts",()->visual.displayedTime>0&&!visual.buffering,90000);
        long visualStart=visual.interpolatedFrames,underruns=visual.presentationUnderruns;
        long window=Math.max(7000,Math.min(30000,(long)(6000/Math.max(.1f,s.clock.reference))));
        float solvedBefore=s.latest.get()[2],first=visual.displayedTime;SystemClock.sleep(window);float one=visual.displayedTime-first;
        check(one>0&&s.latest.get()[2]>solvedBefore,"1x solved and displayed time must advance");
        check(visual.interpolatedFrames>visualStart,"No rendered intermediate frames during actual playback");
        check(visual.displayedTime<=s.latest.get()[2]+.0001f,"Render extrapolated beyond computed state");
        check(visual.presentationUnderruns==underruns&&visual.heldPercent<10,"1x presentation starved: "+visual.presentationUnderruns+" underruns, "+visual.heldPercent+"% held");
        android.util.Log.i("TheiaTest","SMOOTH_RENDER_PASS intermediate frames "+(visual.interpolatedFrames-visualStart)+" at 1x, held "+visual.heldPercent+"%, queue "+visual.bufferedFrames);
        click("1×");click("+");check(s.speed==1.5f,"1.5x selection failed");click("+");waitFor("2x selected",()->s.speed==2f,5000);click("Done");
        SystemClock.sleep(1500);first=visual.displayedTime;solvedBefore=s.latest.get()[2];SystemClock.sleep(window);float two=visual.displayedTime-first;
        check(s.latest.get()[2]>solvedBefore,"2x solver not advancing");
        check(two>one*1.25f,"2x failed to increase displayed simulation time: "+one+" vs "+two);
        android.util.Log.i("TheiaTest","PLAYBACK_RATE_PASS real 1x/2x simulation deltas "+one+"/"+two);
        click("2×");click("+");check(s.speed==2.5f,"2.5x selection failed");click("Max");check(Float.isInfinite(s.speed),"Max failed");click("−");check(s.speed==4f,"Max to 4x failed");click("Done");
        click("Pause");waitFor("Paused",()->!s.isBusy()&&view("PAUSED",null)!=null,30000);SystemClock.sleep(600);
        float paused=s.latest.get()[2];SystemClock.sleep(700);check(s.latest.get()[2]==paused,"Pause advanced time");
        click("Step");waitFor("Step advances time",()->s.latest.get()[2]>paused,20000);
        panel("Display");click("Cinematic  ▾");dialog("Energy transfer");SpaceRenderer observed=(SpaceRenderer)field("renderer");check(!observed.cinematic&&observed.visual==1,"Color field not applied");click("Adaptive  ▾");dialog("Economy");check(observed.quality==2,"Quality not applied");swipeSlider("Bloom intensity");click("Wide");SpaceRenderer renderer=(SpaceRenderer)field("renderer");
        check(renderer.distance==22f&&!renderer.autoFrame,"Wide not applied");
        click("Fit bodies");check(renderer.autoFrame,"Fit not applied");click("Cutaway: off");check(renderer.cutaway,"Cutaway not applied");
        click("Follow: on");check(!renderer.follow,"Follow not applied");click("Close");
        click("Focus");check(ui(()->((View)field("dock")).getVisibility())==View.GONE,"Focus did not hide controls");
        check(ui(()->((View)field("focusChrome")).isShown()),"Focus transport absent");capture("03-focus");
        float focusBefore=s.latest.get()[2];click("Step");waitFor("Focus step advances",()->s.latest.get()[2]>focusBefore,20000);
        View viewport=(View)field("surface");tap(viewport);waitFor("Focus tap hides chrome",()->ui(()->((View)field("focusChrome")).getVisibility())==View.GONE,5000);capture("04-focus-clean");
        tap(viewport);waitFor("Focus tap restores chrome",()->ui(()->((View)field("focusChrome")).isShown()),5000);
        click("4×");check(ui(()->((View)field("rateTray")).getParent())==field("focusChrome"),"Focus speed tray not in overlay");click("Max");check(Float.isInfinite(s.speed),"Focus speed not applied");click("Done");
        click("Resume");waitFor("Focus resume",()->s.isPlaying(),10000);click("Pause");waitFor("Focus pause",()->!s.isPlaying(),10000);
        click("Exit focus");check(ui(()->((View)field("dock")).getVisibility())==View.VISIBLE,"Focus exit did not restore controls");
        panel("Data");check(view("Peak temperature",null)!=null,"Data not visible");click("Close");
        panel("Timeline");
        waitFor("Settled live state",()->!s.isBusy()&&!s.isPlaying()&&s.latest.get()[28]==0,30000);
        // Hold the real worker so seek is queued but the published frame is still live.
        Field wf=Simulation.class.getDeclaredField("worker");wf.setAccessible(true);
        java.util.concurrent.ScheduledThreadPoolExecutor worker=(java.util.concurrent.ScheduledThreadPoolExecutor)wf.get(s);
        java.util.concurrent.CountDownLatch entered=new java.util.concurrent.CountDownLatch(1),release=new java.util.concurrent.CountDownLatch(1);
        worker.execute(()->{entered.countDown();try{release.await(20,java.util.concurrent.TimeUnit.SECONDS);}catch(InterruptedException ex){Thread.currentThread().interrupt();}});
        check(entered.await(10,java.util.concurrent.TimeUnit.SECONDS),"Worker not held");
        float[] prior=s.latest.get();
        try{
            ui(()->{View firstButton=search(activity.getWindow().getDecorView(),"First",null);check(firstButton!=null&&firstButton.performClick(),"First dispatch");
                check(s.isBusy()&&s.latest.get()==prior,"Seek not pending before publish");
                // Even direct listener dispatch before the next UI refresh must be safe.
                ((View)field("play")).performClick();((View)field("step")).performClick();
                check(!s.isPlaying(),"Resume bypassed pending seek");
                check(!s.resume(null)&&!s.step(null),"Simulation authority accepted stale commands");
                return null;});
        }finally{release.countDown();}
        waitFor("First recorded frame",()->!s.isBusy()&&s.latest.get()[28]>.5f&&s.latest.get()[2]==0,30000);
        float[] firstReplay=s.latest.get();
        check(firstReplay[15]>=prior[15],"Unconfirmed seek truncated history");
        click("Resume here");dialog("Cancel");check(!s.isPlaying()&&s.latest.get()==firstReplay,"Cancel resume modified history");
        click("Step");dialog("Cancel");check(!s.isPlaying()&&s.latest.get()==firstReplay,"Cancel step modified history");
        android.util.Log.i("TheiaTest","REPLAY_GUARD_PASS delayed seek rejected resume and step; history "+prior[15]+"/"+firstReplay[15]);
        click("Next");waitFor("Next recorded frame",()->!s.isBusy()&&s.latest.get()[14]>0,30000);click("Previous");waitFor("Previous recorded frame",()->!s.isBusy()&&s.latest.get()[14]==0,30000);click("Latest");waitFor("Latest recorded frame",()->!s.isBusy()&&s.latest.get()[2]>0,30000);check(!s.resume(firstReplay)&&!s.step(firstReplay),"Stale replay approval accepted");click("Close");
        float branchBefore=s.latest.get()[2];click("Step");dialog("Continue");waitFor("Branch leaves replay",()->{check(s.error.get()==null,"Branch solver error: "+s.error.get());return !s.isBusy()&&s.latest.get()[28]==0&&s.latest.get()[2]>branchBefore;},30000);click("Reset");dialog("Reset run");waitFor("Reset staged",()->s.latest.get()[2]==0&&view("STAGED",null)!=null,30000);
        check(s.error.get()==null,"Model failure: "+s.error.get());
        System.out.println("THEIA rates measured: 1x delta "+one+", 2x delta "+two);
        capture("05-reset");Bundle result=new Bundle();result.putString("stream","THEIA_UI_PASS: sliders, draft, recommendations, staging, buffered GPU presentation, real 1x/2x displayed time "+one+"/"+two+", 1.5x/2.5x/Max, pause, step, color field, quality, bloom, camera, focus touch reveal/hide, focus transport, data, replay, delayed-seek history guard, cancel and stale approval, branch, reset\n");finish(Activity.RESULT_OK,result);
    }
    @Override public void onStart(){try{test();}catch(Throwable t){try{capture("failure");}catch(Throwable ignored){}Bundle b=new Bundle();b.putString("stream","THEIA_UI_FAIL: "+android.util.Log.getStackTraceString(t));finish(Activity.RESULT_CANCELED,b);}}
}
