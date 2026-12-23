package com.issisx.theia;
public final class FrameSmootherTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void near(float a,float b){check(Math.abs(a-b)<.0001f,a+" != "+b);}
    static float[] frame(float t,float x,int phase,int n,int spark){
        float[] f=new float[32+n*12+spark*5];f[0]=n;f[1]=spark;f[2]=t;f[3]=t*2;f[10]=x;f[20]=x;f[23]=1;
        for(int i=0;i<n;i++){int o=32+i*12;f[o]=x+i;f[o+3]=1000+x;f[o+6]=1;f[o+7]=phase;f[o+11]=i;}
        return f;
    }
    static FrameSmoother.Frame f(float[] data,long stamp,long epoch,long period){return new FrameSmoother.Frame(data,stamp,epoch,period);}
    static float pose(FrameSmoother s){return FrameSmoother.mix(s.from.data[32],s.to.data[32],s.alpha);}
    public static void main(String[] args){
        FrameSmoother s=new FrameSmoother();long t=1_000_000_000L,p=400_000_000L;
        float[] a=frame(0,0,0,2,0),b=frame(1,4,1,2,2),c=frame(2,8,2,2,0);
        FrameSmoother.Frame a0=f(a,t,1,0),b1=f(b,t+p,1,p),c2=f(c,t+p+p/2,1,p);
        check(s.sample(a0,t,false)==a,"paused exact");
        s.sample(b1,t+p,true);near(pose(s),0);
        for(int i=1;i<12;i++){
            float[] x=s.sample(b1,t+p+i*16_000_000L,true);
            check(pose(s)>0&&pose(s)<4,"intermediate GPU position");near(x[10],pose(s));
        }
        s.sample(c2,t+p+p/2,true);near(pose(s),2);check(s.to==b1,"early update waits without jumping");
        check(s.sparkFrame()==b,"exact spark set, no mismatched IDs");
        s.sample(c2,t+2*p,true);near(pose(s),4);check(s.from==b1&&s.to==c2,"next segment starts at solved endpoint");
        s.sample(c2,t+2*p+100_000_000L,true);check(pose(s)>4&&pose(s)<8,"continuous next segment");
        check(s.sample(c2,t+4*p,true)==c,"settles at exact real endpoint");
        check(s.sample(c2,t+5*p,true)==c,"no extrapolation");
        check(s.sample(b1,t+6*p,false)==b,"seek exact while paused");
        FrameSmoother.Frame reset=f(a,t+7*p,2,0);check(s.sample(reset,t+7*p,true)==a,"no interpolation across epoch");
        FrameSmoother.Frame changed=f(frame(3,9,1,3,0),t+8*p,2,p);check(s.sample(changed,t+8*p,true)==changed.data,"no interpolation across particle count");
        near(a[32],0);near(b[32],4);near(c[32],8);
        System.out.println("PASS FrameSmoother: 60Hz intermediate GPU poses, continuous segments, exact pause/seek/reset, discrete spark sets, immutable solver frames, no extrapolation");
    }
}
