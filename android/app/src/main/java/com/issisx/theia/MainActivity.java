package com.issisx.theia;

import android.app.Activity;
import android.content.res.ColorStateList;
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
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** Viewport-first observation deck. Panels are non-modal siblings of the surface. */
public final class MainActivity extends Activity {
    private static final int BG=0xff05090f, PANEL=0xff101a27, BORDER=0xff283b4b, CYAN=0xff9ce7f2, WHITE=0xfff1f7fa, DIM=0xff95abbb, AMBER=0xffffb77a;
    private static final String[] PRESET_KEYS={"theia","synestia","grazing","headon","equalmass","double"};
    private static final String[] PRESET_NAMES={"Canonical Theia","Synestia","Hit-and-run","Head-on shock","Equal merger","Double impact"};
    private static final float[][] PRESET_VALUES={{45,1.04f,.15f},{48,1.2f,.36f},{64,1.38f,.24f},{5,1.54f,.28f},{41,1.08f,.48f},{39,1.12f,.20f}};
    private static final String[] VIS_NAMES={"Cinematic","Thermal","Energy","Temperature","Density","Velocity","Phase"};
    private static final String[] TABS={"Setup","View","Replay","Data"};
    private static final float[] PARAM_MIN={0,.6f,.05f,600}, PARAM_MAX={85,2.8f,.55f,3600}, PARAM_STEP={1,.01f,.01f,300};
    private static final String[] PARAM_NAMES={"Angle","Speed","Mass ratio","Particles"};
    private final Handler main=new Handler(Looper.getMainLooper());
    private Simulation sim; private SpaceRenderer renderer; private GLSurfaceView surface;
    private LinearLayout root,header,dock,panel,quick;
    private FrameLayout stage; private TextView phase,scenario,play,time,perf,quickTemp,quickDisk,hint,exitCinema,focus;
    private TextView[] tabs=new TextView[4]; private TextView[] detailValues; private TextView replayLabel;
    private SeekBar timeline; private boolean scrubbing=false,active=true,cinema=false;
    private int openTab=-1,selected=0,count=1200,seed=1337; private float angle=45,velocity=1.04f,mass=.15f;
    private int draftPreset,draftParam; private float[] draft=new float[4];
    private final Runnable refresh=new Runnable(){@Override public void run(){if(active){refreshUi();main.postDelayed(this,150);}}};
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);sim=new Simulation(this);renderer=new SpaceRenderer(this,sim);build();}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int stroke,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(int top,int bottom,float radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom});d.setCornerRadius(dp(radius));return d;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView text(String s,float sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setFontFeatureSettings("tnum");if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private TextView button(String s,Runnable r){TextView t=text(s,13,WHITE,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),0,dp(8),0);t.setMinHeight(dp(48));t.setMinWidth(dp(48));t.setBackground(bg(PANEL,BORDER,12));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->r.run());return t;}
    private void highlight(TextView t,boolean yes){t.setTextColor(yes?BG:WHITE);t.setBackground(bg(yes?CYAN:PANEL,yes?0:BORDER,12));}
    private void item(LinearLayout l,View v,int width,int height,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width<0?width:dp(width),height<0?height:dp(height));p.rightMargin=dp(margin);l.addView(v,p);}
    private void weighted(LinearLayout l,View v,float weight,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),weight);p.rightMargin=dp(margin);l.addView(v,p);}
    private HorizontalScrollView horizontal(LinearLayout content){HorizontalScrollView s=new HorizontalScrollView(this);s.setHorizontalScrollBarEnabled(false);s.setFillViewport(false);s.setClipToPadding(false);s.addView(content,new ViewGroup.LayoutParams(-2,-2));return s;}
    private void gap(LinearLayout c,int height){c.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
    private void build(){
        root=column();root.setBackgroundColor(BG);setContentView(root);
        header=row();header.setPadding(dp(14),dp(4),dp(8),dp(4));
        LinearLayout identity=column();TextView brand=text("T H E I A",22,WHITE,true);brand.setLetterSpacing(.06f);identity.addView(brand);scenario=text(PRESET_NAMES[0],11,DIM,false);scenario.setSingleLine(true);identity.addView(scenario);header.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
        phase=text("LOADING",10,CYAN,true);phase.setLetterSpacing(.06f);phase.setPadding(dp(8),dp(6),dp(8),dp(6));phase.setBackground(bg(PANEL,BORDER,8));item(header,phase,-2,-2,8);
        focus=button("Cinema",()->setCinema(true));item(header,focus,-2,48,0);root.addView(header,new LinearLayout.LayoutParams(-1,-2));
        stage=new FrameLayout(this);stage.setBackgroundColor(BG);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        surface=new GLSurfaceView(this);surface.setEGLContextClientVersion(3);surface.setEGLConfigChooser(8,8,8,0,24,0);surface.setPreserveEGLContextOnPause(true);surface.setRenderer(renderer);stage.addView(surface,new FrameLayout.LayoutParams(-1,-1));attachGestures();
        exitCinema=button("Exit cinema",()->setCinema(false));exitCinema.setBackground(bg(0xc913202c,BORDER,12));FrameLayout.LayoutParams xp=new FrameLayout.LayoutParams(-2,dp(48),Gravity.TOP|Gravity.RIGHT);xp.setMargins(dp(12),dp(12),dp(12),0);stage.addView(exitCinema,xp);exitCinema.setVisibility(View.GONE);
        hint=text("",12,AMBER,true);hint.setGravity(Gravity.CENTER);hint.setPadding(dp(10),dp(6),dp(10),dp(6));hint.setBackground(bg(0xe6121823,BORDER,8));FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);hp.topMargin=dp(10);stage.addView(hint,hp);hint.setVisibility(View.GONE);
        panel=column();panel.setBackground(bg(PANEL,0,0));panel.setVisibility(View.GONE);root.addView(panel,new LinearLayout.LayoutParams(-1,0));
        dock=column();dock.setPadding(dp(8),dp(4),dp(8),dp(6));dock.setBackground(gradient(0xff101b28,0xff080f18,0));root.addView(dock,new LinearLayout.LayoutParams(-1,-2));
        quick=row();quick.setPadding(dp(6),0,dp(6),dp(2));time=text("T+ —",12,WHITE,true);item(quick,time,-2,-2,8);quickTemp=text("— K",11,AMBER,true);item(quick,quickTemp,-2,-2,8);quickDisk=text("— M☾",11,DIM,true);item(quick,quickDisk,-2,-2,6);perf=text("— fps",10,DIM,false);perf.setGravity(Gravity.RIGHT);perf.setSingleLine(true);quick.addView(perf,new LinearLayout.LayoutParams(0,-2,1));dock.addView(quick,new LinearLayout.LayoutParams(-1,dp(25)));
        LinearLayout controls=row();TextView reset=button("Reset",()->{sim.reset(PRESET_KEYS[selected],angle,velocity,mass,count,seed);});item(controls,reset,62,48,5);
        play=button("Launch impact",()->{if(!sim.ready||sim.error.get()!=null)return;sim.playing=!sim.playing;refreshUi();});highlight(play,true);weighted(controls,play,1,5);
        TextView step=button("Step",()->{if(sim.ready)sim.step();});item(controls,step,58,48,5);TextView speed=button("1×",()->{});speed.setOnClickListener(v->{sim.speed=sim.speed==.5f?1:sim.speed==1?2:sim.speed==2?4:.5f;speed.setText(format(sim.speed)+"×");});item(controls,speed,52,48,0);dock.addView(controls);
        gap(dock,4);LinearLayout tabRow=row();for(int i=0;i<4;i++){final int tab=i;tabs[i]=button(TABS[i],()->togglePanel(tab));weighted(tabRow,tabs[i],1,i<3?5:0);}dock.addView(tabRow);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot&&openTab>=0)sizePanel();});adapt(getResources().getConfiguration());
    }
    private void setCinema(boolean yes){
        cinema=yes;header.setVisibility(yes?View.GONE:View.VISIBLE);dock.setVisibility(yes?View.GONE:View.VISIBLE);panel.setVisibility(yes||openTab<0?View.GONE:View.VISIBLE);exitCinema.setVisibility(yes?View.VISIBLE:View.GONE);
        // Hide system bars only in cinema; the always-visible exit control restores them.
        getWindow().getDecorView().setSystemUiVisibility(yes?(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY):0);
        if(!yes&&openTab>=0)sizePanel();
    }
    private void sizePanel(){if(openTab<0||cinema)return;int h=root.getHeight();if(h<=0)h=getResources().getDisplayMetrics().heightPixels;int available=Math.max(dp(104),h-header.getHeight()-dock.getHeight());int max=Math.max(dp(96),Math.min(dp(250),Math.round(available*.40f)));ViewGroup.LayoutParams lp=panel.getLayoutParams();if(lp.height!=max){lp.height=max;panel.setLayoutParams(lp);}}
    private void togglePanel(int tab){if(openTab==tab){closePanel();return;}openTab=tab;timeline=null;detailValues=null;replayLabel=null;if(tab==0){draftPreset=selected;draft=new float[]{angle,velocity,mass,count};draftParam=0;}renderPanel();}
    private void closePanel(){openTab=-1;panel.setVisibility(View.GONE);timeline=null;detailValues=null;replayLabel=null;for(TextView t:tabs)highlight(t,false);}
    private void renderPanel(){
        panel.removeAllViews();for(int i=0;i<tabs.length;i++)highlight(tabs[i],i==openTab);panel.setVisibility(View.VISIBLE);
        LinearLayout body=column();body.setPadding(dp(10),dp(5),dp(10),dp(5));ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setClipToPadding(false);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(openTab==0){setupPanel(body);TextView apply=button("Apply & stage collision",()->{selected=draftPreset;angle=draft[0];velocity=draft[1];mass=draft[2];count=Math.round(draft[3]);sim.reset(PRESET_KEYS[selected],angle,velocity,mass,count,seed);renderer.frame();closePanel();});highlight(apply,true);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.setMargins(dp(8),0,dp(8),dp(4));panel.addView(apply,p);}
        else if(openTab==1)viewPanel(body);else if(openTab==2)replayPanel(body);else dataPanel(body);
        sizePanel();refreshUi();
    }
    private void section(LinearLayout body,String name){TextView h=text(name,10,CYAN,true);h.setLetterSpacing(.09f);h.setPadding(dp(2),dp(2),0,dp(4));body.addView(h);}
    private void setupPanel(LinearLayout body){
        section(body,"COLLISION SCENARIO · changes apply on launch");LinearLayout presets=row();TextView[] chips=new TextView[6];
        for(int i=0;i<6;i++){final int k=i;chips[i]=button(PRESET_NAMES[i],()->{draftPreset=k;System.arraycopy(PRESET_VALUES[k],0,draft,0,3);renderPanel();});highlight(chips[i],i==draftPreset);item(presets,chips[i],-2,48,5);}HorizontalScrollView presetScroll=horizontal(presets);body.addView(presetScroll);presetScroll.post(()->presetScroll.scrollTo(Math.max(0,chips[draftPreset].getLeft()-dp(8)),0));gap(body,4);
        LinearLayout param=row();for(int i=0;i<4;i++){final int k=i;TextView b=button(PARAM_NAMES[i],()->{draftParam=k;renderPanel();});highlight(b,k==draftParam);weighted(param,b,1,i<3?4:0);}body.addView(param);
        final int k=draftParam;slider(body,PARAM_NAMES[k],PARAM_MIN[k],PARAM_MAX[k],PARAM_STEP[k],draft[k],k==0?"°":k==1?" vₑₛ꜀":"",x->draft[k]=x);
    }
    private void viewPanel(LinearLayout body){
        section(body,"CAMERA · live");LinearLayout cam=row();TextView frame=button("Frame",renderer::frame);weighted(cam,frame,1,4);TextView wide=button("Wide",()->{renderer.distance=22;renderer.follow=true;renderer.autoFrame=false;});weighted(cam,wide,1,4);TextView cut=button("Cutaway",()->{renderer.cutaway=!renderer.cutaway;renderPanel();});highlight(cut,renderer.cutaway);weighted(cam,cut,1,0);body.addView(cam);gap(body,4);
        section(body,"RENDERING MODE");LinearLayout modes=row();for(int i=0;i<VIS_NAMES.length;i++){final int k=i;TextView b=button(VIS_NAMES[i],()->{renderer.cinematic=k==0;renderer.visual=Math.max(0,k-1);renderPanel();});highlight(b,renderer.cinematic?k==0:k==renderer.visual+1);item(modes,b,-2,48,5);}body.addView(horizontal(modes));
        slider(body,"Bloom",0,1,.05f,renderer.bloom,"",x->renderer.bloom=x);section(body,"RENDER RESOLUTION");LinearLayout q=row();String[] names={"Auto","Detail","Eco"};for(int i=0;i<3;i++){final int k=i;TextView b=button(names[i],()->{renderer.quality=k;renderPanel();});highlight(b,i==renderer.quality);weighted(q,b,1,i<2?4:0);}body.addView(q);
    }
    private void replayPanel(LinearLayout body){section(body,"RECORDED TIMELINE");replayLabel=text("—",15,WHITE,true);body.addView(replayLabel);timeline=new SeekBar(this);styleSeek(timeline);timeline.setMax(1);body.addView(timeline,new LinearLayout.LayoutParams(-1,dp(48)));timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){if(user&&replayLabel!=null)replayLabel.setText("Frame "+(p+1)+" / "+(s.getMax()+1));}public void onStartTrackingTouch(SeekBar s){scrubbing=true;sim.playing=false;}public void onStopTrackingTouch(SeekBar s){scrubbing=false;sim.seek(s.getProgress());}});
        LinearLayout r=row();TextView start=button("Beginning",()->sim.seek(0));weighted(r,start,1,5);TextView latest=button("Latest",sim::seekLatest);weighted(r,latest,1,0);body.addView(r);gap(body,5);body.addView(text("Play resumes from the selected frame and branches the run.",11,DIM,false));
    }
    private void dataPanel(LinearLayout body){section(body,"LIVE MODEL DATA");String[] names={"Peak temperature","Peak pressure","Disk mass","Escaping","Angular momentum drift","Disk iron","Energy drift","Particles","Rendering","Physics worker","Graphics backend"};detailValues=new TextView[names.length];for(int i=0;i<names.length;i++){LinearLayout r=row();r.setPadding(dp(2),dp(5),dp(2),dp(5));r.addView(text(names[i],12,DIM,false),new LinearLayout.LayoutParams(0,-2,1));detailValues[i]=text("—",13,WHITE,true);detailValues[i].setGravity(Gravity.RIGHT);r.addView(detailValues[i],new LinearLayout.LayoutParams(0,-2,1));body.addView(r);}}
    private interface Changed{void on(float value);}
    private void styleSeek(SeekBar s){s.setProgressTintList(ColorStateList.valueOf(CYAN));s.setThumbTintList(ColorStateList.valueOf(CYAN));}
    private void slider(LinearLayout c,String name,float min,float max,float step,float initial,String unit,Changed changed){LinearLayout r=row();r.addView(text(name,12,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));TextView v=text(f(step>=1?"%.0f%s":"%.2f%s",initial,unit),13,CYAN,true);r.addView(v);c.addView(r);SeekBar s=new SeekBar(this);s.setMax(Math.round((max-min)/step));s.setProgress(Math.round((initial-min)/step));styleSeek(s);c.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){if(!user)return;float value=min+p*step;v.setText(f(step>=1?"%.0f%s":"%.2f%s",value,unit));changed.on(value);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});}
    private void attachGestures(){
        ScaleGestureDetector scale=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector detector){renderer.autoFrame=false;renderer.distance=Math.max(2.8f,Math.min(100f,renderer.distance/detector.getScaleFactor()));return true;}});
        surface.setOnTouchListener(new View.OnTouchListener(){float x,y;boolean multi;public boolean onTouch(View v,MotionEvent e){scale.onTouchEvent(e);switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();multi=false;return true;
            case MotionEvent.ACTION_POINTER_DOWN:multi=true;return true;
            case MotionEvent.ACTION_POINTER_UP:multi=true;int next=e.getActionIndex()==0?1:0;if(next<e.getPointerCount()){x=e.getX(next);y=e.getY(next);}return true;
            case MotionEvent.ACTION_MOVE:if(e.getPointerCount()==1){if(!multi&&!scale.isInProgress()){float density=getResources().getDisplayMetrics().density;renderer.yaw+=(e.getX()-x)/density*.009f;renderer.pitch=Math.max(-1.54f,Math.min(1.54f,renderer.pitch+(e.getY()-y)/density*.009f));}multi=false;x=e.getX();y=e.getY();}return true;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:multi=false;return true;default:return true;}}});
    }
    private String f(String fmt,Object... args){return String.format(Locale.US,fmt,args);}
    private String format(float n){return n==(int)n?Integer.toString((int)n):f("%.1f",n);}
    private String value(float n,String fmt){return Float.isFinite(n)?f(fmt,n):"—";}
    private void refreshUi(){
        String error=sim.error.get()!=null?sim.error.get():renderer.error;
        if(error!=null){phase.setText("ERROR");phase.setTextColor(AMBER);hint.setText(error);hint.setVisibility(View.VISIBLE);play.setEnabled(false);return;}
        hint.setVisibility(View.GONE);float[] a=sim.latest.get();if(a==null){play.setEnabled(false);return;}play.setEnabled(true);
        boolean replay=a[28]>.5f&&!sim.playing;phase.setText(sim.playing?"LIVE":replay?"REPLAY":a[2]==0?"STAGED":"PAUSED");phase.setTextColor(sim.playing?CYAN:replay?AMBER:DIM);
        play.setText(sim.playing?"Pause":replay?"Resume here":a[2]==0?"Launch impact":"Resume");scenario.setText(PRESET_NAMES[selected]);
        time.setText(value(a[3],"T+ %.3f h"));quickTemp.setText(value(a[4],"%.0f K"));quickDisk.setText(value(a[6],"%.2f M☾"));perf.setText(f("%.0f fps",renderer.fps));
        if(timeline!=null&&!scrubbing){timeline.setMax(Math.max(1,(int)a[15]-1));timeline.setProgress((int)a[14]);timeline.setEnabled(a[15]>1);replayLabel.setText(f("Frame %d / %d · T+ %.3f h",(int)a[14]+1,(int)a[15],a[3]));}
        if(detailValues!=null){String[] values={value(a[4],"%.0f K"),value(a[5],"%.1f GPa"),value(a[6],"%.3f M☾"),value(a[7],"%.2f%%"),value(a[8],"%.2f%%"),value(a[16],"%.1f%%"),value(a[9],"%.2f%%"),f("%d",(int)a[0]),f("%.0f fps · %s",renderer.fps,renderer.resolution),f("%.1f steps/s capacity · CPU",sim.physicsFps),renderer.gpu==null?"—":renderer.gpu};for(int i=0;i<values.length;i++)detailValues[i].setText(values[i]);}
    }
    @Override protected void onResume(){super.onResume();active=true;sim.suspended=false;surface.onResume();main.removeCallbacks(refresh);main.post(refresh);}
    @Override protected void onPause(){active=false;main.removeCallbacks(refresh);sim.suspended=true;surface.onPause();super.onPause();}
    private void adapt(Configuration c){boolean compact=c.screenHeightDp>0&&c.screenHeightDp<480;quick.setVisibility(compact?View.GONE:View.VISIBLE);if(openTab>=0)sizePanel();}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);adapt(c);}
    @Override public void onBackPressed(){if(cinema)setCinema(false);else if(openTab>=0)closePanel();else super.onBackPressed();}
    @Override protected void onDestroy(){active=false;main.removeCallbacks(refresh);sim.close();super.onDestroy();}
}
