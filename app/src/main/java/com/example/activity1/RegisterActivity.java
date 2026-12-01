package com.example.activity1;

import android.content.Intent;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.method.PasswordTransformationMethod;
import android.util.Patterns;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;

public class RegisterActivity extends AppCompatActivity {

    // ==================================================
    // ELEMENTOS DE LA INTERFAZ
    // ==================================================

    private EditText etCorreo;
    private EditText etTelefono;
    private EditText etDireccion;
    private EditText etContrasena;
    private EditText etConfirmarContrasena;

    private CampoTelefono campoTelefonoRegistro;

    private Button btnCrearCuenta;
    private TextView tvVolverLogin;

    private TextView tvTogglePasswordRegistro;
    private TextView tvToggleConfirmarPassword;

    private ProgressBar progressRegistro;

    private ScrollView scrollRegistro;
    private View heroRegistro;

    private boolean tecladoVisible = false;

    // ==================================================
    // INICIALIZACION
    // ==================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_register);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        // Iconos oscuros sobre las barras claras

        WindowCompat.getInsetsController(
                getWindow(),
                getWindow().getDecorView()
        ).setAppearanceLightStatusBars(true);

        WindowCompat.getInsetsController(
                getWindow(),
                getWindow().getDecorView()
        ).setAppearanceLightNavigationBars(true);

        // Vincular elementos

        etCorreo = findViewById(
                R.id.etCorreoRegistro
        );

        etTelefono = findViewById(
                R.id.etTelefonoRegistro
        );

        etDireccion = findViewById(
                R.id.etDireccionRegistro
        );

        etContrasena = findViewById(
                R.id.etContrasenaRegistro
        );

        etConfirmarContrasena = findViewById(
                R.id.etConfirmarContrasena
        );

        btnCrearCuenta = findViewById(
                R.id.btnCrearCuenta
        );

        tvVolverLogin = findViewById(
                R.id.tvVolverLogin
        );

        progressRegistro = findViewById(
                R.id.progressRegistro
        );

        tvTogglePasswordRegistro = findViewById(
                R.id.tvTogglePasswordRegistro
        );

        tvToggleConfirmarPassword = findViewById(
                R.id.tvToggleConfirmarPassword
        );

        // Instalar el componente telefonico

        campoTelefonoRegistro =
                CampoTelefono.instalar(
                        etTelefono,
                        false
                );

        // Configurar visores de contrasena

        configurarVisorContrasena(
                etContrasena,
                tvTogglePasswordRegistro
        );

        configurarVisorContrasena(
                etConfirmarContrasena,
                tvToggleConfirmarPassword
        );

        // Configurar teclado y desplazamiento

        configurarTecladoRegistro(
                savedInstanceState == null
        );

        configurarAccionesTeclado();

        configurarAnimaciones();

        // Crear cuenta

        btnCrearCuenta.setOnClickListener(
                v -> validarRegistro()
        );

        // Regresar al login

        tvVolverLogin.setOnClickListener(
                v -> finish()
        );
    }

    // ==================================================
    // VALIDAR REGISTRO
    // ==================================================

    private void validarRegistro() {

        String correo =
                etCorreo.getText()
                        .toString().trim();

        String telefono =
                campoTelefonoRegistro.obtenerValor();

        String direccion =
                etDireccion.getText()
                        .toString().trim();

        String contrasena =
                etContrasena.getText().toString();

        String confirmar =
                etConfirmarContrasena
                        .getText().toString();

        // Validar correo

        if (correo.isEmpty()) {

            etCorreo.setError(
                    "Ingresa tu correo electrónico"
            );

            etCorreo.requestFocus();

            return;
        }

        if (!Patterns.EMAIL_ADDRESS
                .matcher(correo).matches()) {

            etCorreo.setError(
                    "Ingresa un correo válido"
            );

            etCorreo.requestFocus();

            return;
        }

        // Validar telefono

        if (!campoTelefonoRegistro.validarEntrada()) {

            return;
        }

        // Permitir solamente telefonos de prueba

        if (!BuildConfig.DEBUG ||
                !TelefonoUtils.esTelefonoPrueba(telefono)) {

            etTelefono.setError(
                    "Utiliza un número de prueba de Firebase"
            );

            etTelefono.requestFocus();

            return;
        }

        // Validar direccion

        if (direccion.isEmpty()) {

            etDireccion.setError(
                    "Ingresa tu dirección"
            );

            etDireccion.requestFocus();

            return;
        }

        // Validar contrasena

        if (contrasena.length() < 6) {

            etContrasena.setError(
                    "Utiliza al menos 6 caracteres"
            );

            etContrasena.requestFocus();

            return;
        }

        // Confirmar contrasena

        if (!contrasena.equals(confirmar)) {

            etConfirmarContrasena.setError(
                    "Las contraseñas no coinciden"
            );

            etConfirmarContrasena.requestFocus();

            return;
        }

        crearCuenta(
                correo,
                telefono,
                direccion,
                contrasena
        );
    }

    // ==================================================
    // CREAR CUENTA EN FIREBASE
    // ==================================================

    private void crearCuenta(
            String correo,
            String telefono,
            String direccion,
            String contrasena
    ) {

        mostrarCarga(true);

        FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(
                        correo,
                        contrasena
                )
                .addOnCompleteListener(this, task -> {

                    mostrarCarga(false);

                    if (task.isSuccessful()) {

                        Intent intent = new Intent(
                                RegisterActivity.this,
                                VerificationActivity.class
                        );

                        intent.putExtra(
                                "correo",
                                correo
                        );

                        intent.putExtra(
                                "telefono",
                                telefono
                        );

                        intent.putExtra(
                                "direccion",
                                direccion
                        );

                        startActivity(intent);

                    } else {

                        String mensaje =
                                task.getException() != null
                                        ? task.getException()
                                        .getMessage()
                                        : "Error desconocido";

                        new MoviDialog(
                                RegisterActivity.this
                        )
                                .setTitle(
                                        "No se pudo crear la cuenta"
                                )
                                .setMessage(mensaje)
                                .setPositiveButton(
                                        "Aceptar",
                                        null
                                )
                                .show();
                    }
                });
    }

    // ==================================================
    // VISOR DE CONTRASENA
    // ==================================================

    private void configurarVisorContrasena(
            EditText campo,
            TextView visor
    ) {

        // Conservar tipografia original

        Typeface tipografia = campo.getTypeface();

        campo.setTransformationMethod(
                PasswordTransformationMethod.getInstance()
        );

        campo.setTypeface(tipografia);

        visor.setText("Mostrar");

        visor.setOnClickListener(v -> {

            boolean estaOculta =
                    campo.getTransformationMethod()
                            instanceof PasswordTransformationMethod;

            int inicio =
                    campo.getSelectionStart();

            int fin =
                    campo.getSelectionEnd();

            if (estaOculta) {

                campo.setTransformationMethod(null);

                visor.setText("Ocultar");

                visor.setContentDescription(
                        "Ocultar contraseña"
                );

            } else {

                campo.setTransformationMethod(
                        PasswordTransformationMethod
                                .getInstance()
                );

                visor.setText("Mostrar");

                visor.setContentDescription(
                        "Mostrar contraseña"
                );
            }

            campo.setTypeface(tipografia);

            int longitud =
                    campo.getText().length();

            if (inicio >= 0 && fin >= 0) {

                campo.setSelection(
                        Math.min(inicio, longitud),
                        Math.min(fin, longitud)
                );

            } else {

                campo.setSelection(longitud);
            }
        });
    }

    // ==================================================
    // CONFIGURACION DEL TECLADO
    // ==================================================

    private void configurarTecladoRegistro(
            boolean primeraApertura
    ) {

        scrollRegistro = findViewById(R.id.main);

        heroRegistro = findViewById(
                R.id.heroRegisterContainer
        );

        // Desplazar la pantalla cuando cambia el foco

        View.OnFocusChangeListener listener =
                (v, tieneFoco) -> {

                    if (tieneFoco && tecladoVisible) {

                        programarAjusteFormulario();
                    }
                };

        etCorreo.setOnFocusChangeListener(listener);

        etTelefono.setOnFocusChangeListener(listener);

        etDireccion.setOnFocusChangeListener(listener);

        etContrasena.setOnFocusChangeListener(listener);

        etConfirmarContrasena
                .setOnFocusChangeListener(listener);

        // Detectar teclado y barras del sistema

        ViewCompat.setOnApplyWindowInsetsListener(
                scrollRegistro,
                (v, insets) -> {

                    Insets espacio = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    v.setPadding(
                            espacio.left,
                            espacio.top,
                            espacio.right,
                            espacio.bottom
                    );

                    boolean estabaVisible =
                            tecladoVisible;

                    tecladoVisible = insets.isVisible(
                            WindowInsetsCompat.Type.ime()
                    );

                    // Ocultar temporalmente el encabezado

                    heroRegistro.setVisibility(
                            tecladoVisible
                                    ? View.GONE
                                    : View.VISIBLE
                    );

                    if (tecladoVisible) {

                        programarAjusteFormulario();

                    } else if (estabaVisible) {

                        OneShotPreDrawListener.add(
                                scrollRegistro,
                                () -> {

                                    if (!tecladoVisible) {

                                        scrollRegistro.scrollTo(
                                                0,
                                                0
                                        );
                                    }
                                }
                        );
                    }

                    return insets;
                }
        );

        // No abrir automaticamente el teclado

        if (primeraApertura) {

            scrollRegistro.requestFocus();
        }

        ViewCompat.requestApplyInsets(
                scrollRegistro
        );
    }

    // ==================================================
    // PROGRAMAR DESPLAZAMIENTO
    // ==================================================

    private void programarAjusteFormulario() {

        OneShotPreDrawListener.add(
                scrollRegistro,
                this::ajustarFormularioVisible
        );

        scrollRegistro.invalidate();
    }

    // ==================================================
    // MANTENER VISIBLE EL CAMPO ACTIVO
    // ==================================================

    private void ajustarFormularioVisible() {

        if (!tecladoVisible ||
                isFinishing() ||
                isDestroyed()) {

            return;
        }

        View campoActivo =
                scrollRegistro.findFocus();

        if (!(campoActivo instanceof EditText)) {

            return;
        }

        int altoDisponible =
                scrollRegistro.getHeight()
                        - scrollRegistro.getPaddingTop()
                        - scrollRegistro.getPaddingBottom();

        if (altoDisponible <= 0) {

            return;
        }

        Rect objetivo = new Rect(
                0,
                0,
                campoActivo.getWidth(),
                campoActivo.getHeight()
        );

        scrollRegistro.offsetDescendantRectToMyCoords(
                campoActivo,
                objetivo
        );

        // Espacio adicional alrededor del campo

        int margen = Math.min(
                dp(16),
                Math.max(
                        0,
                        (altoDisponible
                                - objetivo.height()) / 2
                )
        );

        objetivo.top -= margen;

        objetivo.bottom += margen;

        int scrollY =
                scrollRegistro.getScrollY();

        int limiteSuperior =
                scrollY
                        + scrollRegistro.getPaddingTop();

        int limiteInferior =
                limiteSuperior + altoDisponible;

        if (objetivo.top < limiteSuperior) {

            scrollRegistro.scrollTo(
                    0,
                    objetivo.top
                            - scrollRegistro.getPaddingTop()
            );

        } else if (objetivo.bottom > limiteInferior) {

            scrollRegistro.scrollTo(
                    0,
                    scrollY
                            + objetivo.bottom
                            - limiteInferior
            );
        }
    }

    // ==================================================
    // BOTON SIGUIENTE DEL TECLADO
    // ==================================================

    private void configurarAccionesTeclado() {

        configurarSiguiente(
                etCorreo,
                etTelefono
        );

        configurarSiguiente(
                etTelefono,
                etDireccion
        );

        configurarSiguiente(
                etDireccion,
                etContrasena
        );

        configurarSiguiente(
                etContrasena,
                etConfirmarContrasena
        );
    }

    private void configurarSiguiente(
            EditText actual,
            EditText siguiente
    ) {

        actual.setImeOptions(
                EditorInfo.IME_ACTION_NEXT
        );

        actual.setOnEditorActionListener(
                (v, actionId, event) -> {

                    if (actionId ==
                            EditorInfo.IME_ACTION_NEXT) {

                        siguiente.requestFocus();

                        return true;
                    }

                    return false;
                }
        );
    }

    // ==================================================
    // ANIMACIONES
    // ==================================================

    private void configurarAnimaciones() {

        View tarjeta = findViewById(
                R.id.cardRegisterContainer
        );

        tarjeta.startAnimation(
                AnimationUtils.loadAnimation(
                        this,
                        R.anim.login_form_enter
                )
        );

        btnCrearCuenta.setOnTouchListener(
                (v, event) -> {

                    switch (event.getActionMasked()) {

                        case MotionEvent.ACTION_DOWN:

                            v.animate()
                                    .scaleX(0.97f)
                                    .scaleY(0.97f)
                                    .setDuration(80)
                                    .start();

                            break;

                        case MotionEvent.ACTION_UP:

                        case MotionEvent.ACTION_CANCEL:

                            v.animate()
                                    .scaleX(1f)
                                    .scaleY(1f)
                                    .setDuration(120)
                                    .start();

                            break;
                    }

                    return false;
                }
        );
    }

    // ==================================================
    // ESTADO DE CARGA
    // ==================================================

    private void mostrarCarga(boolean cargando) {

        btnCrearCuenta.setEnabled(!cargando);

        etCorreo.setEnabled(!cargando);

        campoTelefonoRegistro.habilitar(!cargando);

        etDireccion.setEnabled(!cargando);

        etContrasena.setEnabled(!cargando);

        etConfirmarContrasena.setEnabled(!cargando);

        tvTogglePasswordRegistro.setEnabled(
                !cargando
        );

        tvToggleConfirmarPassword.setEnabled(
                !cargando
        );

        tvVolverLogin.setEnabled(!cargando);

        progressRegistro.setVisibility(
                cargando
                        ? View.VISIBLE
                        : View.GONE
        );

        btnCrearCuenta.setText(
                cargando
                        ? "Creando cuenta..."
                        : "Crear cuenta"
        );

        btnCrearCuenta.animate()
                .alpha(cargando ? 0.88f : 1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(150)
                .start();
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