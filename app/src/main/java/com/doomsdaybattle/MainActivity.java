package com.doomsdaybattle;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.opengl.GLSurfaceView;
import android.view.View;
import android.widget.FrameLayout;

public final class MainActivity extends Activity {
    static { System.loadLibrary("doomsday"); }

    private static native void nativeCreated();
    private static native void nativeResize(int w, int h);
    private static native void nativeFrame(float dt);
    private static native void nativeTouch(int action, float x, float y, int w, int h);
    private static native void nativeConfigureMatch(int character, int map);
    private static native void nativeSetGraphics(int quality);

    private GLSurfaceView surface;
    private MainMenuView menuView;
    private CharacterSelectView characterView;
    private MapSelectView mapView;
    private volatile boolean surfaceReady = false;
    private int selectedCharacter = 0;
    private int selectedMap = 0;
    private int graphicsQuality = 1;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        graphicsQuality = getSharedPreferences("doomsday_settings", MODE_PRIVATE)
                .getInt("graphics_quality", 1);

        FrameLayout root = new FrameLayout(this);
        surface = new GLSurfaceView(this);
        surface.setPreserveEGLContextOnPause(true);
        surface.setEGLContextClientVersion(3);
        surface.setRenderer(new GLSurfaceView.Renderer() {
            private long last;
            @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,
                    javax.microedition.khronos.egl.EGLConfig config) {
                nativeCreated();
                surfaceReady = true;
                nativeSetGraphics(graphicsQuality);
                nativeConfigureMatch(selectedCharacter, selectedMap);
                last = System.nanoTime();
            }
            @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl,
                    int w, int h) { nativeResize(w, h); }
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

        menuView = new MainMenuView(this, new MainMenuView.PlayListener() {
            @Override public void onPlay() {
                menuView.setVisibility(View.GONE);
                characterView.setVisibility(View.VISIBLE);
            }
            @Override public void onSettingsApplied(int graphics, int controls) {
                graphicsQuality = graphics;
                if (surfaceReady) surface.queueEvent(() -> nativeSetGraphics(graphicsQuality));
            }
        });

        characterView = new CharacterSelectView(this, new CharacterSelectView.Listener() {
            @Override public void onContinue(int character) {
                selectedCharacter = character;
                characterView.setVisibility(View.GONE);
                mapView.setVisibility(View.VISIBLE);
            }
            @Override public void onBack() {
                characterView.setVisibility(View.GONE);
                menuView.setVisibility(View.VISIBLE);
            }
        });

        mapView = new MapSelectView(this, new MapSelectView.Listener() {
            @Override public void onStart(int map) {
                selectedMap = map;
                startMatch();
            }
            @Override public void onBack() {
                mapView.setVisibility(View.GONE);
                characterView.setVisibility(View.VISIBLE);
            }
        });

        root.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(menuView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(characterView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(mapView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        characterView.setVisibility(View.GONE);
        mapView.setVisibility(View.GONE);
        setContentView(root);
    }

    private void startMatch() {
        characterView.setVisibility(View.GONE);
        mapView.setVisibility(View.GONE);
        menuView.setVisibility(View.GONE);
        surface.setVisibility(View.VISIBLE);
        surface.onResume();
        if (surfaceReady) {
            final int character = selectedCharacter;
            final int map = selectedMap;
            final int quality = graphicsQuality;
            surface.queueEvent(() -> {
                nativeSetGraphics(quality);
                nativeConfigureMatch(character, map);
            });
        }
    }

    @Override protected void onPause() {
        if (surface != null) surface.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (surface != null && surface.getVisibility() == View.VISIBLE) surface.onResume();
    }

    @Override public void onBackPressed() {
        if (surface != null && surface.getVisibility() == View.VISIBLE) {
            surface.onPause();
            surface.setVisibility(View.GONE);
            menuView.setVisibility(View.VISIBLE);
            return;
        }
        if (mapView != null && mapView.getVisibility() == View.VISIBLE) {
            mapView.goBack();
            return;
        }
        if (characterView != null && characterView.getVisibility() == View.VISIBLE) {
            characterView.goBack();
            return;
        }
        if (menuView != null && menuView.goBack()) return;
        super.onBackPressed();
    }
}