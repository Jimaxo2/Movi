package com.example.activity1;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class MoviDialog extends MaterialAlertDialogBuilder {

    // ==================================================
    // CONSTRUCTOR
    // ==================================================

    public MoviDialog(Context context) {

        super(
                new ContextThemeWrapper(
                        context,
                        R.style.Theme_Movi_DialogBase
                ),
                R.style.ThemeOverlay_Movi_Dialog
        );

        GradientDrawable fondo = new GradientDrawable();

        fondo.setColor(
                ContextCompat.getColor(
                        context,
                        R.color.login_card
                )
        );

        fondo.setCornerRadius(dp(context, 28));

        setBackground(fondo);
    }

    // ==================================================
    // CREAR VENTANA EMERGENTE
    // ==================================================

    @Override
    public AlertDialog create() {

        AlertDialog dialog = super.create();

        dialog.setOnShowListener(ignored -> {

            Context context = dialog.getContext();

            Window window = dialog.getWindow();

            if (window != null) {

                window.setSoftInputMode(
                        WindowManager.LayoutParams
                                .SOFT_INPUT_ADJUST_RESIZE
                );
            }

            // Personalizar el mensaje
            TextView mensaje = dialog.findViewById(
                    android.R.id.message
            );

            if (mensaje != null) {

                mensaje.setTextColor(
                        ContextCompat.getColor(
                                context,
                                R.color.login_text_primary
                        )
                );

                mensaje.setTextSize(15);
            }

            // Personalizar boton principal
            estiloBoton(
                    dialog.getButton(
                            AlertDialog.BUTTON_POSITIVE
                    ),
                    true
            );

            // Personalizar boton secundario
            estiloBoton(
                    dialog.getButton(
                            AlertDialog.BUTTON_NEGATIVE
                    ),
                    false
            );

            // Personalizar boton neutral
            estiloBoton(
                    dialog.getButton(
                            AlertDialog.BUTTON_NEUTRAL
                    ),
                    false
            );
        });

        return dialog;
    }

    // ==================================================
    // PERSONALIZAR BOTONES
    // ==================================================

    private static void estiloBoton(
            Button boton,
            boolean principal
    ) {

        if (boton == null) {
            return;
        }

        Context context = boton.getContext();

        boton.setAllCaps(false);

        boton.setTextSize(14);

        boton.setTypeface(
                boton.getTypeface(),
                Typeface.BOLD
        );

        boton.setMinHeight(dp(context, 48));
        boton.setMinimumHeight(dp(context, 48));

        boton.setPadding(
                dp(context, 16),
                dp(context, 8),
                dp(context, 16),
                dp(context, 8)
        );

        if (principal) {

            // Boton naranja de Movi
            boton.setBackgroundResource(
                    R.drawable.bg_login_primary_button
            );

            boton.setBackgroundTintList(
                    ColorStateList.valueOf(
                            ContextCompat.getColor(
                                    context,
                                    R.color.calcite_orange
                            )
                    )
            );

            boton.setTextColor(
                    ContextCompat.getColor(
                            context,
                            R.color.login_text_primary
                    )
            );

        } else {

            // Botones secundarios
            boton.setTextColor(
                    ContextCompat.getColor(
                            context,
                            R.color.movi_dialog_link
                    )
            );
        }
    }

    // ==================================================
    // CONVERTIR DP A PIXELES
    // ==================================================

    private static int dp(Context context, int valor) {

        return Math.round(
                valor * context.getResources()
                        .getDisplayMetrics().density
        );
    }
}