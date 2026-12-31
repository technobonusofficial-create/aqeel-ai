package com.cybertitanium.myra;

/** PCM playback timeline, not microphone RMS; sampled at AudioTrack's playback position. */
final class PlaybackMeter {
    static final class Pose {final float open,wide;Pose(float a,float b){open=a;wide=b;}}
    static final Pose SILENT=new Pose(0,0);
    private final long[] start=new long[160],end=new long[160];
    private final Pose[] poses=new Pose[160];
    private int next;private long written;
    synchronized void reset(){next=0;written=0;java.util.Arrays.fill(poses,null);}
    synchronized void append(byte[] b,int offset,int length){
        int n=length/2;if(n<1)return;double power=0;int crossings=0,prev=0;
        for(int i=0;i<n;i++){int j=offset+i*2;int v=(short)((b[j]&255)|(b[j+1]<<8));power+=(double)v*v;if(i>0&&(v<0)!=(prev<0))crossings++;prev=v;}
        float rms=(float)Math.sqrt(power/n);
        float open=(float)Math.pow(Math.max(0,Math.min(1,(rms-190)/4750)),.70);
        float wide=Math.max(0,Math.min(1,(crossings/(float)n)*6f));
        start[next]=written;written+=n;end[next]=written;poses[next]=new Pose(open,wide);next=(next+1)%poses.length;
    }
    synchronized Pose at(long frame){
        for(int i=1;i<=poses.length;i++){int index=(next-i+poses.length)%poses.length;if(poses[index]!=null&&frame>=start[index]&&frame<end[index])return poses[index];}
        return SILENT;
    }
}
