package com.example.l1;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.Nullable;

public class RoboArmView extends View {

    // Culori Neon / Tech
    private final int COLOR_STRUCTURE = Color.parseColor("#448AFF"); // Albastru (Tija + Baza)
    private final int COLOR_ARM = Color.parseColor("#00E5FF");       // Cyan (Bratul mobil)
    private final int COLOR_JOINT = Color.parseColor("#FFFFFF");     // Alb (Motoare/Articulatii)
    private final int COLOR_MAGNET_ON = Color.parseColor("#FF1744"); // Roșu
    private final int COLOR_MAGNET_OFF = Color.parseColor("#757575"); // Gri

    private Paint paint;

    // Date
    private int baseAngle = 90;
    private int armAngle = 90;
    private boolean isMagnetOn = false;

    // Dimensiuni (se vor calcula dinamic)
    private float scale = 1.0f;
    private final float VERTICAL_ROD_HEIGHT = 80f; // Inaltimea tijei fixe
    private final float MOVING_ARM_LENGTH = 110f;   // Lungimea bratului mobil

    public RoboArmView(Context context) {
        super(context);
        init();
    }

    public RoboArmView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint = new Paint();
        paint.setAntiAlias(true);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setAngles(int base, int arm) {
        this.baseAngle = base;
        this.armAngle = arm;
        invalidate(); // Redesenează view-ul
    }

    public void setMagnetOn(boolean on) {
        this.isMagnetOn = on;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();

        scale = Math.min(w, h) / 300f;
        float centerX = w / 2f;
        float bottomY = h - 75f;

        // 1. Baza
        paint.setColor(COLOR_STRUCTURE);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawArc(centerX - 40 * scale, bottomY - 20 * scale,
                centerX + 40 * scale, bottomY + 35 * scale,
                180, 180, true, paint);

        // 2. Tija Verticala
        paint.setStrokeWidth(12 * scale);
        canvas.drawLine(centerX, bottomY, centerX, bottomY - VERTICAL_ROD_HEIGHT * scale, paint);
        paint.setColor(COLOR_JOINT);
        canvas.drawCircle(centerX, bottomY - VERTICAL_ROD_HEIGHT * scale, 8 * scale, paint);

        // 3. Bratul Mobil
        canvas.save();
        canvas.translate(centerX, bottomY - VERTICAL_ROD_HEIGHT * scale);

        // --- FORMULA NOUĂ DE CALIBRARE ---
        // Input 0   => -90 grade (Sus)
        // Input 100 => +90 grade (Jos, maxim)
        float rotation = (armAngle * 1.4f) - 90f;

        canvas.rotate(rotation);

        // Desenam Bratul
        paint.setColor(COLOR_ARM);
        paint.setStrokeWidth(10 * scale);
        canvas.drawLine(0, 0, MOVING_ARM_LENGTH * scale, 0, paint);

        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(2 * scale);
        canvas.drawLine(0, 0, MOVING_ARM_LENGTH * scale, 0, paint);

        // Magnet
        canvas.translate(MOVING_ARM_LENGTH * scale, 0);
        paint.setStyle(Paint.Style.FILL);
        if (isMagnetOn) {
            paint.setColor(COLOR_MAGNET_ON);
            paint.setShadowLayer(15, 0, 0, COLOR_MAGNET_ON);
        } else {
            paint.setColor(COLOR_MAGNET_OFF);
            paint.setShadowLayer(0, 0, 0, 0);
        }
        canvas.drawCircle(0, 0, 12 * scale, paint);
        paint.setShadowLayer(0, 0, 0, 0);

        canvas.restore();

        // 4. Text
        paint.setColor(Color.WHITE);
        paint.setTextSize(35f * scale);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawText("Baza: " + baseAngle + "°", centerX, h - 25f, paint);
    }
}