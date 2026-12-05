package com.example.mymusicapp.util;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Xử lý edge-to-edge (targetSdk 35+): đẩy nội dung ra khỏi status bar / navigation bar. */
public final class InsetsUtil {
    private InsetsUtil() {}

    /**
     * Cộng thêm inset hệ thống vào padding của view (giữ nguyên padding đã khai báo trong XML)
     * và "tiêu thụ" inset để các view con (vd. BottomNavigationView) không cộng thêm lần nữa.
     */
    public static void applySystemBarsPadding(View root) {
        final int l = root.getPaddingLeft(), t = root.getPaddingTop(),
                r = root.getPaddingRight(), b = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
