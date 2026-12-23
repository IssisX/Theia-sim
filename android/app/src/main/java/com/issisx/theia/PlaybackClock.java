package com.issisx.theia;

/** Wall-clock pacing only. All calls to the physics engine still use the same fixed step.
 *  Calibrate once per experiment with headroom for faster playback, then report achieved rate rather
 *  than silently treating a CPU-limited requested rate as an achieved rate. */
final class PlaybackClock {
    private long lastStart, windowStart;
    private int warmup, intervals;
    private float request=Float.NaN;
    volatile float capacity, reference, actualSteps;
    static final float HEADROOM=2f;
    boolean due(long now,float rate){return due(now,rate,false);}
    boolean due(long now,float rate,boolean prefetch){
        if(rate!=request){request=rate;windowStart=0;intervals=0;actualSteps=0;}
        if(!prefetch&&reference>0&&lastStart!=0&&Float.isFinite(rate)&&now-lastStart<1e9/(reference*rate))return false;
        lastStart=now;return true;
    }
    void completed(long start,long end){
        // Include the minimum worker scheduling gap when estimating sustainable throughput.
        float available=(float)(1e9/Math.max(1,end-start+2_000_000L));
        capacity=capacity==0?available:.75f*capacity+.25f*available;
        if(warmup<4){
            warmup++;reference=Math.min(30f,.85f*capacity/HEADROOM);windowStart=0;intervals=0;
            return;
        }
        if(windowStart==0){windowStart=end;intervals=0;return;}
        intervals++;
        long elapsed=end-windowStart;
        if(elapsed>=900_000_000L && intervals>=2){
            actualSteps=(float)(intervals*1e9/elapsed);windowStart=end;intervals=0;
        }
    }
    float achieved(){return reference>0?actualSteps/reference:0;}
    float presentationRate(float rate){float available=capacity,base=reference;if(available<=0||base<=0)return 0;return Float.isInfinite(rate)?available:Math.min(available,base*rate);}
    void pause(){lastStart=windowStart=0;intervals=0;actualSteps=0;request=Float.NaN;}
    void reset(){pause();capacity=reference=0;warmup=0;}
}
