package com.cybertitanium.myra;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

final class ScreenShare implements AutoCloseable{
    interface Listener{void frame(byte[] data);void ended();}
    final HandlerThread thread=new HandlerThread("myra-screen");
    final Handler handler;
    MediaProjection projection;
    ImageReader reader;
    VirtualDisplay display;
    volatile boolean closed=false;
    long last=0;
    final Listener listener;
    ScreenShare(Context context,int result,Intent data,Listener l) throws Exception {
        listener=l;thread.start();handler=new Handler(thread.getLooper());
        try{
            MediaProjectionManager m=context.getSystemService(MediaProjectionManager.class);
            projection=m.getMediaProjection(result,data);
            if(projection==null)throw new IllegalStateException();
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){close();}},handler);
            android.util.DisplayMetrics dm=context.getResources().getDisplayMetrics();
            int w=dm.widthPixels,h=dm.heightPixels;float scale=Math.min(1,720f/Math.max(w,h));
            w=Math.max(2,Math.round(w*scale));h=Math.max(2,Math.round(h*scale));
            reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
            reader.setOnImageAvailableListener(r->{
                try(Image image=r.acquireLatestImage()){
                    if(image==null||closed||SystemClock.elapsedRealtime()-last<1100)return;
                    last=SystemClock.elapsedRealtime();Image.Plane p=image.getPlanes()[0];ByteBuffer b=p.getBuffer();
                    int iw=image.getWidth(),ih=image.getHeight(),stride=p.getRowStride(),pixel=p.getPixelStride();
                    int[] colors=new int[iw*ih];for(int y=0;y<ih;y++)for(int x=0;x<iw;x++){int off=y*stride+x*pixel;int red=b.get(off)&255,green=b.get(off+1)&255,blue=b.get(off+2)&255;colors[y*iw+x]=0xff000000|(red<<16)|(green<<8)|blue;}
                    Bitmap actual=Bitmap.createBitmap(colors,iw,ih,Bitmap.Config.ARGB_8888);
                    ByteArrayOutputStream out=new ByteArrayOutputStream();actual.compress(Bitmap.CompressFormat.JPEG,65,out);actual.recycle();
                    if(!closed)listener.frame(out.toByteArray());
                }catch(Exception ignored){}
            },handler);
            display=projection.createVirtualDisplay("AQEEL AI visible screen",w,h,dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
            handler.postDelayed(this::close,5*60*1000);
        }catch(Exception e){close();throw e;}
    }
    @Override public synchronized void close(){if(closed)return;closed=true;if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)try{projection.stop();}catch(Exception ignored){}thread.quitSafely();listener.ended();}
}
