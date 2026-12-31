package com.cybertitanium.myra;
import org.junit.Test;
import static org.junit.Assert.*;
public class AvatarRigTest {
 @Test public void geometryChanges(){AvatarRig r=new AvatarRig();float[] base=r.pose(0,0,0).clone(),speaking=r.pose(0,1,.6f).clone();int i=(Math.round(565f*AvatarRig.ROWS/1312f)*(AvatarRig.COLS+1)+Math.round(623f*AvatarRig.COLS/1199f))*2;assertTrue(Math.abs(base[i+1]-speaking[i+1])>5);}
 @Test public void playbackNotMic(){PlaybackMeter m=new PlaybackMeter();byte[] b=new byte[960];m.append(b,0,b.length);assertEquals(0,m.at(100).open,0.001);for(int i=0;i<480;i++){short v=(short)(Math.sin(i*.2)*6900);b[2*i]=(byte)v;b[2*i+1]=(byte)(v>>8);}m.append(b,0,b.length);assertTrue(m.at(550).open>.5);m.reset();assertEquals(0,m.at(550).open,.001);}
 @Test public void blinks(){assertEquals(1,AvatarRig.blink(2.8f),.001);assertEquals(0,AvatarRig.blink(3.3f),.001);}
}
