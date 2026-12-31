package com.cybertitanium.myra;
import android.content.Context;
import android.graphics.ImageFormat;
import android.hardware.camera2.*;
import android.media.*;
import android.os.*;
import android.util.Size;
import java.util.Collections;

final class CameraVision implements AutoCloseable {
    interface Listener{void frame(byte[] bytes);void error();}
    final HandlerThread thread=new HandlerThread("myra-camera");
    final Handler handler;final Listener listener;
    volatile boolean closed;CameraDevice device;CameraCaptureSession session;ImageReader reader;long last;
    CameraVision(Context c,Listener l){
        listener=l;thread.start();handler=new Handler(thread.getLooper());
        try{
            CameraManager m=c.getSystemService(CameraManager.class);
            String chosen=null;for(String id:m.getCameraIdList()){
                if(chosen==null)chosen=id;Integer facing=m.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);if(facing!=null&&facing==CameraCharacteristics.LENS_FACING_BACK){chosen=id;break;}
            }
            if(chosen==null)throw new IllegalStateException();
            Size[] sizes=m.getCameraCharacteristics(chosen).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(ImageFormat.JPEG);
            Size selected=sizes[0];for(Size s:sizes)if(Math.abs(s.getWidth()-640)+Math.abs(s.getHeight()-480)<Math.abs(selected.getWidth()-640)+Math.abs(selected.getHeight()-480))selected=s;
            reader=ImageReader.newInstance(selected.getWidth(),selected.getHeight(),ImageFormat.JPEG,2);
            reader.setOnImageAvailableListener(r->{
                try(Image im=r.acquireLatestImage()){if(im==null||closed||SystemClock.elapsedRealtime()-last<1050)return;last=SystemClock.elapsedRealtime();java.nio.ByteBuffer b=im.getPlanes()[0].getBuffer();byte[] x=new byte[b.remaining()];b.get(x);listener.frame(x);} catch(Exception ignored){}
            },handler);
            m.openCamera(chosen,new CameraDevice.StateCallback(){
                @Override public void onOpened(CameraDevice d){if(closed){d.close();return;}device=d;
                    try{d.createCaptureSession(Collections.singletonList(reader.getSurface()),new CameraCaptureSession.StateCallback(){
                        @Override public void onConfigured(CameraCaptureSession s){if(closed){s.close();return;}session=s;capture();}
                        @Override public void onConfigureFailed(CameraCaptureSession s){fail();}
                    },handler);}catch(Exception e){fail();}
                }
                @Override public void onDisconnected(CameraDevice d){d.close();fail();}
                @Override public void onError(CameraDevice d,int error){d.close();fail();}
            },handler);
        }catch(Exception e){fail();}
    }
    void capture(){if(closed)return;try{CaptureRequest.Builder r=device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);r.addTarget(reader.getSurface());r.set(CaptureRequest.JPEG_QUALITY,(byte)65);session.capture(r.build(),null,handler);handler.postDelayed(this::capture,1100);}catch(Exception e){fail();}}
    void fail(){if(!closed){close();listener.error();}}
    @Override public synchronized void close(){if(closed)return;closed=true;if(session!=null)session.close();if(device!=null)device.close();if(reader!=null)reader.close();thread.quitSafely();}
}
