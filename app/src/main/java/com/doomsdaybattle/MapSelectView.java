package com.doomsdaybattle;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

public final class MapSelectView extends View {
    public interface Listener {
        void onStart(int map);
        void onBack();
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Listener listener;
    private final RectF[] cards = {new RectF(), new RectF()};
    private final RectF back = new RectF();
    private final RectF play = new RectF();
    private int selected = 0;

    private static final String[] MAP_NAMES = {
            "CIDADE NEON", "BASE DOS VINGADORES EM RUÍNAS"
    };
    private static final String[] MAP_SUBTITLES = {
            "Distrito urbano • noite", "Complexo destruído • entardecer"
    };

    public MapSelectView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void goBack() { if (listener != null) listener.onBack(); }

    private void fill(int color) {
        p.setColor(color); p.setShader(null); p.setStyle(Paint.Style.FILL);
    }

    private void text(Canvas c, String value, float x, float y, float size,
                      int color, Paint.Align align, boolean bold) {
        fill(color); p.setTextSize(size); p.setTextAlign(align);
        p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed",
                bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
        c.drawText(value, x, y, p);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xff080c13, 0xff14202a, 0xff20151c}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p); p.setShader(null);

        text(c, "ESCOLHA A ARENA", w * .06f, h * .14f, h * .075f,
                0xfff4f1e9, Paint.Align.LEFT, true);
        text(c, "SELECIONE O MAPA PARA INICIAR A LUTA", w * .06f, h * .205f,
                h * .021f, 0xff9ba9aa, Paint.Align.LEFT, false);

        cards[0].set(w * .055f, h * .27f, w * .475f, h * .59f);
        cards[1].set(w * .525f, h * .27f, w * .945f, h * .59f);
        drawMapCard(c, cards[0], 0, selected == 0);
        drawMapCard(c, cards[1], 1, selected == 1);

        text(c, MAP_NAMES[0], cards[0].centerX(), h * .655f, h * .032f,
                selected == 0 ? 0xffffb79e : 0xffe8e8e2, Paint.Align.CENTER, true);
        text(c, MAP_SUBTITLES[0], cards[0].centerX(), h * .695f, h * .019f,
                0xff9eaaad, Paint.Align.CENTER, false);
        text(c, MAP_NAMES[1], cards[1].centerX(), h * .655f, h * .032f,
                selected == 1 ? 0xffffb79e : 0xffe8e8e2, Paint.Align.CENTER, true);
        text(c, MAP_SUBTITLES[1], cards[1].centerX(), h * .695f, h * .019f,
                0xff9eaaad, Paint.Align.CENTER, false);

        back.set(w * .055f, h * .84f, w * .25f, h * .95f);
        play.set(w * .34f, h * .82f, w * .67f, h * .96f);
        drawAction(c, back, "VOLTAR", false, h);
        drawAction(c, play, "JOGAR", true, h);
        text(c, "MODO 1 VS 1  •  JOGADOR CONTRA CPU",
                w * .96f, h * .94f, h * .018f, 0xff839695, Paint.Align.RIGHT, false);
    }

    private void drawAction(Canvas c, RectF r, String label, boolean primary, float h) {
        fill(primary ? 0xff8d2934 : 0xff1b2932);
        c.drawRoundRect(r, 10, 10, p);
        fill(primary ? 0xffffad9d : 0xff65747a);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f);
        c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL);
        text(c, label, r.centerX(), r.centerY() + h * .014f,
                h * .033f, 0xfff5f1e9, Paint.Align.CENTER, true);
    }

    private void drawMapCard(Canvas c, RectF r, int map, boolean active) {
        c.save(); c.clipRect(r);
        if (map == 0) drawNeonCity(c, r); else drawRuinedBase(c, r);
        c.restore();
        fill(active ? 0xffffa89a : 0xff59666e);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(active ? 4f : 1.5f);
        c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL);
        if (active) text(c, "SELECIONADO", r.right - r.height() * .02f,
                r.top + r.height() * .04f, r.height() * .052f,
                0xffffd1ba, Paint.Align.RIGHT, true);
    }

    private void drawNeonCity(Canvas c, RectF r) {
        float w = r.width(), h = r.height(), x = r.left, y = r.top;
        p.setShader(new LinearGradient(x, y, x + w, y + h,
                new int[]{0xff111a38, 0xff392052, 0xff101b2b}, null, Shader.TileMode.CLAMP));
        c.drawRect(r, p); p.setShader(null);
        fill(0xff18253b); c.drawRect(x, y + h * .28f, x + w, y + h, p);
        fill(0xff101a2b);
        c.drawRect(x + w * .04f, y + h * .25f, x + w * .19f, y + h * .83f, p);
        c.drawRect(x + w * .23f, y + h * .08f, x + w * .40f, y + h * .83f, p);
        c.drawRect(x + w * .45f, y + h * .20f, x + w * .62f, y + h * .83f, p);
        c.drawRect(x + w * .68f, y + h * .04f, x + w * .87f, y + h * .83f, p);
        c.drawRect(x + w * .90f, y + h * .31f, x + w * .98f, y + h * .83f, p);
        fill(0xff35d7e6);
        c.drawRect(x + w * .26f, y + h * .18f, x + w * .37f, y + h * .205f, p);
        c.drawRect(x + w * .71f, y + h * .14f, x + w * .84f, y + h * .17f, p);
        fill(0xffe34e9b);
        c.drawRect(x + w * .49f, y + h * .32f, x + w * .59f, y + h * .35f, p);
        c.drawRect(x + w * .08f, y + h * .39f, x + w * .16f, y + h * .415f, p);
        fill(0xfff3b95a);
        for (int i = 0; i < 5; i++) {
            float wx = x + w * (.27f + i * .025f);
            c.drawRect(wx, y + h * .28f, wx + w * .012f, y + h * .33f, p);
        }
        fill(0xff080e19); c.drawRect(x, y + h * .84f, x + w, y + h, p);
        fill(0xff2c6d8b); c.drawRect(x, y + h * .84f, x + w, y + h * .855f, p);
        fill(0xffe34e9b); c.drawRect(x + w * .08f, y + h * .91f, x + w * .34f, y + h * .925f, p);
        fill(0xff35d7e6); c.drawRect(x + w * .62f, y + h * .91f, x + w * .91f, y + h * .925f, p);
    }

    private void drawRuinedBase(Canvas c, RectF r) {
        float w = r.width(), h = r.height(), x = r.left, y = r.top;
        p.setShader(new LinearGradient(x, y, x, y + h,
                new int[]{0xff9b765d, 0xff55545a, 0xff252d33}, null, Shader.TileMode.CLAMP));
        c.drawRect(r, p); p.setShader(null);
        fill(0xff303941);
        Path skyline = new Path();
        skyline.moveTo(x, y + h * .55f);
        skyline.lineTo(x + w * .12f, y + h * .38f);
        skyline.lineTo(x + w * .24f, y + h * .49f);
        skyline.lineTo(x + w * .35f, y + h * .31f);
        skyline.lineTo(x + w * .48f, y + h * .52f);
        skyline.lineTo(x + w * .63f, y + h * .34f);
        skyline.lineTo(x + w * .78f, y + h * .48f);
        skyline.lineTo(x + w, y + h * .30f);
        skyline.lineTo(x + w, y + h); skyline.lineTo(x, y + h);
        skyline.close(); c.drawPath(skyline, p);
        fill(0xff74716b);
        c.drawRect(x + w * .12f, y + h * .24f, x + w * .20f, y + h * .85f, p);
        c.drawRect(x + w * .76f, y + h * .19f, x + w * .84f, y + h * .85f, p);
        fill(0xff3c4449);
        c.drawRect(x + w * .08f, y + h * .23f, x + w * .23f, y + h * .28f, p);
        c.drawRect(x + w * .72f, y + h * .18f, x + w * .88f, y + h * .23f, p);
        fill(0xffa28b70); c.drawRect(x + w * .32f, y + h * .50f, x + w * .68f, y + h * .59f, p);
        fill(0xff1b252d); c.drawRect(x, y + h * .85f, x + w, y + h, p);
        fill(0xff898077);
        c.drawRect(x + w * .10f, y + h * .80f, x + w * .34f, y + h * .86f, p);
        c.drawRect(x + w * .60f, y + h * .78f, x + w * .91f, y + h * .86f, p);
        fill(0xffc5a17a); c.drawRect(x + w * .43f, y + h * .42f, x + w * .58f, y + h * .45f, p);
        fill(0xff4b555a); c.drawRect(x + w * .48f, y + h * .45f, x + w * .51f, y + h * .82f, p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        for (int i = 0; i < cards.length; i++) {
            if (cards[i].contains(x, y)) { selected = i; invalidate(); return true; }
        }
        if (back.contains(x, y)) goBack();
        else if (play.contains(x, y) && listener != null) listener.onStart(selected);
        return true;
    }
}