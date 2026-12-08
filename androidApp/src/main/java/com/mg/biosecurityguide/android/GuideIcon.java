package com.mg.biosecurityguide.android;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import com.mg.biosecurityguide.design.IconShapes;

/** Draws the shared outline icons on a Canvas; labels carry the accessible meaning. */
final class GuideIcon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String name;
    private final int size;

    GuideIcon(String name, int color, int size) {
        // Android navigates with chevrons where the desktop uses arrows.
        this.name = "back".equals(name) ? "chevron-back" : "arrow".equals(name) ? "chevron" : name;
        this.size = size;
        paint.setColor(color);
        paint.setStrokeWidth(IconShapes.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f);
        IconShapes.draw(name, new IconShapes.Pen() {
            private final Path path = new Path();
            public void move(float x, float y) { path.moveTo(x, y); }
            public void line(float x, float y) { path.lineTo(x, y); }
            public void curve(float x1, float y1, float x2, float y2, float x, float y) { path.cubicTo(x1, y1, x2, y2, x, y); }
            public void close() { path.close(); }
            public void stroke() { paint.setStyle(Paint.Style.STROKE); canvas.drawPath(path, paint); path.rewind(); }
            public void dot(float x, float y, float radius) { paint.setStyle(Paint.Style.FILL); canvas.drawCircle(x, y, radius, paint); }
        });
        canvas.restore();
    }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    // Drawable retains this abstract method for older Android releases.
    @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
