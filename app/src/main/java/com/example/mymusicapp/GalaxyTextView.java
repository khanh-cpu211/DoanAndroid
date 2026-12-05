package com.example.mymusicapp;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.content.res.ResourcesCompat;

public class GalaxyTextView extends AppCompatTextView {

    public GalaxyTextView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public GalaxyTextView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public GalaxyTextView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        try {
            Typeface tf = ResourcesCompat.getFont(context, R.font.arizoniaregular);
            if (tf != null) {
                setTypeface(tf);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0) {
            Shader galaxyShader = new LinearGradient(
                    0, 0, w, h,
                    new int[]{
                            0xFFF24698, // Hồng Neon
                            0xFFA855F7, // Tím Galaxy
                            0xFF38BDF8, // Xanh Vũ Trụ
                            0xFF5EE2B8  // Xanh Mint
                    },
                    new float[]{0f, 0.35f, 0.7f, 1f},
                    Shader.TileMode.CLAMP
            );
            getPaint().setShader(galaxyShader);
        }
    }
}