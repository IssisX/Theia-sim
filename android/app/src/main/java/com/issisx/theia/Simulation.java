package com.issisx.theia;

import android.content.Context;
import com.caoccao.javet.interop.V8Host;
import com.caoccao.javet.interop.V8Runtime;
import com.caoccao.javet.values.reference.V8ValueTypedArray;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** V8 is confined to a single worker. The GL and UI threads only read published frames. */
final class Simulation {
    static final int HEADER=32;
    final AtomicReference<float[]> latest=new AtomicReference<>();
    final AtomicReference<String> error=new AtomicReference<>();
    volatile boolean playing=false, suspended=false, ready=false;
    volatile float speed=1f, physicsFps=0f;
    volatile String preset="theia";
    private final ScheduledThreadPoolExecutor worker=new ScheduledThreadPoolExecutor(1);
    private V8Runtime runtime;
    private long lastTick=0;
    private double debt=0;
    Simulation(Context context) {
        Context app=context.getApplicationContext();
        worker.execute(()->{try{
            runtime=V8Host.getV8Instance().createV8Runtime();
            runtime.getExecutor(asset(app,"simulation.js")).executeVoid();
            publish("theia.reset('theia',45,1.04,0.15,1200,1337)");ready=true;
        }catch(Throwable e){fail(e);}});
        worker.scheduleWithFixedDelay(this::tick,0,8,TimeUnit.MILLISECONDS);
    }
    static String asset(Context c,String name)throws Exception{
        try(InputStream in=c.getAssets().open(name);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private void publish(String js)throws Exception{
        try(V8ValueTypedArray value=runtime.getExecutor(js).execute()){
            float[] f=value.toFloats();
            if(f==null||f.length<HEADER)throw new IllegalStateException("Invalid simulation frame");
            int n=(int)f[0],s=(int)f[1];
            if(n<0||n>4200||s<0||s>4400||f.length!=HEADER+n*12+s*5)throw new IllegalStateException("Invalid particle layout");
            latest.set(f);
        }
    }
    private void tick(){
        long now=System.nanoTime();double elapsed=lastTick==0?0:Math.min(.1,(now-lastTick)/1e9);lastTick=now;
        if(!ready||!playing||suspended||error.get()!=null){debt=0;return;}
        // Fixed simulation step; no unstable catch-up after thermal throttling or a paused Activity.
        debt=Math.min(2,debt+elapsed*30*speed);
        if(debt<1)return;debt-=1;
        try{long start=System.nanoTime();publish("theia.advance(0.036)");float rate=1e9f/Math.max(1,System.nanoTime()-start);physicsFps=physicsFps==0?rate:.9f*physicsFps+.1f*rate;}
        catch(Throwable e){fail(e);}
    }
    void reset(String p,float a,float v,float m,int n,int seed,float core,float spin,float eos,float viscosity){
        playing=false;
        if(!p.matches("theia|synestia|grazing|headon|equalmass|double"))return;
        if(!Float.isFinite(a)||!Float.isFinite(v)||!Float.isFinite(m)||!Float.isFinite(core)||!Float.isFinite(spin)||!Float.isFinite(eos)||!Float.isFinite(viscosity))return;
        submit(()->{publish("theia.reset('"+p+"',"+a+","+v+","+m+","+n+","+seed+","+core+","+spin+","+eos+","+viscosity+")");preset=p;debt=0;});
    }
    void step(){playing=false;submit(()->publish("theia.advance(0.036)"));}
    void seek(int i){playing=false;submit(()->publish("theia.seek("+Math.max(0,i)+")"));}
    void seekLatest(){playing=false;submit(()->publish("theia.seekLatest()"));}
    private interface Job{void run()throws Exception;}
    private void submit(Job job){if(!ready||error.get()!=null)return;worker.execute(()->{try{job.run();}catch(Throwable e){fail(e);}});}
    private void fail(Throwable e){playing=false;error.set(e.getClass().getSimpleName()+": "+e.getMessage());android.util.Log.e("Theia", "Simulation failure",e);}
    void close(){playing=false;suspended=true;worker.execute(()->{if(runtime!=null)try{runtime.close();}catch(Exception e){android.util.Log.e("Theia","Close",e);}});worker.shutdown();}
}
