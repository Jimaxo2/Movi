
package com.example.activity1;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.appcompat.content.res.AppCompatResources;

public class MarkerIconFactory {

    public static Drawable create(
            Context context,
            MarkerType type
    ) {

        int size = dp(context, 27);
        int imageSize = dp(context, 15);

        Drawable image = AppCompatResources.getDrawable(
                context,
                type.getImageResource()
        );

        if (image == null) {
            throw new IllegalArgumentException(
                    "No se pudo cargar la imagen"
            );
        }

        return new CustomMarkerDrawable(
                image.mutate(),
                type.getBackgroundColor(),
                size,
                imageSize,
                dp(context, 2)
        );
    }

    private static int dp(Context context, int value) {
        return (int) (
                value * context.getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }

    // CLASE INTERNA
    private static class CustomMarkerDrawable extends Drawable {

        private final Drawable image;
        private final int backgroundColor;
        private final int size;
        private final int imageSize;
        private final int borderSize;

        private final Paint paint = new Paint(
                Paint.ANTI_ALIAS_FLAG
        );

        public CustomMarkerDrawable(
                Drawable image,
                int backgroundColor,
                int size,
                int imageSize,
                int borderSize
        ) {
            this.image = image;
            this.backgroundColor = backgroundColor;
            this.size = size;
            this.imageSize = imageSize;
            this.borderSize = borderSize;
        }

        @Override
        public void draw(Canvas canvas) {

            Rect bounds = getBounds();

            float centerX = bounds.exactCenterX();
            float centerY = bounds.exactCenterY();

            float radius = Math.min(
                    bounds.width(),
                    bounds.height()
            ) / 2f;

            // Fondo
            paint.setColor(backgroundColor);
            paint.setStyle(Paint.Style.FILL);

            canvas.drawCircle(
                    centerX,
                    centerY,
                    radius,
                    paint
            );

            // Borde blanco
            paint.setColor(Color.BLACK);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(borderSize);

            canvas.drawCircle(
                    centerX,
                    centerY,
                    radius - borderSize / 2f,
                    paint
            );

            // Imagen centrada
            int offsetX = (bounds.width() - imageSize) / 2;
            int offsetY = (bounds.height() - imageSize) / 2;

            image.setBounds(
                    bounds.left + offsetX,
                    bounds.top + offsetY,
                    bounds.left + offsetX + imageSize,
                    bounds.top + offsetY + imageSize
            );

            image.draw(canvas);
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            image.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
            image.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
