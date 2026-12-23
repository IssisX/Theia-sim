package com.issisx.theia;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** A touch-first observation deck. The viewport always gets the remaining height. */
public final class MainActivity extends Activity {
    private static final int BG=0xff050a12, PANEL=0xff0d1724, BORDER=0xff243748, CYAN=0xff83dceb, WHITE=0xffedf5f8, DIM=0xff93a8bc, AMBER=0xffffb87c;
    private static final String[] PRESET_KEYS={"theia","synestia","grazing","headon","equalmass","double"};
    private static final String[] PRESET_NAMES={"Canonical Theia","Synestia","Hit-and-run","Head-on shock","Equal merger","Double impact"};
    private static final float[][] PRESET_VALUES={{45,1.04f,.15f},{48,1.2f,.36f},{64,1.38f,.24f},{5,1.54f,.28f},{41,1.08f,.48f},{39,1.12f,.20f}};
    private static final String[] VIS_NAMES={"Thermal","Energy","Temperature","Density","Velocity","Phase"};
    private final Handler main=new Handler(Looper.getMainLooper());
    private Simulation sim;private SpaceRenderer renderer;private GLSurfaceView surface;
    private TextView title,phase,play,time,perf,hint,scenario,viewMode,cut,live,temp,pressure,disk,drift,escape,iron;
    private View headerBar, metricsBar;
    private SeekBar timeline; private boolean scrubbing=false, replay=false, active=true;
    private int selected=0,count=1200,seed=1337;private float angle=45,velocity=1.04f,mass=.15f;
    private final Runnable refresh=new Runnable(){@Override public void run(){if(active){refreshUi();main.postDelayed(this,180);}}};
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);sim=new Simulation(this);renderer=new SpaceRenderer(this,sim);build();}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int stroke,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(int top,int bottom,float radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom});d.setCornerRadius(dp(radius));return d;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView text(String s,float sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setFontFeatureSettings("tnum");if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private TextView button(String s,Runnable r){TextView t=text(s,14,WHITE,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(13),0,dp(13),0);t.setMinHeight(dp(48));t.setMinWidth(dp(48));t.setBackground(bg(PANEL,BORDER,15));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->r.run());return t;}
    private void item(LinearLayout l,View v,int width,int height,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width<0?width:dp(width),height<0?height:dp(height));p.setMargins(0,0,dp(margin),0);l.addView(v,p);}
    private void weighted(LinearLayout l,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(0,0,dp(6),0);l.addView(v,p);}
    private HorizontalScrollView horizontal(LinearLayout content){HorizontalScrollView s=new HorizontalScrollView(this);s.setHorizontalScrollBarEnabled(false);s.setFillViewport(false);s.setClipToPadding(false);s.addView(content,new ViewGroup.LayoutParams(-2,-2));return s;}
    private void build(){
        LinearLayout root=column();root.setBackgroundColor(BG);setContentView(root);
        LinearLayout header=row();header.setPadding(dp(18),dp(10),dp(14),dp(10));
        LinearLayout identity=column();TextView eyebrow=text("PLANETARY  IMPACT  LAB",10,CYAN,true);eyebrow.setLetterSpacing(.16f);identity.addView(eyebrow);title=text("T H E I A",25,WHITE,true);identity.addView(title);header.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
        phase=text("LOADING",10,DIM,true);phase.setGravity(Gravity.CENTER);phase.setPadding(dp(11),dp(7),dp(11),dp(7));phase.setBackground(bg(PANEL,BORDER,20));header.addView(phase);root.addView(header,new LinearLayout.LayoutParams(-1,-2));headerBar=header;
        FrameLayout stage=new FrameLayout(this);stage.setBackgroundColor(BG);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        surface=new GLSurfaceView(this);surface.setEGLContextClientVersion(3);surface.setEGLConfigChooser(8,8,8,0,24,0);surface.setPreserveEGLContextOnPause(true);surface.setRenderer(renderer);stage.addView(surface,new FrameLayout.LayoutParams(-1,-1));attachGestures();
        LinearLayout topOverlay=column();topOverlay.setPadding(dp(12),dp(8),dp(12),0);LinearLayout topRow=row();scenario=text(PRESET_NAMES[0],16,WHITE,true);scenario.setShadowLayer(dp(4),0,0,Color.BLACK);topRow.addView(scenario,new LinearLayout.LayoutParams(0,-2,1));TextView config=button("Setup",this::settings);topRow.addView(config);topOverlay.addView(topRow);TextView sub=text("LIVE 3D  /  SPH MODEL",10,DIM,true);sub.setLetterSpacing(.08f);topOverlay.addView(sub);stage.addView(topOverlay,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        LinearLayout tool=row();tool.setPadding(dp(12),0,dp(12),dp(9));TextView camera=button("Frame",()->{renderer.distance=5.8f;renderer.yaw=-.46f;renderer.pitch=.42f;renderer.follow=true;});item(tool,camera,-2,48,6);
        TextView wide=button("Wide",()->{renderer.distance=23f;renderer.follow=true;});item(tool,wide,-2,48,6);
        cut=button("Cutaway",()->{renderer.cutaway=!renderer.cutaway;cut.setTextColor(renderer.cutaway?CYAN:WHITE);});item(tool,cut,-2,48,6);
        viewMode=button("Thermal",this::visualSettings);item(tool,viewMode,-2,48,0);HorizontalScrollView tools=horizontal(tool);stage.addView(tools,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        hint=text("Drag to orbit · Pinch to zoom",11,DIM,false);hint.setShadowLayer(dp(4),0,0,Color.BLACK);FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);hp.bottomMargin=dp(65);stage.addView(hint,hp);
        LinearLayout deck=column();deck.setBackground(gradient(0xff101d2c,0xff08111d,22));deck.setPadding(dp(12),dp(12),dp(12),dp(10));root.addView(deck,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout top=row();time=text("T+ —",18,WHITE,true);top.addView(time,new LinearLayout.LayoutParams(0,-2,1));perf=text("— fps",11,DIM,false);top.addView(perf);deck.addView(top);
        LinearLayout metrics=row();metrics.setPadding(0,dp(9),0,dp(8));temp=metric(metrics,"PEAK TEMP","—");pressure=metric(metrics,"PRESSURE","—");disk=metric(metrics,"DISK MASS","—");escape=metric(metrics,"ESCAPING","—");drift=metric(metrics,"L DRIFT","—");iron=metric(metrics,"DISK IRON","—");metricsBar=horizontal(metrics);deck.addView(metricsBar);
        LinearLayout replayRow=row();TextView replayLabel=text("TIMELINE",10,DIM,true);replayLabel.setLetterSpacing(.07f);replayRow.addView(replayLabel);timeline=new SeekBar(this);timeline.setMax(1);timeline.setProgress(0);timeline.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));timeline.setThumbTintList(android.content.res.ColorStateList.valueOf(CYAN));replayRow.addView(timeline,new LinearLayout.LayoutParams(0,dp(44),1));live=button("Latest",()->{float[] f=sim.latest.get();if(f!=null){sim.seek((int)f[15]-1);replay=true;} });replayRow.addView(live);deck.addView(replayRow);
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int progress,boolean user){if(user){replay=true;sim.playing=false;}}public void onStartTrackingTouch(SeekBar s){scrubbing=true;sim.playing=false;}public void onStopTrackingTouch(SeekBar s){scrubbing=false;replay=true;sim.seek(s.getProgress());}});
        LinearLayout controls=row();TextView reset=button("Reset",()->{replay=false;sim.reset(PRESET_KEYS[selected],angle,velocity,mass,count,seed);});item(controls,reset,72,52,6);
        play=button("Launch impact",()->{if(!sim.ready)return;if(sim.error.get()!=null)return;sim.playing=!sim.playing;if(sim.playing)replay=false;refreshUi();});play.setTextColor(BG);play.setBackground(bg(CYAN,0,15));controls.addView(play,new LinearLayout.LayoutParams(0,dp(52),1));
        TextView step=button("Step",()->{if(sim.ready){replay=false;sim.step();}});LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(68),dp(52));sp.leftMargin=dp(6);controls.addView(step,sp);
        TextView speed=button("1×",()->{});speed.setOnClickListener(v->{float next=sim.speed==.5f?1:sim.speed==1?2:sim.speed==2?4:.5f;sim.speed=next;speed.setText(format(next)+"×");});LinearLayout.LayoutParams xp=new LinearLayout.LayoutParams(dp(58),dp(52));xp.leftMargin=dp(6);controls.addView(speed,xp);deck.addView(controls);adapt(getResources().getConfiguration());
    }
    private TextView metric(LinearLayout parent,String name,String initial){LinearLayout card=column();card.setPadding(dp(12),dp(9),dp(12),dp(8));card.setBackground(bg(0xff101e2d,BORDER,13));TextView label=text(name,9,DIM,true);label.setLetterSpacing(.06f);card.addView(label);TextView val=text(initial,17,WHITE,true);card.addView(val);item(parent,card,112,-2,6);return val;}
    private void attachGestures(){
        ScaleGestureDetector scale=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector detector){renderer.distance=Math.max(2.8f,Math.min(100f,renderer.distance/detector.getScaleFactor()));return true;}});
        surface.setOnTouchListener(new View.OnTouchListener(){float x,y;boolean multi;public boolean onTouch(View v,MotionEvent e){scale.onTouchEvent(e);switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();multi=false;return true;
            case MotionEvent.ACTION_POINTER_DOWN:multi=true;return true;
            case MotionEvent.ACTION_POINTER_UP:multi=true;return true;
            case MotionEvent.ACTION_MOVE:if(e.getPointerCount()==1&&!multi&&!scale.isInProgress()){float dx=(e.getX()-x)/getResources().getDisplayMetrics().density,dy=(e.getY()-y)/getResources().getDisplayMetrics().density;renderer.yaw+=dx*.009f;renderer.pitch=Math.max(-1.54f,Math.min(1.54f,renderer.pitch+dy*.009f));}x=e.getX();y=e.getY();return true;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:multi=false;return true;default:return true;}}});
    }
    private String f(String fmt,Object... args){return String.format(Locale.US,fmt,args);}
    private String format(float n){return n==(int)n?Integer.toString((int)n):f("%.1f",n);}
    private String value(float n,String fmt){return Float.isFinite(n)?f(fmt,n):"—";}
    private void refreshUi(){
        String error=sim.error.get()!=null?sim.error.get():renderer.error;
        if(error!=null){phase.setText("ERROR");phase.setTextColor(AMBER);hint.setText(error);play.setEnabled(false);return;}
        float[] frame=sim.latest.get();if(frame==null){play.setEnabled(false);return;}play.setEnabled(true);
        phase.setText(sim.playing?"LIVE":replay?"REPLAY":frame[2]==0?"STAGED":"PAUSED");phase.setTextColor(sim.playing?CYAN:replay?AMBER:DIM);
        play.setText(sim.playing?"Pause":replay?"Resume here":frame[2]==0?"Launch impact":"Resume");scenario.setText(PRESET_NAMES[selected]);
        time.setText(value(frame[3],"T+ %.3f h"));perf.setText(f("%.0f render fps · %d particles",renderer.fps,(int)frame[0]));
        temp.setText(value(frame[4],"%.0f K"));pressure.setText(value(frame[5],"%.1f GPa"));disk.setText(value(frame[6],"%.3f M☾"));escape.setText(value(frame[7],"%.2f%%"));drift.setText(value(frame[8],"%.2f%%"));iron.setText(value(frame[16],"%.1f%%"));
        if(!scrubbing){timeline.setMax(Math.max(1,(int)frame[15]-1));timeline.setProgress((int)frame[14]);timeline.setEnabled(frame[15]>1);}live.setTextColor(replay?AMBER:WHITE);
    }
    private Dialog sheet(LinearLayout content){
        Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setBackground(bg(0xff101c2a,BORDER,24));content.setPadding(dp(20),dp(18),dp(20),dp(24));sc.addView(content,new ScrollView.LayoutParams(-1,-2));d.setContentView(sc);Window win=d.getWindow();if(win!=null){win.setBackgroundDrawableResource(android.R.color.transparent);win.setGravity(Gravity.BOTTOM);win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);android.view.WindowManager.LayoutParams attrs=win.getAttributes();attrs.dimAmount=.52f;win.setAttributes(attrs);}d.show();if(win!=null){int screen=getResources().getDisplayMetrics().heightPixels;win.setLayout(-1,Math.min(dp(680),(int)(screen*.84f)));}return d;
    }
    private void heading(LinearLayout c,String small,String large,String description){TextView tag=text(small,10,CYAN,true);tag.setLetterSpacing(.12f);c.addView(tag);c.addView(text(large,27,WHITE,true));TextView desc=text(description,13,DIM,false);desc.setPadding(0,dp(5),0,dp(13));c.addView(desc);}
    private void gap(LinearLayout c,int height){c.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
    private interface Changed{void on(float value);}
    private SeekBar slider(LinearLayout c,String name,float min,float max,float step,float initial,String unit,Changed changed){
        LinearLayout r=row();r.addView(text(name,14,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));TextView v=text(f("%.2f%s",initial,unit),14,CYAN,true);r.addView(v);c.addView(r);SeekBar s=new SeekBar(this);s.setMax(Math.round((max-min)/step));s.setProgress(Math.round((initial-min)/step));s.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));s.setThumbTintList(android.content.res.ColorStateList.valueOf(CYAN));c.addView(s,new LinearLayout.LayoutParams(-1,dp(45)));s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){float value=min+p*step;v.setText(f("%.2f%s",value,unit));changed.on(value);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});return s;
    }
    private void settings(){
        if(!sim.ready||sim.error.get()!=null)return;sim.playing=false;
        LinearLayout c=column();heading(c,"EXPERIMENT CONFIGURATION","Design the collision","Apply creates a fresh deterministic run. Existing replay history is reset.");
        int[] choice={selected},particles={count};float[] vals={angle,velocity,mass};TextView[] chips=new TextView[6];
        LinearLayout options=column();c.addView(options);SeekBar[] sliders=new SeekBar[3];
        for(int i=0;i<6;i+=2){LinearLayout r=row();for(int j=i;j<Math.min(6,i+2);j++){final int idx=j;chips[j]=button(PRESET_NAMES[j],()->{choice[0]=idx;for(int k=0;k<6;k++)if(chips[k]!=null)chips[k].setTextColor(k==idx?CYAN:WHITE);float[] p=PRESET_VALUES[idx];sliders[0].setProgress(Math.round(p[0]));sliders[1].setProgress(Math.round((p[1]-.6f)/.01f));sliders[2].setProgress(Math.round((p[2]-.05f)/.01f));});chips[j].setTextColor(j==selected?CYAN:WHITE);weighted(r,chips[j]);}options.addView(r);gap(options,5);}
        gap(c,9);sliders[0]=slider(c,"Impact angle",0,85,1,angle,"°",v->vals[0]=v);sliders[1]=slider(c,"Impact velocity",.6f,2.8f,.01f,velocity," vₑₛ꜀",v->vals[1]=v);sliders[2]=slider(c,"Impactor / Earth mass",.05f,.55f,.01f,mass,"",v->vals[2]=v);
        slider(c,"SPH particle count",600,3600,300,count,"",v->particles[0]=Math.round(v));
        TextView note=text("Higher counts resolve finer structure, but may run slower. This is an exploratory SPH model, not a validated lunar-formation prediction.",12,DIM,false);c.addView(note);gap(c,12);
        Dialog dialog=sheet(c);TextView apply=button("Apply & stage collision",()->{selected=choice[0];angle=vals[0];velocity=vals[1];mass=vals[2];count=particles[0];replay=false;sim.reset(PRESET_KEYS[selected],angle,velocity,mass,count,seed);renderer.distance=5.8f;dialog.dismiss();});apply.setTextColor(BG);apply.setBackground(bg(CYAN,0,15));c.addView(apply,new LinearLayout.LayoutParams(-1,dp(52)));
    }
    private void visualSettings(){LinearLayout c=column();heading(c,"OBSERVATION MODE","Read the impact","Switch the scientific color field without changing the simulation.");Dialog d=sheet(c);for(int i=0;i<VIS_NAMES.length;i++){final int mode=i;TextView b=button(VIS_NAMES[i],()->{renderer.visual=mode;viewMode.setText(VIS_NAMES[mode]);d.dismiss();});b.setTextColor(renderer.visual==i?CYAN:WHITE);c.addView(b,new LinearLayout.LayoutParams(-1,dp(48)));gap(c,5);}slider(c,"Bloom intensity",0,1,.05f,renderer.bloom,"",v->renderer.bloom=v);}
    @Override protected void onResume(){super.onResume();active=true;sim.suspended=false;surface.onResume();main.removeCallbacks(refresh);main.post(refresh);}
    @Override protected void onPause(){active=false;main.removeCallbacks(refresh);sim.suspended=true;surface.onPause();super.onPause();}
    private void adapt(Configuration c){boolean compact=c.screenHeightDp>0&&c.screenHeightDp<480;headerBar.setVisibility(compact?View.GONE:View.VISIBLE);metricsBar.setVisibility(compact?View.GONE:View.VISIBLE);}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);adapt(c);}
    @Override protected void onDestroy(){active=false;main.removeCallbacks(refresh);sim.close();super.onDestroy();}
}
