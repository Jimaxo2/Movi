package com.example.activity1;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Patterns;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;

public final class CampoTelefono extends LinearLayout {

    private final EditText campo;
    private final Button selector;
    private final Button btnCorreo;
    private final Button btnTelefono;

    private final boolean permiteCorreo;

    private String prefijo = "+52";

    private boolean modoCorreo;
    private boolean actualizando = false;

    // ==================================================
    // CONSTRUCTOR
    // ==================================================

    private CampoTelefono(
            Context context,
            EditText campo,
            boolean permiteCorreo,
            int altura
    ) {

        super(context);

        this.campo = campo;
        this.permiteCorreo = permiteCorreo;
        this.modoCorreo = permiteCorreo;

        setId(R.id.movi_campo_telefono);

        setOrientation(VERTICAL);

        // ==================================================
        // SELECTOR DEL METODO DE ACCESO
        // ==================================================

        btnCorreo = crearBoton("Correo");
        btnTelefono = crearBoton("Teléfono");

        btnCorreo.setContentDescription("Correo electrónico");

        if (permiteCorreo) {

            LinearLayout metodos =
                    new LinearLayout(context);

            metodos.setOrientation(HORIZONTAL);
            metodos.setBaselineAligned(false);
            metodos.setGravity(Gravity.CENTER_VERTICAL);

            LayoutParams parametrosCorreo =
                    new LayoutParams(
                            0,
                            dp(48),
                            1f
                    );

            parametrosCorreo.setMarginEnd(dp(8));

            metodos.addView(
                    btnCorreo,
                    parametrosCorreo
            );

            metodos.addView(
                    btnTelefono,
                    new LayoutParams(
                            0,
                            dp(48),
                            1f
                    )
            );

            LayoutParams parametrosMetodos =
                    new LayoutParams(
                            LayoutParams.MATCH_PARENT,
                            LayoutParams.WRAP_CONTENT
                    );

            parametrosMetodos.bottomMargin = dp(8);

            addView(
                    metodos,
                    parametrosMetodos
            );

            btnCorreo.setOnClickListener(
                    v -> cambiarModo(true)
            );

            btnTelefono.setOnClickListener(
                    v -> cambiarModo(false)
            );
        }

        // ==================================================
        // FILA DEL CAMPO DE TEXTO
        // ==================================================

        LinearLayout filaEntrada =
                new LinearLayout(context);

        filaEntrada.setOrientation(HORIZONTAL);

        filaEntrada.setGravity(
                Gravity.CENTER_VERTICAL
        );

        // Selector del codigo de pais
        selector = crearBoton("");

        selector.setMinWidth(dp(82));
        selector.setMinimumWidth(dp(82));

        selector.setContentDescription(
                "Seleccionar código de país"
        );

        selector.setBackgroundResource(
                R.drawable.bg_login_input
        );

        selector.setBackgroundTintList(null);

        LayoutParams parametrosSelector =
                new LayoutParams(
                        LayoutParams.WRAP_CONTENT,
                        altura
                );

        parametrosSelector.setMarginEnd(dp(8));

        filaEntrada.addView(
                selector,
                parametrosSelector
        );

        // Personalizar el campo de texto existente
        campo.setBackgroundResource(
                R.drawable.bg_login_input
        );

        campo.setBackgroundTintList(null);

        campo.setTextColor(
                ContextCompat.getColor(
                        context,
                        R.color.login_text_primary
                )
        );

        campo.setHintTextColor(
                ContextCompat.getColor(
                        context,
                        R.color.login_text_secondary
                )
        );

        campo.setPadding(
                dp(12),
                0,
                dp(12),
                0
        );

        campo.setTextSize(16);
        campo.setSingleLine(true);

        filaEntrada.addView(
                campo,
                new LayoutParams(
                        0,
                        altura,
                        1f
                )
        );

        addView(
                filaEntrada,
                new LayoutParams(
                        LayoutParams.MATCH_PARENT,
                        LayoutParams.WRAP_CONTENT
                )
        );

        selector.setOnClickListener(
                v -> mostrarSelector()
        );

        actualizarModo();

        // ==================================================
        // FORMATO AUTOMATICO DEL TELEFONO
        // ==================================================

        campo.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count
            ) {
            }

            @Override
            public void afterTextChanged(Editable s) {

                if (actualizando || modoCorreo) {
                    return;
                }

                String original = s.toString();

                // Permitir pegar numeros internacionales
                String compacto =
                        original.replaceAll("[\\s-]", "");

                if (!TelefonoUtils.obtenerPrefijo(
                        compacto).isEmpty()) {

                    cargarNumero(compacto);

                    return;
                }

                String resultado =
                        TelefonoUtils.formatear(original);

                if (original.equals(resultado)) {
                    return;
                }

                int cursor = campo.getSelectionStart();

                if (cursor < 0) {
                    cursor = original.length();
                }

                cursor = Math.min(
                        cursor,
                        original.length()
                );

                int digitosAntes =
                        TelefonoUtils.soloDigitos(
                                original.substring(0, cursor)
                        ).length();

                actualizando = true;

                campo.setText(resultado);

                int nuevaPosicion = 0;
                int digitosEncontrados = 0;

                while (nuevaPosicion < resultado.length()
                        && digitosEncontrados < digitosAntes) {

                    char caracter =
                            resultado.charAt(nuevaPosicion);

                    if (Character.isDigit(caracter)) {
                        digitosEncontrados++;
                    }

                    nuevaPosicion++;
                }

                campo.setSelection(nuevaPosicion);

                actualizando = false;
            }
        });
    }

    // ==================================================
    // CREAR BOTONES
    // ==================================================

    private Button crearBoton(String texto) {

        Button boton = new Button(getContext());

        boton.setText(texto);
        boton.setAllCaps(false);
        boton.setTextSize(13);
        boton.setSingleLine(true);
        boton.setIncludeFontPadding(false);

        boton.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        boton.setMinWidth(0);
        boton.setMinimumWidth(0);
        boton.setMinHeight(0);
        boton.setMinimumHeight(0);

        boton.setPadding(
                dp(8),
                0,
                dp(8),
                0
        );

        boton.setGravity(Gravity.CENTER);

        boton.setElevation(0);
        boton.setStateListAnimator(null);

        boton.setBackgroundTintList(null);

        boton.setTextColor(
                ContextCompat.getColor(
                        getContext(),
                        R.color.login_text_primary
                )
        );

        return boton;
    }

    // ==================================================
    // PERSONALIZAR BOTONES DE METODO DE ACCESO
    // ==================================================

    private void estiloMetodo(
            Button boton,
            boolean seleccionado
    ) {

        GradientDrawable fondo =
                new GradientDrawable();

        fondo.setCornerRadius(dp(14));

        fondo.setColor(
                android.graphics.Color.parseColor(
                        seleccionado
                                ? "#FFF1E8"
                                : "#FFFFFF"
                )
        );

        fondo.setStroke(
                dp(1),
                android.graphics.Color.parseColor(
                        seleccionado
                                ? "#FD7B41"
                                : "#E7DDD6"
                )
        );

        boton.setBackground(fondo);
        boton.setBackgroundTintList(null);

        boton.setSelected(seleccionado);

        boton.setTextColor(
                android.graphics.Color.parseColor(
                        seleccionado
                                ? "#A54119"
                                : "#757B80"
                )
        );

        boton.setTypeface(
                android.graphics.Typeface.DEFAULT,
                seleccionado
                        ? android.graphics.Typeface.BOLD
                        : android.graphics.Typeface.NORMAL
        );
    }

    // ==================================================
    // INSTALAR EL COMPONENTE
    // ==================================================

    public static CampoTelefono instalar(
            EditText campo,
            boolean permiteCorreo
    ) {

        ViewGroup padre =
                (ViewGroup) campo.getParent();

        int posicion =
                padre.indexOfChild(campo);

        ViewGroup.LayoutParams originales =
                campo.getLayoutParams();

        int altura = originales.height > 0
                ? originales.height
                : Math.round(
                56 * campo.getResources()
                        .getDisplayMetrics().density
        );

        padre.removeView(campo);

        CampoTelefono componente =
                new CampoTelefono(
                        campo.getContext(),
                        campo,
                        permiteCorreo,
                        altura
                );

        // Permitir espacio para los dos botones superiores
        if (permiteCorreo) {

            originales.height =
                    ViewGroup.LayoutParams.WRAP_CONTENT;
        }

        padre.addView(
                componente,
                posicion,
                originales
        );

        return componente;
    }

    // ==================================================
    // CAMBIAR ENTRE CORREO Y TELEFONO
    // ==================================================

    private void cambiarModo(boolean correo) {

        if (!permiteCorreo || modoCorreo == correo) {
            return;
        }

        actualizando = true;

        modoCorreo = correo;

        campo.setText("");
        campo.setError(null);

        actualizando = false;

        actualizarModo();

        campo.requestFocus();
    }

    // ==================================================
    // SELECTOR DE CODIGO DE PAIS
    // ==================================================

    private void mostrarSelector() {

        if (modoCorreo) {
            return;
        }

        String[] opciones = {
                "🇲🇽 México (+52)",
                "🇺🇸 Estados Unidos / Canadá (+1)"
        };

        new MoviDialog(getContext())
                .setTitle("Código de país")
                .setSingleChoiceItems(
                        opciones,
                        "+52".equals(prefijo) ? 0 : 1,
                        (dialog, posicion) -> {

                            prefijo = posicion == 0
                                    ? "+52"
                                    : "+1";

                            actualizarModo();

                            campo.setError(null);

                            dialog.dismiss();

                            campo.requestFocus();
                        }
                )
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ==================================================
    // ACTUALIZAR APARIENCIA Y TIPO DE TECLADO
    // ==================================================

    private void actualizarModo() {

        actualizando = true;

        estiloMetodo(btnCorreo, modoCorreo);
        estiloMetodo(btnTelefono, !modoCorreo);

        if (modoCorreo) {

            // Ocultar completamente el selector de pais
            selector.setVisibility(View.GONE);

            campo.setInputType(
                    InputType.TYPE_CLASS_TEXT |
                            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            );

            campo.setHint("Correo electrónico");

            if (Build.VERSION.SDK_INT >= 26) {

                campo.setAutofillHints("emailAddress");
            }

        } else {

            // Mostrar el selector a la izquierda
            selector.setVisibility(View.VISIBLE);

            selector.setText(
                    "+52".equals(prefijo)
                            ? "🇲🇽 +52 ▾"
                            : "🇺🇸 +1 ▾"
            );

            campo.setInputType(
                    InputType.TYPE_CLASS_PHONE
            );

            campo.setHint("000-000-0000");

            if (Build.VERSION.SDK_INT >= 26) {

                campo.setAutofillHints("phoneNational");
            }
        }

        campo.setSingleLine(true);

        actualizando = false;
    }

    // ==================================================
    // VALIDAR EL METODO SELECCIONADO
    // ==================================================

    public boolean validarEntrada() {

        campo.setError(null);

        String texto =
                campo.getText().toString().trim();

        if (modoCorreo) {

            if (!Patterns.EMAIL_ADDRESS
                    .matcher(texto).matches()) {

                campo.setError(
                        "Ingresa un correo electrónico válido"
                );

                campo.requestFocus();

                return false;
            }

        } else {

            if (TelefonoUtils.convertirE164(
                    prefijo,
                    texto
            ).isEmpty()) {

                campo.setError(
                        "Ingresa un teléfono de 10 dígitos"
                );

                campo.requestFocus();

                return false;
            }
        }

        return true;
    }

    // ==================================================
    // OBTENER VALOR PARA FIREBASE
    // ==================================================

    public String obtenerValor() {

        String texto =
                campo.getText().toString().trim();

        if (modoCorreo) {

            return texto;
        }

        return TelefonoUtils.convertirE164(
                prefijo,
                texto
        );
    }

    public boolean esModoCorreo() {

        return modoCorreo;
    }

    // ==================================================
    // CARGAR TELEFONO EXISTENTE
    // ==================================================

    public boolean cargarNumero(String telefono) {

        String nuevoPrefijo =
                TelefonoUtils.obtenerPrefijo(telefono);

        if (nuevoPrefijo.isEmpty()) {
            return false;
        }

        prefijo = nuevoPrefijo;
        modoCorreo = false;

        actualizarModo();

        actualizando = true;

        campo.setText(
                TelefonoUtils.formatear(
                        TelefonoUtils.obtenerNumeroNacional(
                                telefono
                        )
                )
        );

        campo.setSelection(
                campo.getText().length()
        );

        actualizando = false;

        return true;
    }

    // ==================================================
    // HABILITAR O DESHABILITAR CONTROLES
    // ==================================================

    public void habilitar(boolean habilitado) {

        selector.setEnabled(habilitado);
        campo.setEnabled(habilitado);

        btnCorreo.setEnabled(habilitado);
        btnTelefono.setEnabled(habilitado);
    }

    // ==================================================
    // GUARDAR ESTADO
    // ==================================================

    @Override
    protected Parcelable onSaveInstanceState() {

        Bundle estado = new Bundle();

        estado.putParcelable(
                "super",
                super.onSaveInstanceState()
        );

        estado.putString("prefijo", prefijo);

        estado.putBoolean("correo", modoCorreo);

        estado.putString(
                "texto",
                campo.getText().toString()
        );

        return estado;
    }

    @Override
    protected void onRestoreInstanceState(
            Parcelable state
    ) {

        if (!(state instanceof Bundle)) {

            super.onRestoreInstanceState(state);

            return;
        }

        Bundle estado = (Bundle) state;

        super.onRestoreInstanceState(
                estado.getParcelable("super")
        );

        prefijo =
                estado.getString("prefijo", "+52");

        modoCorreo = permiteCorreo &&
                estado.getBoolean("correo");

        actualizarModo();

        campo.setText(
                estado.getString("texto", "")
        );

        campo.setSelection(
                campo.getText().length()
        );
    }

    @Override
    protected void dispatchSaveInstanceState(
            SparseArray<Parcelable> container
    ) {

        dispatchFreezeSelfOnly(container);
    }

    @Override
    protected void dispatchRestoreInstanceState(
            SparseArray<Parcelable> container
    ) {

        dispatchThawSelfOnly(container);
    }

    // ==================================================
    // CONVERTIR DP A PIXELES
    // ==================================================

    private int dp(int valor) {

        return Math.round(
                valor * getResources()
                        .getDisplayMetrics().density
        );
    }
}