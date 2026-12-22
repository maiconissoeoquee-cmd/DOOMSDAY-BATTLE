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

public final class CharacterSelectView extends View {
    public interface Listener {
        void onContinue(int character);
        void onBack();
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Listener listener;
    private final RectF[] cards = {new RectF(), new RectF(), new RectF(), new RectF()};
    private final RectF back = new RectF();
    private final RectF next = new RectF();
    private int selected = 0;

    private static final String[] NAMES = {
            "DEADPOOL", "WOLVERINE", "CAPITÃO AMÉRICA", "HOMEM DE FERRO"
    };
    private static final String[] TAGS = {
            "O mercenário que não sabe ficar quieto.",
            "Poucas palavras. Garras afiadas.",
            "Coragem primeiro. Desistir nunca.",
            "Armadura avançada. Ego maior ainda."
    };
    private static final String[] QUOTES = {
            "Se der errado, vou dizer que fazia parte do plano.",
            "Acabou a conversa. Agora é luta.",
            "A gente não recua quando alguém precisa de ajuda.",
            "Gênio, bilionário... e sem paciência hoje."
    };

    public CharacterSelectView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void goBack() { if (listener != null) listener.onBack(); }

    private void fill(int color) {
        p.setColor(color); p.setShader(null); p.setStyle(Paint.Style.FILL);
    }

    private void drawText(Canvas c, String s, float x, float y, float size,
                          int color, Paint.Align align, boolean bold) {
        fill(color); p.setTextSize(size); p.setTextAlign(align);
        p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed",
                bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
        c.drawText(s, x, y, p);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xff070a12, 0xff15212d, 0xff24151d}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p); p.setShader(null);
        fill(0xff0b111a); c.drawRect(0, 0, w * .43f, h, p);
        fill(0x553e7182); c.drawCircle(w * .74f, h * .43f, h * .44f, p);

        drawText(c, "ESCOLHA SEU PERSONAGEM", w * .055f, h * .12f,
                h * .065f, 0xfff1f1ec, Paint.Align.LEFT, true);
        drawText(c, "SELECIONE UM LUTADOR", w * .06f, h * .18f,
                h * .021f, 0xff9eaaad, Paint.Align.LEFT, false);

        float top = h * .25f, cardHeight = h * .105f;
        for (int i = 0; i < cards.length; i++) {
            RectF r = cards[i];
            r.set(w * .055f, top + i * h * .135f,
                    w * .405f, top + i * h * .135f + cardHeight);
            boolean available = i == 0;
            fill(i == selected ? 0xff762c38 : (available ? 0xdd1b2730 : 0xaa10161c));
            c.drawRoundRect(r, 10, 10, p);
            fill(i == selected ? 0xffffb1a8 : (available ? 0xff46535d : 0xff30383d));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(i == selected ? 3f : 1.2f);
            c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL);
            drawText(c, NAMES[i], r.left + w * .025f, r.centerY() + h * .014f,
                    h * .031f, available ? 0xfff3f1ec : 0xff899196, Paint.Align.LEFT, true);
            drawText(c, i == selected ? "DISPONÍVEL  •  SELECIONADO" : "FUTURAMENTE",
                    r.left + w * .025f, r.bottom - h * .014f, h * .014f,
                    i == selected ? 0xffffc0a9 : 0xff778187, Paint.Align.LEFT, false);
        }

        drawSelectedPoster(c, w, h, selected);
        drawText(c, NAMES[selected], w * .72f, h * .69f, h * .055f,
                0xfff5f0e7, Paint.Align.CENTER, true);
        drawText(c, TAGS[selected], w * .72f, h * .735f, h * .022f,
                0xffaab7b7, Paint.Align.CENTER, false);
        drawText(c, "“" + QUOTES[selected] + "”", w * .72f, h * .79f, h * .025f,
                0xffffc18d, Paint.Align.CENTER, true);
        drawText(c, "ADVERSÁRIO: DOUTOR DESTINO  •  CPU", w * .72f, h * .84f,
                h * .019f, 0xff90aaa0, Paint.Align.CENTER, true);

        back.set(w * .055f, h * .87f, w * .22f, h * .96f);
        next.set(w * .27f, h * .87f, w * .49f, h * .96f);
        drawButton(c, back, "VOLTAR", false, h);
        drawButton(c, next, "CONTINUAR", true, h);
    }

    private void drawButton(Canvas c, RectF r, String label, boolean primary, float h) {
        fill(primary ? 0xff8d2934 : 0xff1b2932); c.drawRoundRect(r, 9, 9, p);
        fill(primary ? 0xffffa69d : 0xff617078);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f);
        c.drawRoundRect(r, 9, 9, p); p.setStyle(Paint.Style.FILL);
        drawText(c, label, r.centerX(), r.centerY() + h * .014f,
                h * .028f, 0xfff6f2eb, Paint.Align.CENTER, true);
    }

    private void drawSelectedPoster(Canvas c, float w, float h, int fighter) {
        c.save();
        c.translate(w * .72f, h * .43f);
        c.scale(h / 480f, h / 480f);
        fill(0x5538a0b4); c.drawCircle(0, -20, 142, p);
        fill(0xff171e28); c.drawOval(-104, -20, 104, 190, p);

        int primary, secondary;
        if (fighter == 0) { primary = 0xffb92432; secondary = 0xff17191e; }
        else if (fighter == 1) { primary = 0xffe7b928; secondary = 0xff244b86; }
        else if (fighter == 2) { primary = 0xff2456a5; secondary = 0xffc9343b; }
        else { primary = 0xffa92e35; secondary = 0xffd6aa4f; }

        fill(secondary);
        Path cape = new Path();
        cape.moveTo(-70, -10); cape.lineTo(-130, 165); cape.lineTo(130, 165);
        cape.lineTo(70, -10); cape.close(); c.drawPath(cape, p);
        fill(primary);
        c.drawRoundRect(-82, -8, 82, 125, 22, 22, p);
        c.drawRoundRect(-112, 8, -76, 122, 14, 14, p);
        c.drawRoundRect(76, 8, 112, 122, 14, 14, p);
        c.drawRoundRect(-58, 112, -18, 205, 12, 12, p);
        c.drawRoundRect(18, 112, 58, 205, 12, 12, p);

        if (fighter == 2) {
            fill(0xffbd3038); c.drawCircle(-86, 93, 48, p);
            fill(0xffe8e3d8); c.drawCircle(-86, 93, 36, p);
            fill(0xff2859a7); c.drawCircle(-86, 93, 23, p);
            fill(0xffffe2a0);
            Path star = new Path();
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + i * Math.PI / 5;
                float radius = i % 2 == 0 ? 17 : 7;
                float sx = -86 + (float)Math.cos(a) * radius;
                float sy = 93 + (float)Math.sin(a) * radius;
                if (i == 0) star.moveTo(sx, sy); else star.lineTo(sx, sy);
            }
            star.close(); c.drawPath(star, p);
        }

        if (fighter == 0) {
            fill(0xffbd2735); c.drawOval(-60, -124, 60, -5, p);
            fill(0xff17191e); c.drawOval(-53, -89, -8, -48, p); c.drawOval(8, -89, 53, -48, p);
            fill(0xfff5f1e8); c.drawOval(-43, -76, -18, -65, p); c.drawOval(18, -76, 43, -65, p);
            fill(0xff20242b); c.drawRect(-82, 55, 82, 75, p);
        } else if (fighter == 1) {
            fill(0xffffd34e); c.drawOval(-58, -124, 58, -5, p);
            fill(0xff244b86);
            Path cowl = new Path();
            cowl.moveTo(-53, -104); cowl.lineTo(-105, -177); cowl.lineTo(-92, -67);
            cowl.lineTo(0, -91); cowl.lineTo(92, -67); cowl.lineTo(105, -177);
            cowl.lineTo(53, -104); cowl.close(); c.drawPath(cowl, p);
            fill(0xff1a202a); c.drawRect(-48, -77, -8, -66, p); c.drawRect(8, -77, 48, -66, p);
            fill(0xfff0dfb2);
            for (int i = 0; i < 3; i++) {
                c.drawLine(-105 + i * 8, 20, -140 + i * 8, 75, p);
                c.drawLine(105 - i * 8, 20, 140 - i * 8, 75, p);
            }
        } else if (fighter == 2) {
            fill(0xff2255a2); c.drawOval(-58, -124, 58, -5, p);
            fill(0xffd9e1e7);
            Path a = new Path();
            a.moveTo(-16, -122); a.lineTo(0, -158); a.lineTo(16, -122); a.close();
            c.drawPath(a, p);
            fill(0xffdce6ee); c.drawOval(-43, -79, -13, -70, p); c.drawOval(13, -79, 43, -70, p);
        } else {
            fill(0xffbd9b4c); c.drawOval(-58, -124, 58, -5, p);
            fill(0xffd5b45e);
            Path mask = new Path();
            mask.moveTo(-52, -105); mask.lineTo(52, -105); mask.lineTo(39, -24);
            mask.lineTo(0, -7); mask.lineTo(-39, -24); mask.close(); c.drawPath(mask, p);
            fill(0xff7de9ed); c.drawRect(-38, -75, -10, -66, p); c.drawRect(10, -75, 38, -66, p);
            c.drawCircle(0, 47, 13, p);
            fill(0xffe2b45c); c.drawCircle(0, 47, 7, p);
        }
        c.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        if (cards[0].contains(x, y)) { selected = 0; invalidate(); return true; }
        // Other roster slots are visible previews, not selectable fighters yet.
        if (back.contains(x, y)) goBack();
        else if (next.contains(x, y) && listener != null) listener.onContinue(selected);
        return true;
    }
}