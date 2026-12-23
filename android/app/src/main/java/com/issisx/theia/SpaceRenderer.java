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
    private int w,h,sw,sh,empty,fluidVao,fluidVbo,sparkVao,sparkVbo;
    private Program backdrop,fluid,spark,extract,blur,composite;
    private Target scene,a,b,c,d;
    private int currentCap=-1,autoCap=1800;private long sampleStart=0;private int sampleFrames=0;
    private float impactX,impactY,impactZ,impactStrength;
    private float focusX,focusY,focusZ; private boolean first=true;
    private float[] uploaded; private int count,sparkCount;
    private final FloatBuffer fluidData=ByteBuffer.allocateDirect(4200*12*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final FloatBuffer sparkData=ByteBuffer.allocateDirect(4400*5*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private long last=0;private float animation=0;
    SpaceRenderer(Context c,Simulation s){context=c.getApplicationContext();simulation=s;}
    @Override public void onSurfaceCreated(GL10 unused,EGLConfig config){
        try{
            error=null;gpu=glGetString(GL_RENDERER);uploaded=null;count=sparkCount=0;scene=a=b=c=d=null;currentCap=-1;last=sampleStart=0;sampleFrames=0;
            backdrop=program("FULLSCREEN_VERT","BACKDROP_FRAG");fluid=program("FLUID_VERT","FLUID_FRAG");spark=program("SPARK_VERT","SPARK_FRAG");extract=program("FULLSCREEN_VERT","BLOOM_EXTRACT_FRAG");blur=program("FULLSCREEN_VERT","BLUR_FRAG");composite=program("FULLSCREEN_VERT","COMPOSITE_FRAG");
            int[] ids=new int[3];glGenVertexArrays(3,ids,0);empty=ids[0];fluidVao=ids[1];sparkVao=ids[2];
            int[] vbos=new int[2];glGenBuffers(2,vbos,0);fluidVbo=vbos[0];sparkVbo=vbos[1];
            glBindVertexArray(fluidVao);glBindBuffer(GL_ARRAY_BUFFER,fluidVbo);glBufferData(GL_ARRAY_BUFFER,4200*12*4,null,GL_DYNAMIC_DRAW);
            attrib(0,3,48,0);attrib(1,4,48,12);attrib(2,4,48,28);attrib(3,1,48,44);for(int i=0;i<4;i++)glVertexAttribDivisor(i,1);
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
        if(quality==0){if(measured<40f&&Math.max(sw,sh)>1152)autoCap=Math.max(1152,Math.round(Math.max(sw,sh)*.84f));else if(measured>54f&&autoCap<2160&&Math.max(sw,sh)<Math.max(w,h))autoCap=Math.min(2160,autoCap+180);}
        sampleStart=now;sampleFrames=0;
    }
    private void track(float[] f,float dt){
        if(f==null||(!follow&&!first))return;
        float fx=f[10],fy=f[11],fz=f[12];
        if(f[2]<.01f&&f[27]>.05f){float dx=f[24]-f[20],dy=f[25]-f[21],dz=f[26]-f[22];float len=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);float t=len>.001f?.5f+(f[27]-f[23])/(2f*len):.5f;fx=f[20]+dx*t;fy=f[21]+dy*t;fz=f[22]+dz*t;
            if(autoFrame){float min=Math.min(w,h),focal=min*1.24f,fit=2.8f;for(int i=20;i<=24;i+=4){float x=f[i]-fx,y=f[i+1]-fy,z=f[i+2]-fz,r=f[i+3];float rx=x*(float)Math.cos(yaw)-y*(float)Math.sin(yaw),ry=x*(float)Math.sin(yaw)+y*(float)Math.cos(yaw),py=ry*(float)Math.cos(pitch)-z*(float)Math.sin(pitch),pz=ry*(float)Math.sin(pitch)+z*(float)Math.cos(pitch);fit=Math.max(fit,Math.max((Math.abs(rx)+r)*focal/(w*.43f),(Math.abs(py)+r)*focal/(h*.43f))-pz+r*.5f);}distance=fit;}
        }
        float alpha=first?1:Math.min(1,dt*7);focusX+=(fx-focusX)*alpha;focusY+=(fy-focusY)*alpha;focusZ+=(fz-focusZ)*alpha;first=false;
    }
    @Override public void onDrawFrame(GL10 unused){
        if(error!=null||scene==null){glBindFramebuffer(GL_FRAMEBUFFER,0);glClearColor(.02f,.03f,.05f,1);glClear(GL_COLOR_BUFFER_BIT);return;}
        long now=System.nanoTime();float dt=last==0?.016f:Math.min(.1f,(now-last)/1e9f);if(last!=0&&now-last>500_000_000L){sampleStart=0;sampleFrames=0;}last=now;timing(now);animation+=dt;
        try{
            if(currentCap!=cap())resizeTargets(cap());
            float[] f=simulation.latest.get();if(f!=null&&f!=uploaded)upload(f);track(f,dt);
            float dpr=Math.max(1f,context.getResources().getDisplayMetrics().density*(float)sw/w),vw=sw/dpr,vh=sh/dpr;
            float effectiveBloom=Math.max(0,Math.min(1,bloom));boolean cine=cinematic&&visual==0;
            bind(scene);glDepthMask(true);glClearColor(.009f,.014f,.026f,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);glDisable(GL_DEPTH_TEST);glDepthMask(false);glDisable(GL_BLEND);
            glBindVertexArray(empty);backdrop.use();backdrop.f("uViewport",vw,vh);backdrop.f("uCamAngles",yaw,pitch);backdrop.f("uTime",animation);quad();
            if(f!=null&&count>0){
                fluid.use();glBindVertexArray(fluidVao);camera(fluid,vw,vh);fluid.f("uDpr",dpr);fluid.f("uVisMode",visual);fluid.f("uGlowEnabled",effectiveBloom>0?1:0);fluid.f("uBloomIntensity",effectiveBloom);fluid.f("uCutaway",cutaway?1:0);fluid.f("uIsStaged",f[2]<.05f?1:0);fluid.f("uSoftware",0);fluid.f("uCinema",cine?1:0);fluid.f("uImpactLight",impactX,impactY,impactZ,impactStrength);fluid.f("uEarthBody",f[20],f[21],f[22],f[23]);fluid.f("uTheiaBody",f[24],f[25],f[26],f[27]);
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
        }catch(Throwable e){fail(e);}
    }
    private void camera(Program p,float vw,float vh){p.f("uIs3D",1);p.f("uViewport",vw,vh);p.f("uCam2D",0,0,52);p.f("uFocus3D",focusX,focusY,focusZ);p.f("uTrig",(float)Math.cos(yaw),(float)Math.sin(yaw),(float)Math.cos(pitch),(float)Math.sin(pitch));p.f("uPersp",distance,Math.min(vw,vh)*1.24f);}
    private void upload(float[] f){count=(int)f[0];sparkCount=(int)f[1];updateImpact(f);fluidData.clear();fluidData.put(f,32,count*12).flip();glBindBuffer(GL_ARRAY_BUFFER,fluidVbo);glBufferSubData(GL_ARRAY_BUFFER,0,count*48,fluidData);sparkData.clear();sparkData.put(f,32+count*12,sparkCount*5).flip();glBindBuffer(GL_ARRAY_BUFFER,sparkVbo);glBufferSubData(GL_ARRAY_BUFFER,0,sparkCount*20,sparkData);uploaded=f;}
    private void updateImpact(float[] f){
        double sum=0,x=0,y=0,z=0;for(int i=0,o=32;i<count;i++,o+=12){float shock=Math.max(0,f[o+8]-.12f);float heat=Math.max(0,Math.min(1,(f[o+3]-1800)/4800));double weight=shock*shock*heat;sum+=weight;x+=weight*f[o];y+=weight*f[o+1];z+=weight*f[o+2];}
        if(sum>1e-6){impactX=(float)(x/sum);impactY=(float)(y/sum);impactZ=(float)(z/sum);impactStrength=(float)Math.min(2.4,sum/Math.max(1,count)*24);}else{impactStrength=0;}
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
