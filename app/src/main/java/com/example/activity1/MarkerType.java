package com.example.activity1;

import android.graphics.Color;

public enum MarkerType {

    BACHE_1(
            R.drawable.bache_icon,
            Color.GREEN
    ),

    BACHE_2(
            R.drawable.bache_icon,
            Color.YELLOW
    ),

    BACHE_3(
            R.drawable.bache_icon,
            Color.RED
    ),

    TRABAJO(
            R.drawable.trabajo_icon,
            Color.rgb(255, 152, 0)
    ),

    CHOQUE(
            R.drawable.choque_icon,
            Color.RED
    ),

    NOTICIA(
            R.drawable.noticia_icon,
            Color.WHITE
    );

    private final int imageResource;
    private final int backgroundColor;

    MarkerType(int imageResource, int backgroundColor) {
        this.imageResource = imageResource;
        this.backgroundColor = backgroundColor;
    }

    public int getImageResource() {
        return imageResource;
    }

    public int getBackgroundColor() {
        return backgroundColor;
    }
}