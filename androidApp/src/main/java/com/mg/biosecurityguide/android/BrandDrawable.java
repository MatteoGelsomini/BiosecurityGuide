package com.mg.biosecurityguide.android;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import com.mg.biosecurityguide.design.BrandMark;

/** Draws the shared brand mark on a Canvas; the tile behind it is supplied by the caller. */
final class BrandDrawable extends Drawable {
    private static final float ZOOM = 1.28f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;

    BrandDrawable(int size) { this.size = size; paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        canvas.save();
        // The icon's margins suit a launcher; the small in-app tile fills more of itself.
        canvas.translate(bounds.exactCenterX(), bounds.exactCenterY());
        canvas.scale(ZOOM * bounds.width() / BrandMark.GRID, ZOOM * bounds.height() / BrandMark.GRID);
        canvas.translate(-BrandMark.GRID / 2, -260);
        // The ring around the dot takes the tile's colour at that height.
        BrandMark.draw(new BrandMark.Brush() {
            private final Path path = new Path();
            public void move(float x, float y) { path.moveTo(x, y); }
            public void line(float x, float y) { path.lineTo(x, y); }
            public void curve(float x1, float y1, float x2, float y2, float x, float y) { path.cubicTo(x1, y1, x2, y2, x, y); }
            public void close() { path.close(); }
            public void fill(int argb) {
                path.setFillType(Path.FillType.EVEN_ODD); paint.setStyle(Paint.Style.FILL); paint.setColor(argb);
                canvas.drawPath(path, paint); path.rewind();
            }
            public void stroke(int argb, float width) {
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(width); paint.setColor(argb);
                canvas.drawPath(path, paint); path.rewind();
            }
        }, BrandMark.PAPER, BrandMark.AMBER, 0xff0e5346, 1.25f);
        canvas.restore();
    }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    // Drawable retains this abstract method for older Android releases.
    @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
