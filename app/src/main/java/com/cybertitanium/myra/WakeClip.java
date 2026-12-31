package com.cybertitanium.myra;
import java.io.ByteArrayOutputStream;
import java.util.ArrayDeque;

/** Bounded RAM-only pre-roll + post-wake speech. No disk writes. 16 kHz mono PCM16. */
final class WakeClip {
    private final ArrayDeque<byte[]> frames=new ArrayDeque<>();
    private final ByteArrayOutputStream speech=new ByteArrayOutputStream();
    private int ringBytes,afterBytes,quietBytes;private boolean capturing;
    static final int RATE_BYTES=32000,PRE_ROLL=44800,MAX_AFTER=RATE_BYTES*8;
    void add(byte[] data,int n){
        if(n<=0)return;
        byte[] b=java.util.Arrays.copyOf(data,n);
        if(!capturing){frames.addLast(b);ringBytes+=n;while(ringBytes>PRE_ROLL&&!frames.isEmpty())ringBytes-=frames.removeFirst().length;return;}
        speech.write(b,0,b.length);afterBytes+=b.length;
        double power=0;int count=0;
        for(int i=0;i+1<b.length;i+=2){short v=(short)((b[i]&255)|(b[i+1]<<8));power+=(double)v*v;count++;}
        double rms=Math.sqrt(power/Math.max(1,count));
        if(rms<350)quietBytes+=b.length;else quietBytes=0;
    }
    void trigger(){
        if(capturing)return;capturing=true;
        while(!frames.isEmpty()){byte[] b=frames.removeFirst();speech.write(b,0,b.length);}ringBytes=0;
    }
    boolean finished(){return capturing&&(afterBytes>=MAX_AFTER||(afterBytes>=RATE_BYTES*1.4&&quietBytes>=RATE_BYTES*.8));}
    byte[] clip(){return speech.toByteArray();}
}
