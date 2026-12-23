package com.issisx.theia;
public final class FrameSmootherTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void near(float a,float b,float eps,String m){check(Math.abs(a-b)<=eps,m+": "+a+" != "+b);}
    static FrameSmoother.Frame frame(int step,long epoch,int particles,boolean replay){
        float[] a=new float[32+particles*12+(step%2)*10];
        a[0]=particles;a[1]=(step%2)*2;a[2]=step*.036f;a[3]=step*.1f;
        a[10]=step;a[20]=step;a[23]=1;a[28]=replay?1:0;
        for(int i=0;i<particles;i++){int o=32+i*12;a[o]=step+i;a[o+3]=1000+step;a[o+6]=1;a[o+7]=step%3;a[o+11]=i;}
        return new FrameSmoother.Frame(a,epoch);
    }
    static float pose(FrameSmoother s){return FrameSmoother.mix(s.from.data[32],s.to.data[32],s.alpha);}
    static void exactAndDiscontinuities(){
        FrameSmoother s=new FrameSmoother();FrameSmoother.Buffer b=new FrameSmoother.Buffer();long now=1_000_000_000L;
        FrameSmoother.Frame zero=frame(0,1,2,false);b.publish(zero,false);
        check(s.sample(b,now,false,4)==zero.data,"paused exact");
        FrameSmoother.Frame one=frame(1,1,2,false),two=frame(2,1,2,false),three=frame(3,1,2,false);
        b.publish(one,true);b.publish(two,true);
        check(s.sample(b,now+100_000_000,true,4)==zero.data&&s.buffering,"wait for real lookahead");
        b.publish(three,true);now+=200_000_000;
        s.sample(b,now,true,4);near(pose(s),0,1e-6f,"startup anchor");
        float[] header=s.sample(b,now+125_000_000,true,4);near(pose(s),.5f,1e-5f,"middle of actual state segment");near(header[10],pose(s),1e-6f,"camera header follows interpolated pose");
        check(s.sparkFrame()==one.data,"spark set exact, no mismatched slots");
        s.sample(b,now+250_000_000,true,4);near(pose(s),1,1e-5f,"consecutive boundary");check(s.from==one&&s.to==two,"next consecutive real endpoint");
        check(s.sample(b,now+300_000_000,false,4)==three.data&&b.depth()==0,"pause exact latest, discard only presentation queue");
        FrameSmoother.Frame seek=frame(1,2,2,true);b.publish(seek,false);check(s.sample(b,now+400_000_000,false,4)==seek.data,"seek exact");
        FrameSmoother.Frame reset=frame(0,3,3,false);b.publish(reset,false);check(s.sample(b,now+500_000_000,true,4)==reset.data,"no interpolation across reset/count change");
        near(one.data[32],1,0,"immutable one");near(two.data[32],2,0,"immutable two");
    }
    // Irregular real-state deliveries with 60/120Hz display sampling. Includes
    // a repeated 3.3x compute-time spike, and a prolonged worker outage.
    static void jitter(int hz,float selected){
        FrameSmoother s=new FrameSmoother();FrameSmoother.Buffer b=new FrameSmoother.Buffer();long t0=1_000_000_000L;
        b.publish(frame(0,1,2,false),false);s.sample(b,t0,false,selected);
        double[] costs={.035,.062,.045,.165,.025,.050,.043,.090,.030,.080};
        double complete=costs[0];int step=0,moving=0,held=0;boolean started=false;float prev=0;double minDelta=99,maxDelta=0;
        int measured=0;
        for(int i=0;i<15*hz;i++){
            double t=i/(double)hz;
            if(t>=complete&&b.hasRoom()){
                step++;b.publish(frame(step,1,2,false),true);complete=t+costs[step%costs.length];
            }
            float[] h=s.sample(b,t0+Math.round(t*1e9),true,selected);
            float pos=pose(s);check(pos>=prev-1e-5f,"monotonic rendered position");check(pos<=step+1e-5f,"never predicts beyond solved state");
            check(b.depth()<=FrameSmoother.MAX_PENDING,"bounded queue");near(h[10],pos,2e-4f,"header and particle clocks agree");
            if(started&&t>1){float delta=pos-prev;if(delta>1e-6f){moving++;minDelta=Math.min(minDelta,delta);maxDelta=Math.max(maxDelta,delta);}else held++;measured++;}
            started|=s.animating;prev=pos;
        }
        check(s.underruns==0,"ordinary jitter exhausted lookahead at "+selected+" steps/s");
        check(moving>measured*.98,"regular motion: "+moving+" moving, "+held+" held");
        check(maxDelta<=selected/hz*1.03+1e-5,"no catch-up jumps");
        check(prev>selected*13,"selected visual rate progresses: "+prev);
        // Explicit producer starvation: hold a real endpoint and report it;
        // never invent frames or jump to an unsolved pose.
        for(int i=15*hz;i<20*hz;i++){
            s.sample(b,t0+Math.round(i/(double)hz*1e9),true,selected);
            check(pose(s)<=step+1e-5f,"no extrapolation on outage");
        }
        near(pose(s),step,1e-5f,"outage ends at computed endpoint");check(s.buffering&&s.underruns==1,"outage visible and counted once");
        s.sample(b,t0+21_000_000_000L,false,selected);check(s.underruns==1,"pause preserves experiment underrun count");
        b.publish(frame(0,2,2,false),false);s.sample(b,t0+22_000_000_000L,false,selected);check(s.underruns==0,"new experiment resets underrun count even while paused");
        System.out.printf(java.util.Locale.US,"PASS %d Hz, %.1f steps/s: %d moving, %d held after warmup; per-refresh displacement %.4f..%.4f; starvation bounded%n",hz,selected,moving,held,minDelta,maxDelta);
    }
    public static void main(String[] args){exactAndDiscontinuities();for(int hz:new int[]{60,120})for(float rate:new float[]{2f,4f,8f})jitter(hz,rate);System.out.println("PASS FrameSmoother: real lookahead, no ordinary jitter stalls, consecutive endpoints, exact pause/seek/reset and no extrapolation");}
}
