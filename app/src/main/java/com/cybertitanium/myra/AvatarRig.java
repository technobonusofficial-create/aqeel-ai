package com.cybertitanium.myra;

/** Lightweight 2.5D deformation rig calibrated for the original portrait, 1199x1312. */
final class AvatarRig {
    static final int COLS=72, ROWS=80, COUNT=(COLS+1)*(ROWS+1);
    final float[] mesh=new float[COUNT*2],baseX=new float[COUNT],baseY=new float[COUNT],
        lidY=new float[COUNT],eyeGaze=new float[COUNT],jawY=new float[COUNT],lipX=new float[COUNT],
        hairLeft=new float[COUNT],hairRight=new float[COUNT];
    AvatarRig(){
        for(int y=0;y<=ROWS;y++)for(int x=0;x<=COLS;x++){
            int i=y*(COLS+1)+x;float px=x*1199f/COLS,py=y*1312f/ROWS;baseX[i]=px;baseY[i]=py;
            float left=bell(px,py,520,384,53,31),right=bell(px,py,686,367,54,32);
            lidY[i]=-.93f*((py-384)*left+(py-367)*right);
            eyeGaze[i]=bell(px,py,520,384,29,20)+bell(px,py,686,367,31,20);
            float line=545f-(px-623)*.12f;
            float near=bell(px,py,623,545,72,43);
            jawY[i]=(py>=line?22f:-10f)*near*Math.min(1,Math.abs(py-line)/13f)+9f*bell(px,py,625,600,95,60);
            lipX[i]=(px-623)*.12f*near;
            // Hair weights keep eye/nose/mouth untouched, moving the strands mostly at the tips.
            hairLeft[i]=bell(px,py,315,690,150,330)*smooth((465-px)/155f)*smooth((py-160)/300f);
            hairRight[i]=bell(px,py,902,590,120,290)*smooth((px-770)/145f)*smooth((py-150)/300f);
        }
    }
    static float smooth(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    static float bell(float x,float y,float cx,float cy,float rx,float ry){float a=(x-cx)/rx,b=(y-cy)/ry;return (float)Math.exp(-.5*(a*a+b*b));}
    static float blink(float t){
        float phase=t%13.7f;
        return Math.max(pulse(phase,2.8f,.17f),Math.max(pulse(phase,7.6f,.16f),pulse(phase,12.0f,.16f)));
    }
    static float pulse(float t,float at,float span){float n=Math.abs(t-at)/span;return n>=1?0:smooth(1-n);}
    float[] pose(float t,float mouth,float wide){
        float blink=blink(t);float gx=4.2f*(float)Math.sin(t*.73f)+1.3f*(float)Math.sin(t*1.9f),gy=1.8f*(float)Math.sin(t*1.15f);
        float hl=12f*(float)Math.sin(t*1.9f)+5f*(float)Math.sin(t*2.67f),hr=10f*(float)Math.sin(t*1.45f+1.4f);
        mouth=smooth(mouth);wide=Math.max(0,Math.min(1,wide));
        for(int i=0;i<COUNT;i++){
            mesh[2*i]=baseX[i]+eyeGaze[i]*gx*(1-blink)+hairLeft[i]*hl+hairRight[i]*hr+lipX[i]*mouth*(wide-.25f);
            mesh[2*i+1]=baseY[i]+lidY[i]*blink+eyeGaze[i]*gy*(1-blink)+jawY[i]*mouth+hairLeft[i]*hr*.22f-hairRight[i]*hl*.19f;
        }
        return mesh;
    }
}
