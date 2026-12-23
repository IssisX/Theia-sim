package com.issisx.theia;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.ViewConfiguration;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** Scientific workbench. The surface and inspector are siblings, never overlapping. */
public final class MainActivity extends Activity {
    private static final int BG=0xff080d14, PANEL=0xff101923, FIELD=0xff0c141d, LINE=0xff2b3947,
        INK=0xffedf3f8, SECONDARY=0xffa6b7c6, ACCENT=0xff83d7e8, AMBER=0xfff0bc82, GREEN=0xff9ed9b6;
    private static final String[] KEYS={"theia","synestia","grazing","headon","equalmass","double"};
    private static final String[] PRESETS={"Canonical Theia","Fast-spinning synestia","Hit-and-run","Head-on impact","Equal-mass merger","Double impact"};
    private static final String[] DESCRIPTIONS={"Oblique collision · Mars-mass impactor", "High-spin target · vapor-rich torus", "Grazing collision · mantle stripping", "Near-direct collision · strong shock", "Comparable masses · symmetric ejecta", "Primary and trailing volatile-rich impactor"};
    private static final double[][] VALUES={{45,1.04,.15,.32,.18},{48,1.2,.36,.30,.68},{64,1.38,.24,.34,.16},{5,1.54,.28,.34,.05},{41,1.08,.48,.32,.24},{39,1.12,.20,.30,.22}};
    private static final String[] MODES={"Cinematic","Thermal","Energy transfer","Temperature","Density","Velocity","Material phase"};
    private static final String[] LEGENDS={"Illustrative lighting · not a quantitative color scale","Material + heat + shock (composite)","Cyan: compression · amber: shear · magenta/gold: shock","Basalt → red → orange → gold (temperature)","Blue → green → amber (increasing density)","Blue → cyan → green → red (increasing speed)","Blue: solid · orange: molten · gold: vapor"};
    private static final String[] TABS={"Experiment","Display","Timeline","Data"};
    private static final String[] PARAM={"Impact angle","Impact speed","Impactor mass ratio","Particle count","Random seed","Iron core fraction","Target spin","EOS stiffness","Shock viscosity"};
    private static final String[] UNITS={"°","v / vₑₛ꜀","Mᵢ / Mₑ","particles","","mass fraction","rad / T₀","×","α"};
    private static final String[] HELP={"0° head-on; 85° grazing","Multiple of mutual escape speed","Impactor mass / target mass","Requested SPH resolution","Reproduce identical initial conditions","Target iron mass / total mass","Initial target angular velocity","Bulk modulus multiplier","Monaghan viscosity coefficient"};
    private static final double[] MIN={0,.6,.05,600,1,.15,0,.6,.4}, MAX={85,2.8,.55,3600,99999999,.55,.85,1.8,2};
    private static final double[] SLIDER_STEP={.5,.01,.01,100,1,.01,.01,.05,.05};
    private static final float[] RATES={.5f,1f,1.5f,2f,2.5f,3f,3.5f,4f};
    private final Handler main=new Handler(Looper.getMainLooper());
    private Simulation sim; private SpaceRenderer renderer; private GLSurfaceView surface;
    private LinearLayout root,header,work,inspector,inspectorHeader,body,footer,dock,transport,nav;
    private LinearLayout focusChrome;
    private TextView tools,focusPlay,focusStep,focusSpeed,focusTime;
    private boolean toolsOpen=false;
    private FrameLayout stage;
    private ScrollView scroll;
    private TextView rateStatus, rateSelection, maxRate;
    private LinearLayout rateTray;
    private SeekBar rateSlider;
    private final SeekBar[] parameterSliders=new SeekBar[PARAM.length];
    private final TextView[] recommendations=new TextView[PARAM.length];
    private TextView scenario,status,time,play,step,reset,speed,modeLabel,legend,hint,exitCinema,panelTitle,expand,stageRun;
    private TextView[] tabs=new TextView[4], values=new TextView[PARAM.length], detailValues;
    private TextView presetButton,presetDetail,summary,frameLabel,discard;
    private SeekBar timeline;
    private int open=-1,selected=0,draftPreset=0,mode=0;
    private double[] applied={45,1.04,.15,1200,1337,.32,.18,1.0,1.1}, draft=applied.clone();
    private boolean cinema=false,expanded=false,scrubbing=false,active=true,pending=false,dirty=false;
    private float[] beforeStage;
    private final Runnable refresh=new Runnable(){@Override public void run(){if(active){refreshUi();main.postDelayed(this,180);}}};

    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        sim=new Simulation(this);renderer=new SpaceRenderer(this,sim);build();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private GradientDrawable shape(int fill,int stroke,float radius){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private TextView text(String s,float sp,int color,boolean medium){TextView v=new TextView(this);v.setText(s);v.setTextSize(sp);v.setTextColor(color);v.setFontFeatureSettings("tnum");if(medium)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return v;}
    private TextView action(String label,Runnable run){TextView b=text(label,13,INK,true);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(48));b.setMinWidth(dp(48));b.setPadding(dp(8),dp(3),dp(8),dp(3));b.setClickable(true);b.setFocusable(true);b.setOnClickListener(v->run.run());style(b,false,false);return b;}
    private void style(TextView b,boolean selected,boolean primary){int fill=primary?ACCENT:selected?0xff193443:FIELD;int stroke=primary?0:selected?0xff4f8495:LINE;b.setTextColor(primary?BG:selected?ACCENT:INK);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3383d7e8),shape(fill,stroke,8),null));b.setSelected(selected);}
    private void fixed(LinearLayout p,View v,int width,int height,int margin){LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(width<0?width:dp(width),height<0?height:dp(height));a.rightMargin=dp(margin);p.addView(v,a);}
    private void flex(LinearLayout p,View v,int margin){LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,-2,1);a.rightMargin=dp(margin);p.addView(v,a);}
    private void divider(LinearLayout p){View v=new View(this);v.setBackgroundColor(LINE);p.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void space(LinearLayout p,int h){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private String f(String fmt,Object... a){return String.format(Locale.US,fmt,a);}
    private String value(float n,String fmt){return Float.isFinite(n)?f(fmt,n):"—";}
    private boolean integral(int i){return i==3||i==4;}
    private String number(int i,double n){return integral(i)?f("%.0f",n):i==0?f("%.1f",n):f("%.3f",n);}
    private int activeMode(){return renderer.cinematic?0:renderer.visual+1;}

    private void build(){
        root=column();root.setBackgroundColor(BG);setContentView(root);
        header=row();header.setPadding(dp(8),0,dp(6),0);
        LinearLayout identity=column();TextView brand=text("THEIA  /  IMPACT LAB",10,ACCENT,true);brand.setLetterSpacing(.07f);identity.addView(brand);
        scenario=text(PRESETS[0],14,INK,true);scenario.setMaxLines(1);scenario.setEllipsize(android.text.TextUtils.TruncateAt.END);identity.addView(scenario);header.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout clock=column();clock.setGravity(Gravity.END);status=text("LOADING",10,SECONDARY,true);time=text("T+ — h",13,INK,true);clock.addView(status);clock.addView(time);rateStatus=text("",10,SECONDARY,false);rateStatus.setVisibility(View.GONE);clock.addView(rateStatus);fixed(header,clock,-2,-2,8);
        fixed(header,action("Focus",()->setCinema(true)),64,48,0);root.addView(header,new LinearLayout.LayoutParams(-1,-2));divider(root);
        work=row();work.setGravity(Gravity.TOP);root.addView(work,new LinearLayout.LayoutParams(-1,0,1));
        stage=new FrameLayout(this);stage.setBackgroundColor(BG);work.addView(stage,new LinearLayout.LayoutParams(0,-1,1));
        surface=new GLSurfaceView(this);surface.setEGLContextClientVersion(3);surface.setEGLConfigChooser(8,8,8,0,24,0);surface.setPreserveEGLContextOnPause(true);surface.setRenderer(renderer);surface.setContentDescription("Simulation viewport");surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);stage.addView(surface,new FrameLayout.LayoutParams(-1,-1));attachGestures();
        LinearLayout viewLabel=column();viewLabel.setPadding(dp(8),dp(5),dp(8),dp(5));viewLabel.setBackground(shape(0xbb080d14,0,6));
        modeLabel=text("Cinematic",11,INK,true);legend=text(LEGENDS[0],10,SECONDARY,false);legend.setMaxLines(2);viewLabel.addView(modeLabel);viewLabel.addView(legend);
        FrameLayout.LayoutParams vl=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);vl.setMargins(dp(8),dp(8),dp(8),0);stage.addView(viewLabel,vl);
        hint=text("",12,AMBER,true);hint.setPadding(dp(10),dp(8),dp(10),dp(8));hint.setBackground(shape(0xf5101923,LINE,8));FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);hp.setMargins(dp(12),0,dp(12),0);stage.addView(hint,hp);hint.setVisibility(View.GONE);
        buildFocusChrome();
        inspector=column();inspector.setBackgroundColor(PANEL);work.addView(inspector,new LinearLayout.LayoutParams(dp(280),-1));inspector.setVisibility(View.GONE);
        inspectorHeader=row();inspectorHeader.setPadding(dp(12),0,dp(6),0);panelTitle=text("Experiment",15,INK,true);inspectorHeader.addView(panelTitle,new LinearLayout.LayoutParams(0,-2,1));
        expand=action("Expand",()->{expanded=!expanded;applyLayout();});fixed(inspectorHeader,expand,64,48,3);TextView close=action("Close",this::closePanel);fixed(inspectorHeader,close,52,48,0);inspector.addView(inspectorHeader,new LinearLayout.LayoutParams(-1,-2));divider(inspector);
        scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(true);scroll.setClipToPadding(true);body=column();body.setPadding(dp(8),dp(6),dp(8),dp(8));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));inspector.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        footer=column();footer.setPadding(dp(8),dp(4),dp(8),dp(4));inspector.addView(footer,new LinearLayout.LayoutParams(-1,-2));footer.setVisibility(View.GONE);
        divider(root);buildRateTray();dock=column();dock.setPadding(dp(4),dp(3),dp(4),dp(3));dock.setBackgroundColor(PANEL);root.addView(dock,new LinearLayout.LayoutParams(-1,-2));
        transport=row();reset=action("Reset",this::resetRun);fixed(transport,reset,52,48,3);play=action("Launch",this::togglePlay);style(play,false,true);transport.addView(play,new LinearLayout.LayoutParams(0,dp(48),1));
        step=action("Step",this::stepRun);LinearLayout.LayoutParams st=new LinearLayout.LayoutParams(dp(48),dp(48));st.leftMargin=dp(3);transport.addView(step,st);
        speed=action("1×",()->showRateTray(rateTray.getVisibility()!=View.VISIBLE));speed.setContentDescription("Playback rate: 1×");LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(52),dp(48));sp.leftMargin=dp(3);transport.addView(speed,sp);tools=action("Tools",()->setToolsOpen(!toolsOpen));LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(dp(56),dp(48));tp.leftMargin=dp(3);transport.addView(tools,tp);dock.addView(transport);
        nav=row();nav.setPadding(0,dp(3),0,0);for(int i=0;i<4;i++){final int k=i;tabs[i]=action(TABS[i],()->togglePanel(k));tabs[i].setTextSize(12);tabs[i].setPadding(dp(4),dp(3),dp(4),dp(3));flex(nav,tabs[i],i<3?3:0);}dock.addView(nav);nav.setVisibility(View.GONE);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)root.post(this::applyLayout);});
        work.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)work.post(this::applyLayout);});
        applyLayout();
    }
    /** Size based on measured work area, not screen or dialog dimensions. */
    private void applyLayout(){
        if(work==null)return;int w=work.getWidth(),h=work.getHeight();if(w<=0||h<=0)return;
        boolean shown=open>=0&&!cinema;
        sim.viewportVisible=!(shown&&expanded);
        boolean wide=w>=dp(560)&&h>=dp(280);
        // One transport row at every width. Secondary navigation appears only on demand.
        if(shown&&expanded){work.setOrientation(LinearLayout.VERTICAL);stage.setVisibility(View.GONE);inspector.setVisibility(View.VISIBLE);layout(inspector,-1,0,1);}
        else if(shown&&wide){work.setOrientation(LinearLayout.HORIZONTAL);stage.setVisibility(View.VISIBLE);inspector.setVisibility(View.VISIBLE);layout(stage,0,-1,1);int side=Math.min(dp(300),Math.max(dp(214),Math.round(w*.37f)));layout(inspector,side,-1,0);}
        else if(shown){work.setOrientation(LinearLayout.VERTICAL);stage.setVisibility(View.VISIBLE);inspector.setVisibility(View.VISIBLE);layout(stage,-1,0,1);int ph=Math.min(dp(292),Math.round(h*.40f));if(ph<dp(144)){expanded=true;applyLayout();return;}layout(inspector,-1,ph,0);}
        else{work.setOrientation(LinearLayout.VERTICAL);stage.setVisibility(View.VISIBLE);inspector.setVisibility(View.GONE);layout(stage,-1,0,1);}
        expand.setText(expanded?"Split":"Expand");expand.setEnabled(!expanded||wide||Math.round(h*.40f)>=dp(144));
    }
    private void layout(View v,int w,int h,float weight){LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();if(lp.width!=w||lp.height!=h||lp.weight!=weight)v.setLayoutParams(new LinearLayout.LayoutParams(w,h,weight));}
    private void buildFocusChrome(){
        focusChrome=column();focusChrome.setPadding(dp(4),dp(3),dp(4),dp(4));focusChrome.setBackground(shape(0xe8101923,LINE,10));
        focusTime=text("T+ — h",11,SECONDARY,true);focusTime.setGravity(Gravity.CENTER);focusChrome.addView(focusTime,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout controls=row();
        focusPlay=action("Launch",this::togglePlay);focusPlay.setContentDescription("Focus playback");style(focusPlay,false,true);controls.addView(focusPlay,new LinearLayout.LayoutParams(0,dp(48),1));
        focusStep=action("Step",this::stepRun);focusStep.setContentDescription("Focus single step");fixed(controls,focusStep,48,48,3);
        TextView fit=action("Fit",renderer::frame);fit.setContentDescription("Focus fit bodies");fixed(controls,fit,48,48,3);
        focusSpeed=action("1×",()->showRateTray(rateTray.getVisibility()!=View.VISIBLE));focusSpeed.setContentDescription("Focus playback rate");fixed(controls,focusSpeed,52,48,3);
        exitCinema=action("Exit focus",()->setCinema(false));exitCinema.setTextSize(11);fixed(controls,exitCinema,72,48,0);focusChrome.addView(controls);
        FrameLayout.LayoutParams ep=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);ep.setMargins(dp(8),0,dp(8),dp(8));
        stage.addView(focusChrome,ep);focusChrome.setVisibility(View.GONE);
    }
    private void setFocusControls(boolean show){
        if(!cinema)return;
        if(!show)showRateTray(false);
        focusChrome.setVisibility(show?View.VISIBLE:View.GONE);
        surface.setContentDescription(show?"Simulation viewport. Tap to hide focus controls; double tap to play or pause. Drag to orbit, pinch to zoom.":"Simulation viewport. Tap to show focus controls; double tap to play or pause.");
    }
    private void setToolsOpen(boolean yes){
        toolsOpen=yes;nav.setVisibility(yes?View.VISIBLE:View.GONE);style(tools,yes||open>=0,false);
        if(yes)showRateTray(false);
    }
    private void setCinema(boolean yes){
        showRateTray(false);setToolsOpen(false);cinema=yes;
        // Move the same rate control into the focus overlay; no duplicated state.
        ViewGroup parent=(ViewGroup)rateTray.getParent();if(parent!=null)parent.removeView(rateTray);
        if(yes)focusChrome.addView(rateTray,0,new LinearLayout.LayoutParams(-1,-2));
        else root.addView(rateTray,root.indexOfChild(dock),new LinearLayout.LayoutParams(-1,-2));
        header.setVisibility(yes?View.GONE:View.VISIBLE);dock.setVisibility(yes?View.GONE:View.VISIBLE);
        focusChrome.setVisibility(yes?View.VISIBLE:View.GONE);if(yes)setFocusControls(true);else surface.setContentDescription("Simulation viewport");
        getWindow().getDecorView().setSystemUiVisibility(yes?(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY):0);applyLayout();refreshUi();
    }
    private void togglePanel(int k){setToolsOpen(false);showRateTray(false);if(open==k){closePanel();return;}open=k;expanded=false;style(tools,true,false);renderPanel();applyLayout();}
    private void closePanel(){open=-1;expanded=false;scrubbing=false;timeline=null;detailValues=null;for(TextView t:tabs)style(t,false,false);style(tools,toolsOpen,false);applyLayout();}
    private void renderPanel(){
        if(open<0)return;panelTitle.setText(TABS[open]);for(int i=0;i<tabs.length;i++)style(tabs[i],i==open,false);
        timeline=null;detailValues=null;scrubbing=false;body.removeAllViews();footer.removeAllViews();footer.setVisibility(View.GONE);
        if(open==0)experimentPanel();else if(open==1)displayPanel();else if(open==2)timelinePanel();else dataPanel();
        scroll.scrollTo(0,0);refreshUi();
    }
    private void label(String title){TextView t=text(title,11,ACCENT,true);t.setLetterSpacing(.06f);body.addView(t);space(body,5);}
    private void note(String content){TextView n=text(content,12,SECONDARY,false);n.setLineSpacing(dp(2),1);body.addView(n);space(body,8);}
    private double[] recommended(int preset){
        double[] p=VALUES[preset];
        return new double[]{p[0],p[1],p[2],1200,1337,p[3],p[4],1.0,1.1};
    }
    private int sliderProgress(int i){return (int)Math.round((draft[i]-MIN[i])/SLIDER_STEP[i]);}
    private void experimentPanel(){
        label("INITIAL CONDITIONS");
        presetButton=action(PRESETS[draftPreset]+"  ▾",this::choosePreset);
        presetButton.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        body.addView(presetButton,new LinearLayout.LayoutParams(-1,dp(48)));
        presetDetail=text(DESCRIPTIONS[draftPreset],12,SECONDARY,false);body.addView(presetDetail);space(body,8);
        body.addView(action("Use recommended settings",()->{draft=recommended(draftPreset);updateDraft();}),new LinearLayout.LayoutParams(-1,dp(48)));
        note("Model preset defaults · slide or tap for exact values.");
        label("COLLISION · SLIDE OR TAP VALUE");
        for(int i=0;i<PARAM.length;i++){
            if(i==3){space(body,12);label("SAMPLING & REPRODUCIBILITY");note("600 for exploration · 1,200 balanced · 3,600 finer sampling, higher CPU cost.");}
            if(i==5){space(body,12);label("MATERIAL & SOLVER");}
            final int k=i;body.addView(text(PARAM[i],13,INK,true));
            recommendations[i]=text("",11,SECONDARY,false);body.addView(recommendations[i]);
            LinearLayout r=row();
            if(i!=4){
                SeekBar bar=new SeekBar(this);parameterSliders[i]=bar;
                bar.setMax((int)Math.round((MAX[i]-MIN[i])/SLIDER_STEP[i]));
                bar.setProgress(sliderProgress(i));bar.setContentDescription(PARAM[i]+" slider");styleSeek(bar);
                r.addView(bar,new LinearLayout.LayoutParams(0,dp(48),1));
                bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    public void onProgressChanged(SeekBar s,int p,boolean user){
                        if(user){draft[k]=Math.max(MIN[k],Math.min(MAX[k],Math.round((MIN[k]+p*SLIDER_STEP[k])*1000)/1000.0));updateDraft();}
                    }
                    public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}
                });
            }else{
                parameterSliders[i]=null;
                r.addView(action("New seed",()->{draft[k]=java.util.concurrent.ThreadLocalRandom.current().nextInt(1,100000000);updateDraft();}),new LinearLayout.LayoutParams(0,dp(48),1));
            }
            values[i]=action(number(i,draft[i]),()->editValue(k));values[i].setGravity(Gravity.CENTER);values[i].setTextSize(12);values[i].setPadding(dp(3),0,dp(3),0);
            LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(dp(76),dp(48));vp.leftMargin=dp(4);r.addView(values[i],vp);body.addView(r);
            divider(body);space(body,4);
        }
        note("Presets also determine impactor spin, initial separation and volatile shell. Playback changes pacing, never the fixed integration step.");
        footer.setVisibility(View.VISIBLE);summary=text("",11,SECONDARY,false);footer.addView(summary);stageRun=action("Stage new run",this::stageDraft);style(stageRun,false,true);
        LinearLayout actions=row();discard=action("Discard",()->{draft=applied.clone();draftPreset=selected;updateDraft();});
        fixed(actions,discard,72,48,6);actions.addView(stageRun,new LinearLayout.LayoutParams(0,dp(48),1));footer.addView(actions);updateDraft();
    }
    private void choosePreset(){new AlertDialog.Builder(this).setTitle("Collision scenario").setSingleChoiceItems(PRESETS,draftPreset,(d,which)->{
        draftPreset=which;System.arraycopy(VALUES[which],0,draft,0,3);draft[5]=VALUES[which][3];draft[6]=VALUES[which][4];d.dismiss();updateDraft();
    }).setNegativeButton("Cancel",null).show();}
    private void updateDraft(){
        dirty=draftPreset!=selected||!java.util.Arrays.equals(draft,applied);if(open!=0||presetButton==null)return;
        presetButton.setText(PRESETS[draftPreset]+"  ▾");presetDetail.setText(DESCRIPTIONS[draftPreset]);
        double[] suggested=recommended(draftPreset);
        for(int i=0;i<PARAM.length;i++){
            values[i].setText(number(i,draft[i]));values[i].setContentDescription("Edit "+PARAM[i]+": "+number(i,draft[i])+" "+UNITS[i]);
            if(parameterSliders[i]!=null){int p=sliderProgress(i);if(parameterSliders[i].getProgress()!=p)parameterSliders[i].setProgress(p);}
            recommendations[i].setText("Suggested "+number(i,suggested[i])+" "+UNITS[i]);
        }
        summary.setText(dirty?"Draft changed · current run unchanged":"Initial conditions match current run");
        summary.setTextColor(dirty?AMBER:SECONDARY);stageRun.setEnabled(canAct());discard.setEnabled(dirty);discard.setAlpha(dirty?1f:.5f);
    }
    private void editValue(int i){
        LinearLayout c=column();c.setPadding(dp(22),dp(6),dp(22),dp(8));TextView range=text("Allowed: "+number(i,MIN[i])+" – "+number(i,MAX[i])+" "+UNITS[i],13,SECONDARY,false);c.addView(range);c.addView(text(HELP[i],12,SECONDARY,false));
        EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_NUMBER|(!integral(i)?InputType.TYPE_NUMBER_FLAG_DECIMAL:0));input.setText(number(i,draft[i]));input.setSelectAllOnFocus(true);input.setContentDescription(PARAM[i]+" numeric input");c.addView(input,new LinearLayout.LayoutParams(-1,dp(56)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(PARAM[i]).setView(c).setNegativeButton("Cancel",null).setPositiveButton("Set value",null).create();dialog.setOnShowListener(x->{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{double n;try{n=Double.parseDouble(input.getText().toString().trim());}catch(NumberFormatException e){input.setError("Enter a number");return;}if(!Double.isFinite(n)||n<MIN[i]||n>MAX[i]||(integral(i)&&n!=Math.rint(n))){input.setError("Enter a value within the allowed range");return;}if(!integral(i)&&n!=(Math.round(n*(i==0?10:1000))/(double)(i==0?10:1000))){input.setError(i==0?"Use at most one decimal place":"Use at most three decimal places");return;}draft[i]=n;updateDraft();dialog.dismiss();});input.requestFocus();dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);input.post(()->((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT));});dialog.show();
    }
    private boolean canAct(){return sim.ready&&!pending&&!scrubbing&&!sim.isBusy()&&sim.error.get()==null;}
    private void stageDraft(){if(!canAct())return;float[] a=sim.latest.get();Runnable go=()->beginStage(draftPreset,draft.clone(),true);if(a!=null&&(a[2]>0||a[15]>1||sim.isPlaying())){new AlertDialog.Builder(this).setTitle("Start a new experiment?").setMessage("This replaces the current run and its replay history. Your draft parameters will be used.").setNegativeButton("Keep run",null).setPositiveButton("Stage new run",(d,w)->go.run()).show();}else go.run();}
    private void resetRun(){if(!canAct())return;new AlertDialog.Builder(this).setTitle("Reset current experiment?").setMessage("Returns to its original initial conditions and clears replay history. Unapplied draft edits are kept.").setNegativeButton("Cancel",null).setPositiveButton("Reset run",(d,w)->beginStage(selected,applied.clone(),false)).show();}
    private void beginStage(int preset,double[] params,boolean apply){if(!canAct())return;beforeStage=sim.latest.get();pending=true;if(apply){selected=preset;applied=params;draft=applied.clone();draftPreset=preset;dirty=false;}
        sim.reset(KEYS[preset],(float)params[0],(float)params[1],(float)params[2],(int)params[3],(int)params[4],(float)params[5],(float)params[6],(float)params[7],(float)params[8]);renderer.frame();closePanel();refreshUi();}
    private void confirmBranch(java.util.function.Consumer<float[]> run){
        if(!canAct())return;
        float[] frame=sim.latest.get();
        if(frame!=null&&frame[28]>.5f){
            new AlertDialog.Builder(this).setTitle("Continue from replay?").setMessage("Continuing from this recorded frame creates a new branch and discards its future history.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,w)->{if(canAct()){run.accept(frame);refreshUi();}}).show();
        }else{run.accept(null);refreshUi();}
    }
    private void stepRun(){confirmBranch(approval->sim.step(approval));}
    private void togglePlay(){if(!canAct())return;if(sim.isPlaying()){sim.pause();refreshUi();}else confirmBranch(approval->sim.resume(approval));}
    private String rateText(float rate){if(Float.isInfinite(rate))return "Max";return rate==Math.round(rate)?f("%.0f×",rate):f("%.1f×",rate);}
    private void buildRateTray(){
        rateTray=column();rateTray.setPadding(dp(8),dp(4),dp(8),dp(4));rateTray.setBackgroundColor(PANEL);
        rateSelection=text("Playback · 1× calibrated",11,SECONDARY,true);rateTray.addView(rateSelection);
        LinearLayout r=row();
        TextView minus=action("−",()->adjustRate(-1));minus.setContentDescription("Slower playback");fixed(r,minus,48,48,4);
        rateSlider=new SeekBar(this);rateSlider.setContentDescription("Playback speed slider");rateSlider.setMax(RATES.length-1);rateSlider.setProgress(1);styleSeek(rateSlider);
        r.addView(rateSlider,new LinearLayout.LayoutParams(0,dp(48),1));
        rateSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean user){if(user)setRate(RATES[p]);}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){setRate(RATES[s.getProgress()]);}
        });
        TextView plus=action("+",()->adjustRate(1));plus.setContentDescription("Faster playback");fixed(r,plus,48,48,4);
        maxRate=action("Max",()->setRate(Float.POSITIVE_INFINITY));fixed(r,maxRate,52,48,4);
        fixed(r,action("Done",()->showRateTray(false)),56,48,0);rateTray.addView(r);
        root.addView(rateTray,new LinearLayout.LayoutParams(-1,-2));rateTray.setVisibility(View.GONE);
    }
    private void showRateTray(boolean yes){if(yes&&toolsOpen)setToolsOpen(false);rateTray.setVisibility(yes?View.VISIBLE:View.GONE);if(yes)updateRateTray();}
    private void adjustRate(int delta){
        int index=Float.isInfinite(sim.speed)?RATES.length:Math.round(sim.speed*2)-1;
        int next=Math.max(0,Math.min(RATES.length-1,index+delta));setRate(RATES[next]);
    }
    private void setRate(float rate){sim.speed=rate;speed.setText(rateText(rate));speed.setContentDescription("Playback rate: "+rateText(rate));focusSpeed.setText(rateText(rate));focusSpeed.setContentDescription("Focus playback rate: "+rateText(rate));updateRateTray();refreshUi();}
    private void updateRateTray(){
        if(rateSlider==null)return;
        boolean max=Float.isInfinite(sim.speed);int p=max?RATES.length-1:Math.round(sim.speed*2)-1;
        if(rateSlider.getProgress()!=p)rateSlider.setProgress(p);
        style(maxRate,max,false);
        rateSelection.setText(max?"Max · all available solver capacity":"Playback "+rateText(sim.speed)+" · calibrated to this run");
    }

    private void displayPanel(){
        label("COLOR FIELD");TextView choose=action(MODES[activeMode()]+"  ▾",()->new AlertDialog.Builder(this).setTitle("Color field").setSingleChoiceItems(MODES,activeMode(),(d,w)->{renderer.cinematic=w==0;renderer.visual=Math.max(0,w-1);d.dismiss();renderPanel();}).setNegativeButton("Cancel",null).show());body.addView(choose,new LinearLayout.LayoutParams(-1,dp(48)));// The viewport already shows the active color legend.
        space(body,6);label("CAMERA");LinearLayout camera=row();flex(camera,action("Fit bodies",renderer::frame),5);flex(camera,action("Wide",()->{renderer.distance=22;renderer.follow=true;renderer.autoFrame=false;}),0);body.addView(camera);space(body,5);
        LinearLayout options=row();TextView cut=action(renderer.cutaway?"Cutaway: on":"Cutaway: off",()->{renderer.cutaway=!renderer.cutaway;renderPanel();});style(cut,renderer.cutaway,false);flex(options,cut,5);TextView follow=action(renderer.follow?"Follow: on":"Follow: off",()->{renderer.follow=!renderer.follow;renderPanel();});style(follow,renderer.follow,false);flex(options,follow,0);body.addView(options);space(body,5);note("Drag to orbit · pinch to zoom.");
        label("RENDER QUALITY");String[] q={"Adaptive","Detail","Economy"};TextView quality=action(q[renderer.quality]+"  ▾",()->new AlertDialog.Builder(this).setTitle("Render resolution").setSingleChoiceItems(q,renderer.quality,(d,w)->{renderer.quality=w;d.dismiss();renderPanel();}).setNegativeButton("Cancel",null).show());body.addView(quality,new LinearLayout.LayoutParams(-1,dp(48)));space(body,6);
        LinearLayout intensity=row();intensity.addView(text("Bloom",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));TextView val=text(f("%.0f%%",renderer.bloom*100),13,ACCENT,true);intensity.addView(val);body.addView(intensity);SeekBar slider=new SeekBar(this);slider.setContentDescription("Bloom intensity");slider.setMax(100);slider.setProgress(Math.round(renderer.bloom*100));styleSeek(slider);body.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){if(user){renderer.bloom=p/100f;val.setText(p+"%");}}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
    }
    private void styleSeek(SeekBar s){s.setProgressTintList(ColorStateList.valueOf(ACCENT));s.setThumbTintList(ColorStateList.valueOf(ACCENT));}
    private void timelinePanel(){label("RECORDED STATES");frameLabel=text("—",17,INK,true);body.addView(frameLabel);space(body,6);timeline=new SeekBar(this);timeline.setContentDescription("Replay timeline");styleSeek(timeline);timeline.setMax(1);body.addView(timeline,new LinearLayout.LayoutParams(-1,dp(48)));timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){if(user){if(frameLabel!=null)frameLabel.setText("Select frame "+(p+1)+" / "+(s.getMax()+1));if(!scrubbing&&canAct())sim.seek(p);}}public void onStartTrackingTouch(SeekBar s){scrubbing=true;sim.pause();refreshUi();}public void onStopTrackingTouch(SeekBar s){scrubbing=false;if(canAct())sim.seek(s.getProgress());refreshUi();}});
        LinearLayout r=row();flex(r,action("First",()->{if(canAct())sim.seek(0);}),5);flex(r,action("Latest",()->{if(canAct())sim.seekLatest();}),0);body.addView(r);space(body,6);LinearLayout stepRow=row();flex(stepRow,action("Previous",()->moveFrame(-1)),5);flex(stepRow,action("Next",()->moveFrame(1)),0);body.addView(stepRow);space(body,10);note("Frames are recorded snapshots, not individual solver steps. Resume from a recorded state to branch the experiment.");}
    private void moveFrame(int delta){float[] a=sim.latest.get();if(a!=null&&canAct()){int current=(int)a[14];if(a[28]<.5f&&delta<0&&a[2]>a[29]+1e-5f)sim.seek(current);else if(a[28]>.5f||delta<0){int i=Math.max(0,Math.min((int)a[15]-1,current+delta));if(i!=current||a[28]<.5f)sim.seek(i);}}}
    private void dataPanel(){
        detailValues=new TextView[20];label("THERMODYNAMICS");metric(0,"Peak temperature","K");metric(1,"Peak pressure","GPa");metric(2,"Vapor fraction","%");space(body,12);label("MASS & ORBIT");metric(3,"Disk mass","lunar masses");metric(4,"Escaping material","%");metric(5,"Disk iron fraction","%");metric(6,"Angular momentum","Earth–Moon units");space(body,12);label("CONSERVATION");metric(7,"Energy drift","%");metric(8,"Angular momentum drift","%");note("Drift is relative to the solver's current reference state. Not a scientific validation certificate.");label("COMPUTATION");metric(9,"SPH particles","actual count");metric(10,"Render rate","frames/s");metric(11,"Solver capacity","steps/s · CPU");metric(12,"Render resolution","internal target");metric(13,"GPU","renderer");metric(14,"Calibrated 1×","steps/s · fixed timestep");metric(15,"Playback rate","achieved / requested");metric(16,"Displayed time rate","simulated hours / real second");metric(17,"Solved time","hours · latest computed state");metric(18,"Visual buffer","queued solved states · live view lags computed state; pause shows latest");metric(19,"Presentation underruns","count · held display refreshes");
    }
    private void metric(int i,String name,String unit){LinearLayout item=column();LinearLayout line=row();line.addView(text(name,13,INK,true),new LinearLayout.LayoutParams(0,-2,1));detailValues[i]=text("—",15,ACCENT,true);detailValues[i].setGravity(Gravity.END);detailValues[i].setMaxLines(3);line.addView(detailValues[i],new LinearLayout.LayoutParams(0,-2,1));item.addView(line);item.addView(text(unit,11,SECONDARY,false));item.setPadding(0,dp(7),0,dp(7));body.addView(item);divider(body);}
    private void refreshUi(){
        if(status==null)return;int m=activeMode();if(m!=mode){mode=m;modeLabel.setText(MODES[m]);legend.setText(LEGENDS[m]);}
        String error=sim.error.get()!=null?sim.error.get():renderer.error;
        if(error!=null){status.setText("ERROR");status.setTextColor(AMBER);hint.setText(error);hint.setVisibility(View.VISIBLE);play.setEnabled(false);step.setEnabled(false);reset.setEnabled(false);focusPlay.setEnabled(false);focusStep.setEnabled(false);if(stageRun!=null)stageRun.setEnabled(false);return;}
        hint.setVisibility(View.GONE);float[] a=sim.latest.get();if(a==null){play.setEnabled(false);step.setEnabled(false);reset.setEnabled(false);focusPlay.setEnabled(false);focusStep.setEnabled(false);return;}
        if(pending&&a!=beforeStage&&a[2]==0&&KEYS[selected].equals(sim.preset)){pending=false;beforeStage=null;}
        boolean enabled=canAct();play.setEnabled(enabled);step.setEnabled(enabled);reset.setEnabled(enabled);focusPlay.setEnabled(enabled);focusStep.setEnabled(enabled);if(open==0&&stageRun!=null)stageRun.setEnabled(enabled);
        boolean replay=a[28]>.5f&&!sim.isPlaying();status.setText(pending?"STAGING":sim.isBusy()?"UPDATING":scrubbing?"SCRUBBING":sim.isPlaying()?(sim.viewportVisible&&renderer.buffering?"BUFFERING":"RUNNING"):replay?"REPLAY":a[2]==0?"STAGED":"PAUSED");status.setTextColor(pending||sim.isBusy()||scrubbing||replay?AMBER:sim.isPlaying()?GREEN:SECONDARY);
        play.setText(sim.isPlaying()?"Pause":replay?"Resume here":a[2]==0?"Launch":"Resume");focusPlay.setText(play.getText());scenario.setText(PRESETS[selected]);time.setText(sim.isPlaying()&&sim.viewportVisible?value(renderer.displayedHours,"View T+ %.3f h"):value(a[3],"T+ %.3f h"));focusTime.setText(time.getText()+" · "+status.getText()+" · Tap to hide controls");
        rateStatus.setVisibility(sim.isPlaying()?View.VISIBLE:View.GONE);
        float measured=sim.viewportVisible?renderer.presentedSteps:sim.clock.actualSteps;
        float actual=sim.clock.reference>0?measured/sim.clock.reference:0;boolean limited=actual>0&&Float.isFinite(sim.speed)&&actual<sim.speed*.8f;
        rateStatus.setText(sim.viewportVisible&&renderer.buffering?"Preparing smooth playback…":sim.clock.reference<=0?"Calibrating rate…":actual<=0?"Measuring rate…":"Actual "+rateText(actual)+(limited?" · CPU limit":""));
        if(sim.isPlaying()&&measured>0)rateStatus.setContentDescription(f("Actual %.1f %s steps per second",measured,sim.viewportVisible?"displayed":"solver"));
        rateStatus.setTextColor(limited?AMBER:SECONDARY);
        if(timeline!=null&&!scrubbing){timeline.setMax(Math.max(0,(int)a[15]-1));timeline.setProgress((int)a[14]);timeline.setEnabled(a[15]>1&&enabled);frameLabel.setText(f("Frame %d / %d · T+ %.3f h",(int)a[14]+1,(int)a[15],a[3]));}
        if(detailValues!=null){String[] data={value(a[4],"%.0f"),value(a[5],"%.2f"),value(a[17],"%.2f"),value(a[6],"%.4f"),value(a[7],"%.2f"),value(a[16],"%.2f"),value(a[19],"%.4f"),value(a[9],"%+.3f"),value(a[8],"%+.3f"),f("%d",(int)a[0]),f("%.1f",renderer.fps),f("%.1f",sim.clock.capacity),renderer.resolution,renderer.gpu==null?"—":renderer.gpu,sim.clock.reference>0?f("%.2f",sim.clock.reference):"Calibrating",sim.isPlaying()&&measured>0?rateText(actual)+" / "+rateText(sim.speed):"— / "+rateText(sim.speed),sim.isPlaying()&&a[2]>0&&measured>0?f("%.3f",measured*.036f*a[3]/a[2]):"—",value(a[3],"%.3f"),f("%d / %d",renderer.bufferedFrames,FrameSmoother.MAX_PENDING),f("%d · %.1f%% held",renderer.presentationUnderruns,renderer.heldPercent)};for(int i=0;i<data.length;i++)detailValues[i].setText(data[i]);}
    }
    private void attachGestures(){
        ScaleGestureDetector scale=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){renderer.autoFrame=false;renderer.distance=Math.max(2.8f,Math.min(100f,renderer.distance/d.getScaleFactor()));return true;}});
        GestureDetector tap=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onSingleTapConfirmed(MotionEvent e){if(cinema)setFocusControls(focusChrome.getVisibility()!=View.VISIBLE);return true;}
            @Override public boolean onDoubleTap(MotionEvent e){if(cinema)togglePlay();return true;}
        });tap.setIsLongpressEnabled(false);
        surface.setOnTouchListener(new View.OnTouchListener(){
            float x,y,downX,downY;boolean multi,dragged;
            final int slop=ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
            void cancelTap(MotionEvent e){MotionEvent c=MotionEvent.obtain(e);c.setAction(MotionEvent.ACTION_CANCEL);tap.onTouchEvent(c);c.recycle();}
            public boolean onTouch(View v,MotionEvent e){
                scale.onTouchEvent(e);
                switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:x=downX=e.getX();y=downY=e.getY();multi=dragged=false;if(cinema)tap.onTouchEvent(e);return true;
                case MotionEvent.ACTION_POINTER_DOWN:if(cinema)cancelTap(e);multi=dragged=true;return true;
                case MotionEvent.ACTION_POINTER_UP:multi=true;int next=e.getActionIndex()==0?1:0;if(next<e.getPointerCount()){x=e.getX(next);y=e.getY(next);}return true;
                case MotionEvent.ACTION_MOVE:
                    if(e.getPointerCount()==1){
                        if(!dragged&&Math.hypot(e.getX()-downX,e.getY()-downY)>slop){dragged=true;if(cinema)cancelTap(e);}
                        if(dragged&&!multi&&!scale.isInProgress()){float density=getResources().getDisplayMetrics().density;renderer.yaw+=(e.getX()-x)/density*.009f;renderer.pitch=Math.max(-1.54f,Math.min(1.54f,renderer.pitch+(e.getY()-y)/density*.009f));}
                        multi=false;x=e.getX();y=e.getY();
                    }
                    return true;
                case MotionEvent.ACTION_UP:if(cinema&&!dragged)tap.onTouchEvent(e);multi=false;return true;
                case MotionEvent.ACTION_CANCEL:if(cinema)cancelTap(e);multi=false;return true;
                default:return true;
                }
            }
        });
    }
    @Override protected void onResume(){super.onResume();active=true;sim.suspended=false;surface.onResume();main.removeCallbacks(refresh);main.post(refresh);}
    @Override protected void onPause(){active=false;main.removeCallbacks(refresh);sim.suspended=true;surface.onPause();super.onPause();}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);root.post(this::applyLayout);}
    @Override public void onBackPressed(){if(cinema){if(rateTray.getVisibility()==View.VISIBLE)showRateTray(false);else setCinema(false);}else if(rateTray.getVisibility()==View.VISIBLE)showRateTray(false);else if(toolsOpen)setToolsOpen(false);else if(expanded){if(expand.isEnabled()){expanded=false;applyLayout();}else closePanel();}else if(open>=0)closePanel();else super.onBackPressed();}
    @Override protected void onDestroy(){active=false;main.removeCallbacks(refresh);sim.close();super.onDestroy();}
}
