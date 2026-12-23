package com.issisx.theia;

import java.util.ArrayDeque;

/** A bounded look-ahead buffer of real solved states. The presentation clock
 * consumes consecutive states independently of irregular worker completion.
 * No extrapolation and no writes to the solver or recorder. */
final class FrameSmoother {
    static final int PREFILL=3, MAX_PENDING=4;
    static final class Frame {
        final float[] data;
        final long epoch;
        Frame(float[] data,long epoch){this.data=data;this.epoch=epoch;}
    }
    static final class Buffer {
        private final ArrayDeque<Frame> pending=new ArrayDeque<>(MAX_PENDING);
        private Frame latest,anchor;
        synchronized int depth(){return pending.size();}
        synchronized boolean hasRoom(){return pending.size()<MAX_PENDING;}
        synchronized void publish(Frame next,boolean continuous){
            boolean adjacent=continuous&&latest!=null&&next.epoch==latest.epoch
                &&next.data[0]==latest.data[0]&&next.data[2]>latest.data[2]
                &&next.data[28]==0&&latest.data[28]==0;
            if(adjacent&&pending.size()>=MAX_PENDING)throw new IllegalStateException("Presentation buffer overflow");
            latest=next;
            if(adjacent)pending.addLast(next);
            else {anchor=next;pending.clear();}
        }
        private void discardPending(){anchor=latest;pending.clear();}
    }
    Frame from,to;
    float alpha=1;
    boolean animating,buffering;
    long underruns;
    private Frame seenAnchor;
    private long last;
    private double pace;
    private final float[] header=new float[32];

    private void snap(Frame next){from=to=next;alpha=1;animating=false;pace=0;}
    private void begin(Buffer b){from=to;to=b.pending.removeFirst();alpha=0;animating=true;buffering=false;}
    float[] sample(Buffer b,long now,boolean live,float desiredSteps){
        synchronized(b){
            double dt=last==0?0:Math.min(.25,Math.max(0,(now-last)/1e9));
            last=now;
            if(b.latest==null){snap(null);seenAnchor=null;buffering=false;return null;}
            if(!live){if(to==null||to.epoch!=b.latest.epoch)underruns=0;b.discardPending();seenAnchor=b.anchor;snap(b.latest);buffering=false;return to.data;}
            if(seenAnchor!=b.anchor||to==null){
                if(to==null||to.epoch!=b.anchor.epoch)underruns=0;
                seenAnchor=b.anchor;snap(b.anchor);buffering=true;dt=0;
            }
            if(!animating){
                if(b.pending.size()<PREFILL||!(desiredSteps>0)){buffering=true;return to.data;}
                begin(b);pace=desiredSteps;dt=0;
            }
            // Cushion absorbs compute jitter; ease off before reaching the last
            // solved endpoint. At normal occupancy the selected speed is unchanged.
            double remaining=1-alpha+b.pending.size();
            double target=Math.max(0,desiredSteps)*Math.min(1,.45+.275*remaining);
            pace+=(target-pace)*(1-Math.exp(-dt/.16));
            double progress=alpha+dt*pace;
            while(progress>=1){
                progress-=1;
                if(b.pending.isEmpty()){
                    snap(to);buffering=true;underruns++;return to.data;
                }
                begin(b);
            }
            alpha=(float)Math.max(0,Math.min(1,progress));
            return interpolatedHeader();
        }
    }
    private float[] interpolatedHeader(){
        float[] a=from.data,b=to.data,discrete=alpha<.5f?a:b;
        System.arraycopy(discrete,0,header,0,32);
        header[2]=mix(a[2],b[2],alpha);header[3]=mix(a[3],b[3],alpha);
        for(int i=10;i<=13;i++)header[i]=mix(a[i],b[i],alpha);
        if((a[27]>.05f)==(b[27]>.05f)){
            for(int i=20;i<=27;i++)header[i]=mix(a[i],b[i],alpha);
        }
        return header;
    }
    static float mix(float a,float b,float t){return a+(b-a)*t;}
    float[] sparkFrame(){return alpha<.5f?from.data:to.data;}
}
