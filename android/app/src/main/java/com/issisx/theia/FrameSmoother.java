package com.issisx.theia;

/** Presentation clock for the GPU: interpolate only between real, immutable solved
 * states. Retain the current segment until it finishes; then consume the newest
 * available state. No extrapolation, no writes back to the solver. */
final class FrameSmoother {
    static final class Frame {
        final float[] data;
        final long stamp, epoch, period;
        Frame(float[] data,long stamp,long epoch,long period){
            this.data=data;this.stamp=stamp;this.epoch=epoch;this.period=period;
        }
    }
    Frame from,to;
    float alpha=1;
    boolean animating;
    private long start,duration;
    private final float[] header=new float[32];

    private void snap(Frame next){from=to=next;alpha=1;animating=false;}
    private boolean compatible(Frame next){
        return to!=null&&next.epoch==to.epoch&&next.data[0]==to.data[0]
            &&next.data[2]>to.data[2]&&next.data[28]==0&&to.data[28]==0;
    }
    float[] sample(Frame next,long now,boolean live){
        if(next==null){snap(null);return null;}
        if(!live||to==null||next.epoch!=to.epoch||next.data[0]!=to.data[0]
            ||next.data[28]!=0||(next!=to&&next.data[2]<=to.data[2])){
            snap(next);return next.data;
        }
        if(animating){
            alpha=Math.max(0,Math.min(1,(now-start)/(float)duration));
            if(alpha>=1)animating=false;
        }
        if(!animating&&next!=to){
            if(!compatible(next)){snap(next);return next.data;}
            from=to;to=next;
            long measured=from.period>0?next.stamp-from.stamp:next.period;
            long estimated=next.period>0?next.period:measured;
            duration=Math.max(16_000_000L,Math.min(5_000_000_000L,
                Math.max(estimated*3/4,Math.min(estimated*5/4,measured))));
            start=now;alpha=0;animating=true;
        }
        if(!animating)return to.data;
        float[] a=from.data,b=to.data,discrete=alpha<.5f?a:b;
        System.arraycopy(discrete,0,header,0,32);
        header[2]=mix(a[2],b[2],alpha);header[3]=mix(a[3],b[3],alpha);
        for(int i=10;i<=13;i++)header[i]=mix(a[i],b[i],alpha);
        // Staged-body descriptors change meaning at launch; don't mix with
        // missing bodies. Camera focus remains continuously smoothed.
        if((a[27]>.05f)==(b[27]>.05f)){
            for(int i=20;i<=27;i++)header[i]=mix(a[i],b[i],alpha);
        }
        return header;
    }
    static float mix(float a,float b,float t){return a+(b-a)*t;}
    float[] sparkFrame(){return alpha<.5f?from.data:to.data;}
}
