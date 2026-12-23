package com.issisx.theia;

import android.content.Context;
import android.opengl.GLSurfaceView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES30.*;

/** Native instanced-quad renderer with solver-driven cinematic illumination and adaptive HDR resolve. */
final class SpaceRenderer implements GLSurfaceView.Renderer {
    private final Context context; private final Simulation simulation;
    volatile float yaw=-.46f,pitch=.42f,distance=5.8f,bloom=.40f;
    volatile int visual=0,quality=0; volatile boolean cutaway=false,follow=true,cinematic=true,autoFrame=true;
    volatile float fps=0; volatile String error=null, gpu="", resolution="—";
    private int w,h,sw,sh,empty,fluidVao,fluidVbo,fluidFromVbo,sparkVao,sparkVbo;
    private Program backdrop,fluid,spark,extract,blur,composite;
    private Target scene,a,b,c,d;
    private int currentCap=-1,autoCap=1440;private long sampleStart=0;private int sampleFrames=0,stableWindows=0;
    private float impactX,impactY,impactZ,impactStrength;
    private float focusX,focusY,focusZ; private boolean first=true;
    private float[] uploadedTo,uploadedFrom,uploadedSparks; private int count,sparkCount;
    private final FrameSmoother smoother=new FrameSmoother();
    private final float[] lightFrom=new float[4],lightTo=new float[4];
    volatile long interpolatedFrames;
    volatile float displayedTime,displayedHours,presentedSteps,heldPercent;
    volatile boolean buffering;
    volatile int bufferedFrames;
    volatile long presentationUnderruns;
    private long visualWindowStart,visualEpoch=Long.MIN_VALUE;
    private float visualWindowTime,previousVisualTime;
    private int visualSamples,visualHeld;
    private boolean visualStarted;
    private final FloatBuffer fluidData=ByteBuffer.allocateDirect(4200*12*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final FloatBuffer sparkData=ByteBuffer.allocateDirect(4400*5*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private long last=0;private float animation=0;
    SpaceRenderer(Context c,Simulation s){context=c.getApplicationContext();simulation=s;}
    @Override public void onSurfaceCreated(GL10 unused,EGLConfig config){
        try{
            error=null;gpu=glGetString(GL_RENDERER);uploadedTo=uploadedFrom=uploadedSparks=null;count=sparkCount=0;scene=a=b=c=d=null;currentCap=-1;last=sampleStart=visualWindowStart=0;sampleFrames=stableWindows=0;
            backdrop=program("FULLSCREEN_VERT","BACKDROP_FRAG");fluid=program("FLUID_VERT","FLUID_FRAG");spark=program("SPARK_VERT","SPARK_FRAG");extract=program("FULLSCREEN_VERT","BLOOM_EXTRACT_FRAG");blur=program("FULLSCREEN_VERT","BLUR_FRAG");composite=program("FULLSCREEN_VERT","COMPOSITE_FRAG");
            int[] ids=new int[3];glGenVertexArrays(3,ids,0);empty=ids[0];fluidVao=ids[1];sparkVao=ids[2];
            int[] vbos=new int[3];glGenBuffers(3,vbos,0);fluidVbo=vbos[0];sparkVbo=vbos[1];fluidFromVbo=vbos[2];
            glBindVertexArray(fluidVao);glBindBuffer(GL_ARRAY_BUFFER,fluidVbo);glBufferData(GL_ARRAY_BUFFER,4200*12*4,null,GL_DYNAMIC_DRAW);
            attrib(0,3,48,0);attrib(1,4,48,12);attrib(2,4,48,28);attrib(3,1,48,44);
            glBindBuffer(GL_ARRAY_BUFFER,fluidFromVbo);glBufferData(GL_ARRAY_BUFFER,4200*12*4,null,GL_DYNAMIC_DRAW);
            attrib(4,3,48,0);attrib(5,4,48,12);attrib(6,4,48,28);for(int i=0;i<7;i++)glVertexAttribDivisor(i,1);
            glBindVertexArray(sparkVao);glBindBuffer(GL_ARRAY_BUFFER,sparkVbo);glBufferData(GL_ARRAY_BUFFER,4400*5*4,null,GL_DYNAMIC_DRAW);attrib(0,3,20,0);attrib(1,2,20,12);glBindVertexArray(0);
        }catch(Throwable e){fail(e);}
    }
    private void attrib(int index,int size,int stride,int offset){glEnableVertexAttribArray(index);glVertexAttribPointer(index,size,GL_FLOAT,false,stride,offset);}
    @Override public void onSurfaceChanged(GL10 unused,int width,int height){
        w=Math.max(1,width);h=Math.max(1,height); if(error!=null)return;
        try{resizeTargets(cap());}catch(Throwable e){fail(e);}
    }
    void frame(){yaw=-.46f;pitch=.42f;distance=5.8f;follow=true;autoFrame=true;}
    private int cap(){return quality==1?2400:quality==2?1152:autoCap;}
    private void resizeTargets(int cap){
        delete(scene);delete(a);delete(b);delete(c);delete(d);scene=a=b=c=d=null;
        float scale=Math.min(1f,cap/(float)Math.max(1,Math.max(w,h)));sw=Math.max(1,Math.round(w*scale));sh=Math.max(1,Math.round(h*scale));
        scene=target(sw,sh,true);a=target(Math.max(1,sw/2),Math.max(1,sh/2),false);b=target(a.w,a.h,false);
        c=target(Math.max(1,sw/4),Math.max(1,sh/4),false);d=target(c.w,c.h,false);
        currentCap=cap;resolution=sw+"×"+sh+(scene.hdr?" HDR":" SDR");glBindFramebuffer(GL_FRAMEBUFFER,0);
    }
    private void timing(long now){
        if(sampleStart==0){sampleStart=now;sampleFrames=0;return;}
        sampleFrames++;float elapsed=(now-sampleStart)/1e9f;
        if(elapsed<2f)return;
        float measured=sampleFrames/elapsed;fps=measured;
        if(quality==0){if(measured<48f){stableWindows=0;if(Math.max(sw,sh)>720)autoCap=Math.max(720,Math.round(Math.max(sw,sh)*.84f));}else if(measured>65f){if(++stableWindows>=3&&autoCap<2160&&Math.max(sw,sh)<Math.max(w,h)){autoCap=Math.min(2160,autoCap+120);stableWindows=0;}}else stableWindows=0;}
        sampleStart=now;sampleFrames=0;
    }
    private void track(float[] f,float dt){
        if(f==null||(!follow&&!first))return;
        float fx=f[10],fy=f[11],fz=f[12];
        if(f[2]<.01f&&f[27]>.05f){float dx=f[24]-f[20],dy=f[25]-f[21],dz=f[26]-f[22];float len=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);float t=len>.001f?.5f+(f[27]-f[23])/(2f*len):.5f;fx=f[20]+dx*t;fy=f[21]+dy*t;fz=f[22]+dz*t;
            if(autoFrame){float min=Math.min(w,h),focal=min*1.24f,fit=2.8f;for(int i=20;i<=24;i+=4){float x=f[i]-fx,y=f[i+1]-fy,z=f[i+2]-fz,r=f[i+3];float rx=x*(float)Math.cos(yaw)-y*(float)Math.sin(yaw),ry=x*(float)Math.sin(yaw)+y*(float)Math.cos(yaw),py=ry*(float)Math.cos(pitch)-z*(float)Math.sin(pitch),pz=ry*(float)Math.sin(pitch)+z*(float)Math.cos(pitch);fit=Math.max(fit,Math.max((Math.abs(rx)+r)*focal/(w*.43f),(Math.abs(py)+r)*focal/(h*.43f))-pz+r*.5f);}distance=fit;}
        }
        float alpha=first?1:(float)(1-Math.exp(-7*dt));focusX+=(fx-focusX)*alpha;focusY+=(fy-focusY)*alpha;focusZ+=(fz-focusZ)*alpha;first=false;
    }
    @Override public void onDrawFrame(GL10 unused){
        if(error!=null||scene==null){glBindFramebuffer(GL_FRAMEBUFFER,0);glClearColor(.02f,.03f,.05f,1);glClear(GL_COLOR_BUFFER_BIT);return;}
        long now=System.nanoTime();float dt=last==0?.016f:Math.min(.1f,(now-last)/1e9f);last=now;timing(now);animation+=dt;
        try{
            if(currentCap!=cap())resizeTargets(cap());
            boolean live=simulation.isPlaying()&&!simulation.suspended&&simulation.viewportVisible;
            float[] f=smoother.sample(simulation.renderBuffer,now,live,simulation.clock.presentationRate(simulation.speed));
            if(f!=null){uploadPair(smoother.from.data,smoother.to.data);uploadSparks(smoother.sparkFrame());blendImpact(smoother.alpha);}
            track(f,dt);
            float dpr=Math.max(1f,context.getResources().getDisplayMetrics().density*(float)sw/w),vw=sw/dpr,vh=sh/dpr;
            float effectiveBloom=Math.max(0,Math.min(1,bloom));boolean cine=cinematic&&visual==0;
            bind(scene);glDepthMask(true);glClearColor(.009f,.014f,.026f,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);glDisable(GL_DEPTH_TEST);glDepthMask(false);glDisable(GL_BLEND);
            glBindVertexArray(empty);backdrop.use();backdrop.f("uViewport",vw,vh);backdrop.f("uCamAngles",yaw,pitch);backdrop.f("uTime",animation);quad();
            if(f!=null&&count>0){
                fluid.use();glBindVertexArray(fluidVao);camera(fluid,vw,vh);fluid.f("uDpr",dpr);fluid.f("uInterpolation",smoother.alpha);fluid.f("uVisMode",visual);fluid.f("uGlowEnabled",effectiveBloom>0?1:0);fluid.f("uBloomIntensity",effectiveBloom);fluid.f("uCutaway",cutaway?1:0);fluid.f("uIsStaged",f[2]<.05f?1:0);fluid.f("uSoftware",0);fluid.f("uCinema",cine?1:0);fluid.f("uImpactLight",impactX,impactY,impactZ,impactStrength);fluid.f("uEarthBody",f[20],f[21],f[22],f[23]);fluid.f("uTheiaBody",f[24],f[25],f[26],f[27]);
                glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glDepthMask(true);glDisable(GL_BLEND);fluid.f("uPass",0);glDrawArraysInstanced(GL_TRIANGLE_STRIP,0,4,count);
                if(effectiveBloom>.02f){glDepthMask(false);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);fluid.f("uPass",1);glDrawArraysInstanced(GL_TRIANGLE_STRIP,0,4,count);}
                if(sparkCount>0){glEnable(GL_DEPTH_TEST);glDepthMask(false);glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);spark.use();camera(spark,vw,vh);glBindVertexArray(sparkVao);glDrawArrays(GL_LINES,0,sparkCount);}
            }
            glDisable(GL_DEPTH_TEST);glDepthMask(false);glDisable(GL_BLEND);glBindVertexArray(empty);
            if(effectiveBloom>.01f){bind(a);extract.use();texture(0,scene.tex);extract.i("uScene",0);quad();
                blur.use();blur.i("uTex",0);bind(b);texture(0,a.tex);blur.f("uDir",1f/a.w,0);quad();bind(a);texture(0,b.tex);blur.f("uDir",0,1f/a.h);quad();
                if(cine){bind(c);texture(0,a.tex);blur.f("uDir",1.5f/c.w,0);quad();bind(d);texture(0,c.tex);blur.f("uDir",0,1.5f/c.h);quad();}
            }else{bind(a);glClearColor(0,0,0,1);glClear(GL_COLOR_BUFFER_BIT);}
            if(!cine||effectiveBloom<=.01f){bind(d);glClearColor(0,0,0,1);glClear(GL_COLOR_BUFFER_BIT);}
            glBindFramebuffer(GL_FRAMEBUFFER,0);glViewport(0,0,w,h);composite.use();texture(0,scene.tex);composite.i("uScene",0);texture(1,a.tex);composite.i("uBloom",1);texture(2,d.tex);composite.i("uWideBloom",2);composite.f("uCinema",cine?1:0);composite.f("uPixel",1f/sw,1f/sh);composite.f("uBloomStrength",effectiveBloom*(cine?.78f:.48f));quad();glBindVertexArray(0);
            if(f!=null){displayedTime=f[2];displayedHours=f[3];buffering=smoother.buffering;bufferedFrames=simulation.renderBuffer.depth();presentationUnderruns=smoother.underruns;
                if(smoother.animating&&smoother.alpha>0&&smoother.alpha<1&&count>0)interpolatedFrames++;
                observePresentation(now,live,f[2]);}
        }catch(Throwable e){fail(e);}
    }
    private void observePresentation(long now,boolean live,float t){
        long epoch=smoother.to.epoch;
        if(!live||visualEpoch!=epoch||visualWindowStart==0||t<previousVisualTime){
            visualEpoch=epoch;visualWindowStart=now;visualWindowTime=previousVisualTime=t;visualSamples=visualHeld=0;visualStarted=false;presentedSteps=heldPercent=0;return;
        }
        if(!smoother.buffering)visualStarted=true;
        if(visualStarted){visualSamples++;if(t==previousVisualTime)visualHeld++;}
        previousVisualTime=t;
        long elapsed=now-visualWindowStart;
        if(elapsed>=2_000_000_000L){presentedSteps=(float)((t-visualWindowTime)/.036/(elapsed/1e9));heldPercent=visualSamples==0?0:100f*visualHeld/visualSamples;
            visualWindowStart=now;visualWindowTime=t;visualSamples=visualHeld=0;}
    }
    private void camera(Program p,float vw,float vh){p.f("uIs3D",1);p.f("uViewport",vw,vh);p.f("uCam2D",0,0,52);p.f("uFocus3D",focusX,focusY,focusZ);p.f("uTrig",(float)Math.cos(yaw),(float)Math.sin(yaw),(float)Math.cos(pitch),(float)Math.sin(pitch));p.f("uPersp",distance,Math.min(vw,vh)*1.24f);}
    private void uploadFluid(int buffer,float[] f){
        fluidData.clear();fluidData.put(f,32,(int)f[0]*12).flip();
        glBindBuffer(GL_ARRAY_BUFFER,buffer);
        // Orphan the previous backing store instead of waiting for an in-flight draw.
        glBufferData(GL_ARRAY_BUFFER,4200*12*4,null,GL_STREAM_DRAW);
        glBufferSubData(GL_ARRAY_BUFFER,0,(int)f[0]*48,fluidData);
    }
    private void uploadPair(float[] from,float[] to){
        count=(int)to[0];
        // Reuse the previous target buffer as the next source; only upload
        // changed endpoints, never upload per-refresh interpolated particles.
        if(from==uploadedTo&&from!=uploadedFrom){
            int swap=fluidVbo;fluidVbo=fluidFromVbo;fluidFromVbo=swap;
            float[] old=uploadedFrom;uploadedFrom=uploadedTo;uploadedTo=old;
            System.arraycopy(lightTo,0,lightFrom,0,4);
            if(uploadedTo!=null)updateImpact(uploadedTo,lightTo);
            glBindVertexArray(fluidVao);glBindBuffer(GL_ARRAY_BUFFER,fluidVbo);
            attrib(0,3,48,0);attrib(1,4,48,12);attrib(2,4,48,28);attrib(3,1,48,44);
            glBindBuffer(GL_ARRAY_BUFFER,fluidFromVbo);attrib(4,3,48,0);attrib(5,4,48,12);attrib(6,4,48,28);glBindVertexArray(0);
        }
        if(from!=uploadedFrom){uploadFluid(fluidFromVbo,from);updateImpact(from,lightFrom);uploadedFrom=from;}
        if(to!=uploadedTo){uploadFluid(fluidVbo,to);updateImpact(to,lightTo);uploadedTo=to;}
    }
    private void uploadSparks(float[] f){
        if(f==uploadedSparks)return;
        sparkCount=(int)f[1];sparkData.clear();sparkData.put(f,32+(int)f[0]*12,sparkCount*5).flip();
        glBindBuffer(GL_ARRAY_BUFFER,sparkVbo);glBufferSubData(GL_ARRAY_BUFFER,0,sparkCount*20,sparkData);uploadedSparks=f;
    }
    private void updateImpact(float[] f,float[] out){
        int n=(int)f[0];double sum=0,x=0,y=0,z=0;
        for(int i=0,o=32;i<n;i++,o+=12){float shock=Math.max(0,f[o+8]-.12f);float heat=Math.max(0,Math.min(1,(f[o+3]-1800)/4800));double weight=shock*shock*heat;sum+=weight;x+=weight*f[o];y+=weight*f[o+1];z+=weight*f[o+2];}
        if(sum>1e-6){out[0]=(float)(x/sum);out[1]=(float)(y/sum);out[2]=(float)(z/sum);out[3]=(float)Math.min(2.4,sum/Math.max(1,n)*24);}else{out[0]=out[1]=out[2]=out[3]=0;}
    }
    private void blendImpact(float t){
        float[] a=lightFrom[3]>0?lightFrom:lightTo,b=lightTo[3]>0?lightTo:lightFrom;
        impactX=FrameSmoother.mix(a[0],b[0],t);impactY=FrameSmoother.mix(a[1],b[1],t);impactZ=FrameSmoother.mix(a[2],b[2],t);
        impactStrength=FrameSmoother.mix(lightFrom[3],lightTo[3],t);
    }
    private void quad(){glDrawArrays(GL_TRIANGLES,0,3);}
    private void texture(int slot,int id){glActiveTexture(GL_TEXTURE0+slot);glBindTexture(GL_TEXTURE_2D,id);}
    private void bind(Target t){glBindFramebuffer(GL_FRAMEBUFFER,t.fbo);glViewport(0,0,t.w,t.h);}
    private static final class Target{int fbo,tex,depth,w,h;boolean hdr=true;}
    private Target target(int width,int height,boolean depth){
        Target t=new Target();t.w=width;t.h=height;int[] id=new int[1];glGenFramebuffers(1,id,0);t.fbo=id[0];glBindFramebuffer(GL_FRAMEBUFFER,t.fbo);glGenTextures(1,id,0);t.tex=id[0];glBindTexture(GL_TEXTURE_2D,t.tex);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA16F,width,height,0,GL_RGBA,GL_HALF_FLOAT,null);glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,t.tex,0);
        if(depth){glGenRenderbuffers(1,id,0);t.depth=id[0];glBindRenderbuffer(GL_RENDERBUFFER,t.depth);glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH_COMPONENT24,width,height);glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,t.depth);}
        if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE){t.hdr=false;glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,width,height,0,GL_RGBA,GL_UNSIGNED_BYTE,null);if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE){delete(t);throw new IllegalStateException("Framebuffer unsupported");}}
        return t;
    }
    private void delete(Target t){if(t==null)return;glDeleteFramebuffers(1,new int[]{t.fbo},0);glDeleteTextures(1,new int[]{t.tex},0);if(t.depth!=0)glDeleteRenderbuffers(1,new int[]{t.depth},0);}
    private Program program(String vert,String frag)throws Exception{return new Program(Simulation.asset(context,"shaders/"+vert+".glsl"),Simulation.asset(context,"shaders/"+frag+".glsl"));}
    private static int shader(int type,String src){int id=glCreateShader(type);glShaderSource(id,src);glCompileShader(id);int[] ok=new int[1];glGetShaderiv(id,GL_COMPILE_STATUS,ok,0);if(ok[0]==0){String log=glGetShaderInfoLog(id);glDeleteShader(id);throw new IllegalStateException(log);}return id;}
    private static final class Program{final int id;final Map<String,Integer> locations=new HashMap<>();Program(String v,String f){int vs=shader(GL_VERTEX_SHADER,v),fs=shader(GL_FRAGMENT_SHADER,f);id=glCreateProgram();glAttachShader(id,vs);glAttachShader(id,fs);glLinkProgram(id);glDeleteShader(vs);glDeleteShader(fs);int[] ok=new int[1];glGetProgramiv(id,GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(glGetProgramInfoLog(id));}void use(){glUseProgram(id);}int loc(String name){Integer n=locations.get(name);if(n==null){n=glGetUniformLocation(id,name);locations.put(name,n);}return n;}void i(String n,int x){glUniform1i(loc(n),x);}void f(String n,float x){glUniform1f(loc(n),x);}void f(String n,float x,float y){glUniform2f(loc(n),x,y);}void f(String n,float x,float y,float z){glUniform3f(loc(n),x,y,z);}void f(String n,float x,float y,float z,float w){glUniform4f(loc(n),x,y,z,w);}}
    private void fail(Throwable e){error=e.getClass().getSimpleName()+": "+e.getMessage();android.util.Log.e("Theia","Renderer failure",e);}
}
