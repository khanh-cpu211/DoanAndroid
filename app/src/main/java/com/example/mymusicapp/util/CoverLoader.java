package com.example.mymusicapp.util;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.mymusicapp.R;

/**
 * Nạp ảnh bìa bằng Glide.
 * Mặc định ImageView hiển thị icon nốt nhạc (có padding + tint màu mint).
 * Khi ảnh bìa thật tải xong thì bỏ padding và tint để ảnh hiển thị đúng màu.
 */
public final class CoverLoader {
    private CoverLoader() {}

    public static void load(ImageView iv, @Nullable String url, int iconPaddingDp) {
        final int pad = Math.round(iconPaddingDp * iv.getResources().getDisplayMetrics().density);
        showIconMode(iv, pad);

        if (url == null || url.isEmpty()) {
            Glide.with(iv).clear(iv);
            iv.setImageResource(R.drawable.ic_music_note);
            return;
        }

        Glide.with(iv)
                .load(url)
                .placeholder(R.drawable.ic_music_note)
                .error(R.drawable.ic_music_note)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                Target<Drawable> target, boolean isFirstResource) {
                        return false; // Glide tự hiện ảnh error (icon nốt nhạc, vẫn ở icon mode)
                    }

                    @Override
                    public boolean onResourceReady(Drawable resource, Object model,
                                                   Target<Drawable> target, DataSource dataSource,
                                                   boolean isFirstResource) {
                        iv.setPadding(0, 0, 0, 0);
                        ImageViewCompat.setImageTintList(iv, null);
                        return false;
                    }
                })
                .into(iv);
    }

    private static void showIconMode(ImageView iv, int padPx) {
        iv.setPadding(padPx, padPx, padPx, padPx);
        ImageViewCompat.setImageTintList(iv, ColorStateList.valueOf(
                ContextCompat.getColor(iv.getContext(), R.color.brand_mint)));
    }
}
