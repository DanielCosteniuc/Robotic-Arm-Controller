package com.example.l1.ui.control;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class JoystickView extends View {
    public static final int AXIS_X = 1; // Doar Stânga - Dreapta
    public static final int AXIS_Y = 2; // Doar Sus - Jos

    private float centerX, centerY, trackLength, trackThickness, hatRadius;
    private float hatX, hatY;

    // Interfața și listener-ul necesar pentru ControlFragment
    private JoystickListener listener;

    public interface JoystickListener {
        void onJoystickMoved(float xPercent, float yPercent);
        void onJoystickReleased();
    }

    private final Paint trackPaint, hatPaint, arrowPaint;
    private int allowedAxis = AXIS_X;
    private final RectF trackRect = new RectF();
    private final Path arrowPath = new Path();

    // Ține minte exact CE deget a apăsat pe acest joystick (pentru multi-touch)
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;

    public JoystickView(Context context, AttributeSet attrs) {
        super(context, attrs);

        trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setColor(Color.parseColor("#44888888"));
        trackPaint.setStyle(Paint.Style.FILL);

        hatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        hatPaint.setColor(Color.parseColor("#DDFFFFFF"));
        hatPaint.setStyle(Paint.Style.FILL);

        arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arrowPaint.setColor(Color.WHITE);
        arrowPaint.setAlpha(180);
        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeWidth(6f);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);
        arrowPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setAllowedAxis(int axis) {
        this.allowedAxis = axis;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        centerX = w / 2f;
        centerY = h / 2f;

        float viewSize = Math.min(w, h);
        trackLength = viewSize * 0.35f;
        trackThickness = viewSize * 0.12f;
        hatRadius = viewSize * 0.14f;

        if (allowedAxis == AXIS_X) {
            trackRect.set(centerX - trackLength - trackThickness, centerY - trackThickness,
                    centerX + trackLength + trackThickness, centerY + trackThickness);
        } else {
            trackRect.set(centerX - trackThickness, centerY - trackLength - trackThickness,
                    centerX + trackThickness, centerY + trackLength + trackThickness);
        }

        buildArrows();
        resetHat();
    }

    private void buildArrows() {
        arrowPath.reset();
        if (allowedAxis == AXIS_Y) {
            arrowPath.moveTo(centerX - 15, centerY - trackLength + 10);
            arrowPath.lineTo(centerX, centerY - trackLength - 10);
            arrowPath.lineTo(centerX + 15, centerY - trackLength + 10);

            arrowPath.moveTo(centerX - 15, centerY + trackLength - 10);
            arrowPath.lineTo(centerX, centerY + trackLength + 10);
            arrowPath.lineTo(centerX + 15, centerY + trackLength - 10);
        } else {
            arrowPath.moveTo(centerX - trackLength + 10, centerY - 15);
            arrowPath.lineTo(centerX - trackLength - 10, centerY);
            arrowPath.lineTo(centerX - trackLength + 10, centerY + 15);

            arrowPath.moveTo(centerX + trackLength - 10, centerY - 15);
            arrowPath.lineTo(centerX + trackLength + 10, centerY);
            arrowPath.lineTo(centerX + trackLength - 10, centerY + 15);
        }
    }

    private void resetHat() {
        hatX = centerX;
        hatY = centerY;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRoundRect(trackRect, trackThickness, trackThickness, trackPaint);
        canvas.drawPath(arrowPath, arrowPaint);
        canvas.drawCircle(hatX, hatY, hatRadius, hatPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;

        int action = event.getActionMasked();
        int pointerIndex = event.getActionIndex();
        int pointerId = event.getPointerId(pointerIndex);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (activePointerId == MotionEvent.INVALID_POINTER_ID) {
                    activePointerId = pointerId;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    processMovement(event, pointerIndex);
                }
                break;

            case MotionEvent.ACTION_MOVE:
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    int activeIndex = event.findPointerIndex(activePointerId);
                    if (activeIndex != -1) {
                        processMovement(event, activeIndex);
                    }
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (pointerId == activePointerId) {
                    releaseJoystick();
                }
                break;

            case MotionEvent.ACTION_CANCEL:
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    releaseJoystick();
                }
                break;
        }
        return true;
    }

    private void processMovement(MotionEvent event, int pointerIndex) {
        float targetX = centerX;
        float targetY = centerY;

        if (allowedAxis == AXIS_X) {
            targetX = event.getX(pointerIndex);
            if (targetX < centerX - trackLength) targetX = centerX - trackLength;
            if (targetX > centerX + trackLength) targetX = centerX + trackLength;
        } else if (allowedAxis == AXIS_Y) {
            targetY = event.getY(pointerIndex);
            if (targetY < centerY - trackLength) targetY = centerY - trackLength;
            if (targetY > centerY + trackLength) targetY = centerY + trackLength;
        }

        hatX = targetX;
        hatY = targetY;

        if (listener != null) {
            float xPct = (hatX - centerX) / trackLength;
            float yPct = (hatY - centerY) / trackLength;
            listener.onJoystickMoved(xPct, yPct);
        }
        invalidate();
    }

    private void releaseJoystick() {
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        getParent().requestDisallowInterceptTouchEvent(false);
        resetHat();
        if (listener != null) {
            listener.onJoystickReleased();
        }
        invalidate();
    }

    // --- ACEASTA ESTE METODA CARE ÎȚI LIPSEA ---
    public void setJoystickListener(JoystickListener listener) {
        this.listener = listener;
    }
}