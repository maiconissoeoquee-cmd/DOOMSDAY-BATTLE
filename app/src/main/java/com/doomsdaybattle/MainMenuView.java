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

public final class MainMenuView extends View {
    public interface PlayListener {
        void onPlay();
        default void onSettingsApplied(int graphics, int controls) {}
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PlayListener listener;
    private int page = 0;
    private int graphics;
    private int appliedGraphics;
    private int controls;
    private final long startTime = System.nanoTime();
    private final RectF[] buttons = {new RectF(), new RectF(), new RectF(), new RectF()};
    private final RectF backButton = new RectF();

    public MainMenuView(Context context, PlayListener listener) {
        super(context);
        this.listener = listener;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        graphics = context.getSharedPreferences("doomsday_settings", Context.MODE_PRIVATE)
                .getInt("graphics_quality", 1);
        appliedGraphics = graphics;
        controls = context.getSharedPreferences("doomsday_settings", Context.MODE_PRIVATE)
                .getInt("controls", 0);
    }

    public boolean goBack() {
        if (page != 0) { page = 0; invalidate(); return true; }
        return false;
    }

    private void paint(int color) {
        p.setColor(color); p.setShader(null); p.setStyle(Paint.Style.FILL);
    }

    private void text(Canvas c, String value, float x, float y, float size, int color,
                      Paint.Align align, boolean bold) {
        paint(color);
        p.setTextSize(size);
        p.setTextAlign(align);
        p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed",
                bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
        c.drawText(value, x, y, p);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xff05080d, 0xff101b20, 0xff17251e}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        paint(0x443c8b72); c.drawCircle(w * .77f, h * .47f, h * .52f, p);
        paint(0xff080d12); c.drawRect(0, 0, w * .43f, h, p);
        paint(0x993a4548); c.drawRect(w * .425f, 0, w * .43f, h, p);
        float bob = (float)Math.sin((System.nanoTime() - startTime) / 1_000_000_000.0 * .72) * h * .018f;
        drawDoomSilhouette(c, w, h, bob);
        if (page == 0) drawMainMenu(c, w, h);
        else if (page == 1) drawOptions(c, w, h);
        else drawDeveloper(c, w, h);
        postInvalidateDelayed(32);
    }

    private void drawDoomSilhouette(Canvas c, float w, float h, float bob) {
        c.save(); c.translate(0, bob);
        float cx = w * .76f, scale = h / 700f;
        c.scale(scale, scale, cx, h * .52f);
        paint(0xff102c24);
        Path cape = new Path();
        cape.moveTo(cx - 105, h * .32f);
        cape.cubicTo(cx - 225, h * .39f, cx - 240, h * .76f, cx - 280, h * .99f);
        cape.lineTo(cx + 265, h * .99f);
        cape.cubicTo(cx + 220, h * .73f, cx + 185, h * .40f, cx + 95, h * .31f);
        cape.close(); c.drawPath(cape, p);
        paint(0xff071a16);
        Path shadowCape = new Path();
        shadowCape.moveTo(cx + 80, h * .35f);
        shadowCape.cubicTo(cx + 170, h * .48f, cx + 165, h * .78f, cx + 225, h);
        shadowCape.lineTo(cx + 35, h); shadowCape.close(); c.drawPath(shadowCape, p);
        paint(0xff59636a);
        Path torso = new Path();
        torso.moveTo(cx - 94, h * .40f); torso.lineTo(cx + 94, h * .40f);
        torso.lineTo(cx + 155, h * .86f); torso.lineTo(cx - 155, h * .86f);
        torso.close(); c.drawPath(torso, p);
        paint(0xff303b43); c.drawRoundRect(cx - 44, h * .43f, cx + 44, h * .78f, 12, 12, p);
        paint(0xff9aa2a6); c.drawRect(cx - 7, h * .46f, cx + 7, h * .75f, p);
        paint(0xff778188);
        c.drawOval(cx - 170, h * .39f, cx - 60, h * .55f, p);
        c.drawOval(cx + 60, h * .39f, cx + 170, h * .55f, p);
        paint(0xff0b211b);
        Path hood = new Path();
        hood.moveTo(cx - 108, h * .35f); hood.quadTo(cx, h * .08f, cx + 108, h * .35f);
        hood.lineTo(cx + 86, h * .49f); hood.lineTo(cx - 86, h * .49f);
        hood.close(); c.drawPath(hood, p);
        paint(0xffaeb7bb);
        Path face = new Path();
        face.moveTo(cx - 66, h * .25f); face.lineTo(cx + 66, h * .25f);
        face.lineTo(cx + 53, h * .46f); face.lineTo(cx, h * .53f);
        face.lineTo(cx - 53, h * .46f); face.close(); c.drawPath(face, p);
        paint(0xff202b31);
        c.drawRect(cx - 47, h * .345f, cx - 10, h * .365f, p);
        c.drawRect(cx + 10, h * .345f, cx + 47, h * .365f, p);
        paint(0xff53616a); c.drawRect(cx - 5, h * .37f, cx + 5, h * .45f, p);
        paint(0xffd2d8d9); c.drawRect(cx - 31, h * .405f, cx + 31, h * .416f, p);
        paint(0xff46525a);
        c.drawRoundRect(cx - 177, h * .54f, cx - 125, h * .83f, 14, 14, p);
        c.drawRoundRect(cx + 125, h * .54f, cx + 177, h * .83f, 14, 14, p);
        paint(0xffaeb7bb);
        c.drawRoundRect(cx - 178, h * .79f, cx - 124, h * .88f, 8, 8, p);
        c.drawRoundRect(cx + 124, h * .79f, cx + 178, h * .88f, 8, 8, p);
        c.restore();
        text(c, "DOCTOR DOOM", w * .96f, h * .12f, h * .045f, 0x99d8e0dc,
                Paint.Align.RIGHT, true);
    }

    private void button(Canvas c, float w, float h, int index, String label, float y) {
        RectF r = buttons[index];
        r.set(w * .065f, y, w * .385f, y + h * .105f);
        paint(index == 0 ? 0xff8f2630 : 0xdd172229);
        c.drawRoundRect(r, 8, 8, p);
        paint(index == 0 ? 0xffe5a0a0 : 0xff596b69);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f);
        c.drawRoundRect(r, 8, 8, p); p.setStyle(Paint.Style.FILL);
        text(c, label, r.centerX(), r.centerY() + h * .015f, h * .045f,
                0xfff3f3ef, Paint.Align.CENTER, true);
    }

    private void drawBack(Canvas c, float w, float h) {
        backButton.set(w * .055f, h * .055f, w * .20f, h * .13f);
        paint(0xdd172229); c.drawRoundRect(backButton, 8, 8, p);
        text(c, "VOLTAR", backButton.centerX(), backButton.centerY() + h * .012f,
                h * .025f, 0xffd7dfda, Paint.Align.CENTER, true);
    }

    private void drawMainMenu(Canvas c, float w, float h) {
        text(c, "DOOMSDAY", w * .065f, h * .22f, h * .105f, 0xfff1f1e9, Paint.Align.LEFT, true);
        text(c, "BATTLE", w * .068f, h * .30f, h * .065f, 0xffa83a42, Paint.Align.LEFT, true);
        text(c, "CHOOSE YOUR FATE", w * .07f, h * .36f, h * .022f, 0xff8f9b9c, Paint.Align.LEFT, false);
        button(c, w, h, 0, "JOGAR", h * .47f);
        button(c, w, h, 1, "OPÇÕES", h * .61f);
        button(c, w, h, 2, "DESENVOLVEDOR", h * .75f);
        text(c, "ANDROID  •  1 VS 1", w * .07f, h * .94f, h * .018f, 0xff778582,
                Paint.Align.LEFT, false);
    }

    private void drawOptions(Canvas c, float w, float h) {
        drawBack(c, w, h);
        text(c, "OPÇÕES", w * .065f, h * .22f, h * .09f, 0xfff1f1e9, Paint.Align.LEFT, true);
        text(c, "QUALIDADE GRÁFICA", w * .07f, h * .32f, h * .03f,
                0xffb8c4c0, Paint.Align.LEFT, true);
        button(c, w, h, 0, graphics == 0 ? "MÉDIO  ✓" : "MÉDIO", h * .36f);
        button(c, w, h, 1, graphics == 1 ? "ALTO  ✓" : "ALTO", h * .48f);
        button(c, w, h, 2, graphics == 2 ? "EXTREMO  ✓" : "EXTREMO", h * .60f);
        text(c, controls == 0 ? "CONTROLES: TOQUE CLÁSSICO" : "CONTROLES: TOQUE ALTERNATIVO",
                w * .07f, h * .78f, h * .022f, 0xffd7dfda, Paint.Align.LEFT, true);
        text(c, "TOQUE NESTA LINHA PARA ALTERNAR", w * .07f, h * .815f,
                h * .016f, 0xff8f9b9c, Paint.Align.LEFT, false);
        button(c, w, h, 3, appliedGraphics == graphics ? "APLICAR  ✓" : "APLICAR", h * .86f);
        text(c, appliedGraphics == graphics ? "CONFIGURAÇÃO APLICADA" : "ALTERAÇÕES PENDENTES",
                w * .07f, h * .975f, h * .014f, 0xff8f9b9c, Paint.Align.LEFT, false);
    }

    private void drawDeveloper(Canvas c, float w, float h) {
        drawBack(c, w, h);
        text(c, "DESENVOLVEDOR", w * .065f, h * .22f, h * .075f, 0xfff1f1e9,
                Paint.Align.LEFT, true);
        text(c, "CRIADOR", w * .07f, h * .34f, h * .026f, 0xffa83a42, Paint.Align.LEFT, true);
        text(c, "MAICON", w * .07f, h * .42f, h * .065f, 0xffffffff, Paint.Align.LEFT, true);
        text(c, "MENSAGEM DO CRIADOR", w * .07f, h * .55f, h * .025f,
                0xffb8c4c0, Paint.Align.LEFT, true);
        String[] lines = {
                "Por favor, não me processem.",
                "Fiz esse jogo para ganhar dinheiro,",
                "isso é fato, mas tenho apenas 13 anos.",
                "Por favor, não me processem!"
        };
        for (int i = 0; i < lines.length; i++) {
            text(c, lines[i], w * .07f, h * (.62f + i * .055f), h * .021f,
                    0xffd7dfda, Paint.Align.LEFT, false);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY(), w = getWidth(), h = getHeight();
        if (x < w * .04f || x > w * .41f) return true;
        if (page == 0) {
            if (buttons[0].contains(x, y)) {
                if (listener != null) listener.onPlay();
            } else if (buttons[1].contains(x, y)) page = 1;
            else if (buttons[2].contains(x, y)) page = 2;
        } else if (backButton.contains(x, y)) {
            page = 0;
        } else if (page == 1) {
            if (buttons[0].contains(x, y)) graphics = 0;
            else if (buttons[1].contains(x, y)) graphics = 1;
            else if (buttons[2].contains(x, y)) graphics = 2;
            else if (y >= h * .755f && y <= h * .825f) controls = 1 - controls;
            else if (buttons[3].contains(x, y)) {
                appliedGraphics = graphics;
                getContext().getSharedPreferences("doomsday_settings", Context.MODE_PRIVATE)
                        .edit().putInt("graphics_quality", graphics)
                        .putInt("controls", controls).apply();
                if (listener != null) listener.onSettingsApplied(graphics, controls);
            }
        }
        invalidate();
        return true;
    }
}