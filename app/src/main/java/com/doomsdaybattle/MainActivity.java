package com.doomsdaybattle;
import android.app.Activity;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
public final class MainActivity extends Activity {
 static { System.loadLibrary("doomsday"); }
 private static native void nativeCreated();
 private static native void nativeResize(int w,int h);
 private static native void nativeFrame(float dt);
 private static native void nativeTouch(int action,float x,float y,int w,int h);
 private GLSurfaceView surface;
 @Override public void onCreate(Bundle b) {
  super.onCreate(b);
  getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);
  surface=new GLSurfaceView(this);
  surface.setEGLContextClientVersion(3);
  surface.setRenderer(new GLSurfaceView.Renderer() {
   long last;
   public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,javax.microedition.khronos.egl.EGLConfig c){nativeCreated();last=System.nanoTime();}
   public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl,int w,int h){nativeResize(w,h);}
   public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl){long n=System.nanoTime();float dt=Math.min((n-last)/1e9f,.05f);last=n;nativeFrame(dt);}
  });
  surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
  surface.setOnTouchListener((v,e)->{nativeTouch(e.getActionMasked(),e.getX(),e.getY(),v.getWidth(),v.getHeight());return true;});
  setContentView(surface);
 }
 @Override protected void onPause(){super.onPause();if(surface!=null)surface.onPause();}
 @Override protected void onResume(){super.onResume();if(surface!=null)surface.onResume();}
}