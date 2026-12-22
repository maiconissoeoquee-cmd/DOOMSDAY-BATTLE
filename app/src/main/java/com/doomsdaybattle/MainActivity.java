package com.doomsdaybattle;

import android.app.Activity;
import android.os.Bundle;
import android.opengl.GLSurfaceView;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

public final class MainActivity extends Activity {
    static {
        System.loadLibrary("doomsday");
    }

    private static native void nativeCreated();
    private static native void nativeResize(int w, int h);
    private static native void nativeFrame(float dt);
    private static native void nativeTouch(int action, float x, float y, int w, int h);

    private GLSurfaceView surface;
    private MainMenuView menuView;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);

        FrameLayout root = new FrameLayout(this);
        surface = new GLSurfaceView(this);
        surface.setEGLContextClientVersion(3);
        surface.setRenderer(new GLSurfaceView.Renderer() {
            private long last;
            @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,
                    javax.microedition.khronos.egl.EGLConfig config) {
                nativeCreated();
                last = System.nanoTime();
            }
            @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl,
                    int w, int h) {
                nativeResize(w, h);
            }
            @Override public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl) {
                long now = System.nanoTime();
                float dt = Math.min((now - last) / 1_000_000_000f, 0.05f);
                last = now;
                nativeFrame(dt);
            }
        });
        surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        surface.setOnTouchListener((view, event) -> {
            nativeTouch(event.getActionMasked(), event.getX(), event.getY(),
                    view.getWidth(), view.getHeight());
            return true;
        });
        surface.setVisibility(View.GONE);

        menuView = new MainMenuView(this, () -> {
            menuView.setVisibility(View.GONE);
            surface.setVisibility(View.VISIBLE);
            surface.onResume();
        });

        root.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(menuView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    @Override
    protected void onPause() {
        if (surface != null) surface.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (surface != null && surface.getVisibility() == View.VISIBLE) surface.onResume();
    }

    @Override
    public void onBackPressed() {
        if (surface != null && surface.getVisibility() == View.VISIBLE) {
            surface.onPause();
            surface.setVisibility(View.GONE);
            menuView.setVisibility(View.VISIBLE);
            return;
        }
        if (menuView != null && menuView.goBack()) return;
        super.onBackPressed();
    }
}