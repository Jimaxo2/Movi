package com.example.activity1;

import android.content.Context;
import android.view.Window;
import android.view.WindowManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

public final class MoviSheet extends BottomSheetDialog {

    public MoviSheet(Context context) {

        super(
                context,
                R.style.ThemeOverlay_Movi_Sheet
        );
    }

    @Override
    protected void onStart() {

        super.onStart();

        Window window = getWindow();

        if (window != null) {

            window.setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            );
        }

        getBehavior().setState(
                BottomSheetBehavior.STATE_EXPANDED
        );
    }
}