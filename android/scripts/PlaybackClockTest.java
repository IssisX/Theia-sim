package com.issisx.theia;
public final class PlaybackClockTest {
    private static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    private static void near(float a,float b,float tolerance,String message){check(Math.abs(a-b)<=tolerance,message+": "+a+" vs "+b);}
    private static long calibrate(PlaybackClock c,long t,long cost){
        for(int i=0;i<4;i++){while(!c.due(t,1))t+=2_000_000L;c.completed(t,t+cost);t+=cost+2_000_000;}
        check(c.reference>0,"calibrated");return t;
    }
    private static int window(PlaybackClock c,long start,long cost,float rate,long duration){
        int steps=0;long t=start,end=start+duration;
        while(t<end){if(c.due(t,rate)){c.completed(t,t+cost);steps++;t+=cost;}t+=2_000_000L;}
        return steps;
    }
    public static void main(String[] args){
        PlaybackClock c=new PlaybackClock();long cost=80_000_000L,t=calibrate(c,1_000_000_000L,cost);
        float ref=c.reference;check(ref<30,"slow CPU baseline calibrated");
        int one=window(c,t,cost,1,20_000_000_000L);c.pause();t+=21_000_000_000L;
        int two=window(c,t,cost,2,20_000_000_000L);c.pause();t+=21_000_000_000L;
        int four=window(c,t,cost,4,20_000_000_000L);
        near((float)two/one,2,.2f,"2x real steps");check(four>two&&four<one*4,"4x uses all available CPU, not a fake 4x");
        check(c.achieved()>2&&c.achieved()<4,"measured CPU-limited multiplier");
        c.pause();t+=21_000_000_000L;
        int mid=window(c,t,cost,1.5f,20_000_000_000L);c.pause();t+=21_000_000_000L;
        int mid2=window(c,t,cost,2.5f,20_000_000_000L);c.pause();t+=21_000_000_000L;
        int max=window(c,t,cost,Float.POSITIVE_INFINITY,20_000_000_000L);
        near((float)mid/one,1.5f,.18f,"1.5x real steps");check(mid2>=two,"2.5x uses remaining capacity");
        check(max>=four,"Max has no artificial pacing ceiling");
        c.pause();check(c.actualSteps==0&&c.reference==ref,"pause resets measurement, not baseline");
        t+=21_000_000_000L;window(c,t,500_000_000L,4,20_000_000_000L);
        check(c.achieved()<4*.8f,"thermal/CPU limit reported honestly");
        c.reset();check(c.reference==0&&c.capacity==0&&c.achieved()==0,"new run calibrates");
        System.out.println("PASS PlaybackClock: fixed-step pacing, 1x/2x/4x ratios "+one+"/"+two+"/"+four+", 1.5x/2.5x/Max "+mid+"/"+mid2+"/"+max+", capacity limit, pause, reset");
    }
}
