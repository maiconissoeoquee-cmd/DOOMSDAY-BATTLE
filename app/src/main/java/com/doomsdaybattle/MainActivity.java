package com.doomsdaybattle;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;

public final class MainActivity extends Activity {
    private MainMenuView menuView;
    private CharacterSelectView characterView;
    private MapSelectView mapView;
    private FightGameView fightView;

    private int selectedCharacter = 0;
    private int selectedMap = 0;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);

        FrameLayout root = new FrameLayout(this);
        fightView = new FightGameView(this);
        fightView.setVisibility(View.GONE);
        fightView.setGraphicsQuality(getSharedPreferences("doomsday_settings", MODE_PRIVATE)
                .getInt("graphics_quality", 1));
        fightView.setControlScheme(getSharedPreferences("doomsday_settings", MODE_PRIVATE)
                .getInt("controls", 0));

        menuView = new MainMenuView(this, new MainMenuView.PlayListener() {
            @Override public void onPlay() {
                menuView.setVisibility(View.GONE);
                characterView.setVisibility(View.VISIBLE);
            }

            @Override public void onSettingsApplied(int graphics, int controls) {
                getSharedPreferences("doomsday_settings", MODE_PRIVATE)
                        .edit().putInt("graphics_quality", graphics)
                        .putInt("controls", controls).apply();
                fightView.setGraphicsQuality(graphics);
                fightView.setControlScheme(controls);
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

        root.addView(fightView, new FrameLayout.LayoutParams(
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
        fightView.setVisibility(View.VISIBLE);
        fightView.start(selectedCharacter, selectedMap);
    }

    @Override protected void onPause() {
        if (fightView != null) fightView.pauseGame();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (fightView != null && fightView.getVisibility() == View.VISIBLE) {
            fightView.resumeGame();
        }
    }

    @Override protected void onDestroy() {
        if (fightView != null) fightView.releaseRenderer();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (fightView != null && fightView.getVisibility() == View.VISIBLE) {
            fightView.stopGame();
            fightView.setVisibility(View.GONE);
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
