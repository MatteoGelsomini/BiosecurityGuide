package com.mg.biosecurityguide.android;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Small, resolution-independent outline icons; labels carry the accessible meaning. */
final class GuideIcon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String name;
    private final int size;

    GuideIcon(String name, int color, int size) {
        this.name = name;
        this.size = size;
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.7f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f);
        switch (name) {
            case "shield":
                path(canvas, 12, 3, 20, 6, 19, 15, 16, 19, 12, 22, 8, 19, 5, 15, 4, 6, 12, 3);
                path(canvas, 8, 12, 11, 15, 16, 9); break;
            case "badge":
                canvas.drawCircle(12, 9, 6, paint);
                path(canvas, 8, 14, 6, 22, 12, 19, 18, 22, 16, 14);
                path(canvas, 9, 9, 11, 11, 15, 7); break;
            case "layers":
                path(canvas, 3, 8, 12, 3, 21, 8, 12, 13, 3, 8);
                path(canvas, 3, 12, 12, 17, 21, 12); path(canvas, 3, 16, 12, 21, 21, 16); break;
            case "bug":
                canvas.drawOval(7, 7, 17, 21, paint); canvas.drawCircle(12, 6, 3, paint);
                path(canvas, 12, 10, 12, 20);
                for (int y : new int[]{10, 14, 18}) { path(canvas, 3, y - 1, 7, y); path(canvas, 17, y, 21, y - 1); }
                path(canvas, 8, 2, 10, 4); path(canvas, 16, 2, 14, 4); break;
            case "flask":
                path(canvas, 8, 3, 16, 3); path(canvas, 10, 3, 10, 9, 4, 19, 5, 21, 19, 21, 20, 19, 14, 9, 14, 3);
                path(canvas, 7, 15, 17, 15); break;
            case "warehouse":
                path(canvas, 3, 21, 3, 8, 12, 3, 21, 8, 21, 21, 3, 21);
                path(canvas, 7, 21, 7, 11, 17, 11, 17, 21);
                path(canvas, 7, 15, 17, 15); path(canvas, 7, 18, 17, 18); break;
            case "clipboard":
                canvas.drawRoundRect(5, 5, 19, 22, 2, 2, paint); canvas.drawRoundRect(9, 2, 15, 7, 1, 1, paint);
                path(canvas, 9, 12, 15, 12); path(canvas, 9, 16, 15, 16); break;
            case "quiz":
                canvas.drawRoundRect(4, 3, 20, 21, 2, 2, paint); path(canvas, 8, 8, 9, 9, 11, 6); path(canvas, 14, 8, 17, 8);
                path(canvas, 8, 15, 9, 16, 11, 13); path(canvas, 14, 15, 17, 15); break;
            case "info": canvas.drawCircle(12, 12, 9, paint); path(canvas, 12, 11, 12, 17); canvas.drawCircle(12, 7, 0.5f, paint); break;
            case "home":
                path(canvas, 3, 11, 12, 3, 21, 11); path(canvas, 5, 10, 5, 21, 10, 21, 10, 15, 14, 15, 14, 21, 19, 21, 19, 10); break;
            case "bookmark": path(canvas, 6, 3, 18, 3, 18, 21, 12, 17, 6, 21, 6, 3); break;
            case "search": canvas.drawCircle(10, 10, 6, paint); path(canvas, 15, 15, 21, 21); break;
            case "back": path(canvas, 15, 5, 8, 12, 15, 19); break;
            case "down": path(canvas, 5, 9, 12, 16, 19, 9); break;
            case "up": path(canvas, 5, 15, 12, 8, 19, 15); break;
            case "arrow": path(canvas, 9, 5, 16, 12, 9, 19); break;
            case "check": path(canvas, 4, 12, 10, 18, 20, 6); break;
            case "close": path(canvas, 6, 6, 18, 18); path(canvas, 6, 18, 18, 6); break;
            case "more":
                canvas.drawCircle(5, 12, 1, paint); canvas.drawCircle(12, 12, 1, paint); canvas.drawCircle(19, 12, 1, paint); break;
            case "book":
            default:
                path(canvas, 12, 5, 8, 3, 3, 3, 3, 19, 8, 19, 12, 21, 16, 19, 21, 19, 21, 3, 16, 3, 12, 5, 12, 21);
        }
        canvas.restore();
    }
    private void path(Canvas canvas, float... points) {
        Path path = new Path(); path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        canvas.drawPath(path, paint);
    }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    // Drawable retains this abstract method for older Android releases.
    @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
