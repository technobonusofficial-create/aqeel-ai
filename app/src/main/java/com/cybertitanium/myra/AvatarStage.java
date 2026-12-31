package com.cybertitanium.myra;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Original rendered avatar + animated instrument diagram; no camera data used. */
final class AvatarStage extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Bitmap avatar;
    final AvatarRig rig=new AvatarRig();
    float lips=0,wide=0;
    LiveClient voice;
    final long start=SystemClock.elapsedRealtime();
    float level, shown;
    boolean live,armed;
    String mode="OFFLINE";
    AvatarStage(Context c){super(c);avatar=BitmapFactory.decodeResource(getResources(),R.drawable.myra_avatar);setContentDescription("AQEEL avatar and status diagram");}
    void update(float value,boolean active,boolean wake,String state,LiveClient client){voice=client;level=Math.max(0,Math.min(1,value));live=active;armed=wake;
        String n=state.toLowerCase(java.util.Locale.ROOT);mode=n.contains("connect")?"LINKING":n.contains("speaking")?"SPEAKING":active?"LIVE":wake?"WAKE":"STANDBY";invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        float t=(SystemClock.elapsedRealtime()-start)/1000f;
        PlaybackMeter.Pose pose=voice==null?PlaybackMeter.SILENT:voice.mouthPose();
        lips+=(pose.open-lips)*(pose.open>lips?.62f:.39f);wide+=(pose.wide-wide)*.32f;
        shown+=((Math.max(level,pose.open))-shown)*.22f;
        float scale=Math.min(w/340f,h/290f);
        c.save();c.translate(w/2,h/2);c.scale(scale,scale);c.translate(-170,-145);
        p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(130,125,155,new int[]{0x55497DC5,0x33214485,0x00142645},null,Shader.TileMode.CLAMP));c.drawCircle(130,125,155,p);p.setShader(null);
        // Fine line HUD behind portrait, rather than the V2 central glowing orb.
        p.setStrokeWidth(.65f);p.setStyle(Paint.Style.STROKE);p.setColor(0x294A8FC7);c.drawRoundRect(11,18,329,271,24,24,p);
        p.setColor(0x596CA4D8);c.drawLine(21,39,21,75,p);c.drawLine(21,39,47,39,p);c.drawLine(319,250,319,230,p);c.drawLine(319,250,294,250,p);
        float bob=(float)Math.sin(t*1.6f)*1.35f;
        if(avatar!=null){
            float aw=219,ah=aw*avatar.getHeight()/avatar.getWidth();
            RectF dest=new RectF(16,24+bob,16+aw,24+bob+ah);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
            c.save();c.translate(dest.left,dest.top);c.scale(aw/1199f,ah/1312f);
            c.rotate((float)Math.sin(t*.52f)*.65f,620,690);
            c.drawBitmapMesh(avatar,AvatarRig.COLS,AvatarRig.ROWS,rig.pose(t,lips,wide),0,null,0,p);
            drawMouth(c,lips,wide);
            c.restore();
            p.setShader(new LinearGradient(0,216,0,269,new int[]{0x00081020,0xE5081020},null,Shader.TileMode.CLAMP));c.drawRect(16,216,235,269,p);p.setShader(null);
        }
        // Side instrument, with true session state and actual mic level during live conversation.
        float cx=269,cy=118,r=37;
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(.7f);p.setColor(0x663F77AA);c.drawCircle(cx,cy,r+8,p);c.drawCircle(cx,cy,r-7,p);
        for(int i=0;i<24;i++){double a=Math.PI*2*i/24;float rr=r+4;p.setColor(i%4==0?0xB08CCFFB:0x50598DB6);c.drawLine(cx+(float)Math.cos(a)*rr,cy+(float)Math.sin(a)*rr,cx+(float)Math.cos(a)*(rr+3),cy+(float)Math.sin(a)*(rr+3),p);}
        p.setStrokeWidth(1.6f);p.setColor(live?0xFFE0F7FF:armed?0xFF83CFFF:0x806886A5);
        c.drawArc(new RectF(cx-r,cy-r,cx+r,cy+r),-90+t*25,live?95+shown*180:66,false,p);
        p.setColor(0xB5499ADB);c.drawArc(new RectF(cx-r+11,cy-r+11,cx+r-11,cy+r-11),180-t*38,102,false,p);
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(8.5f);p.setColor(0xFFD5F3FF);c.drawText(mode,cx,cy+3,p);
        p.setStrokeWidth(1.4f);p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<13;i++){float x=246+i*3.7f;float a=live?(2+shown*14*(.35f+.65f*(float)Math.abs(Math.sin(t*7+i*.7)))):1.8f;p.setColor(live?0xDDA7E7FF:0x665B91BD);c.drawLine(x,178-a,x,178+a,p);}
        p.setStyle(Paint.Style.FILL);p.setTextSize(7.8f);p.setColor(0xA4BED8EF);c.drawText(live?"VOICE LINK":armed?"WAKE ENGINE":"VOICE LINK",cx,198,p);
        p.setTextAlign(Paint.Align.LEFT);p.setTextSize(9);p.setColor(0xC8C0DEFA);c.drawText("AQEEL",29,253,p);
        p.setTextSize(7);p.setColor(0x829CC6E9);c.drawText("PERSONAL ASSISTANT",29,264,p);
        c.restore();if(isShown())postInvalidateDelayed(33);
    }
    void drawMouth(Canvas c,float opening,float shape){
        // The original smile has a tilted lip seam; animate its interior only during speech.
        float a=AvatarRig.smooth(opening);if(a<.035f)return;
        c.save();c.rotate(-6.5f,623,542);
        float half=49f+(shape-.5f)*10f, top=542f-8f*a,bottom=542f+16f*a;
        Path inner=new Path();inner.moveTo(623-half,542);inner.cubicTo(603,top-2,642,top-3,623+half,542);inner.cubicTo(650,bottom+4,593,bottom+5,623-half,542);inner.close();
        p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,top,0,bottom,0xFF431B24,0xFF7D3943,Shader.TileMode.CLAMP));c.drawPath(inner,p);p.setShader(null);
        if(a>.45f){c.save();c.clipPath(inner);p.setColor(0xE4FFD8CE);c.drawRoundRect(new RectF(591,top-2,654,top+5.2f*a),4,4,p);c.restore();}
        c.restore();
    }
}
