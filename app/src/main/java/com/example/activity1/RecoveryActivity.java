package com.example.activity1;

import android.content.Intent;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.ScrollView;
import androidx.core.view.OneShotPreDrawListener;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.facebook.login.LoginManager;

public class RecoveryActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etIdentificador;
    private CampoTelefono campoRecuperacion;
    private ScrollView scrollRecovery;
    private View heroRecovery;
    private boolean tecladoVisible = false;
    private Button btnEnviarCodigo;
    private ProgressBar progress;
    private TextView tvVolverLogin;

    private boolean procesando = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_recovery);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(true);

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Eliminar cualquier sesión anterior
        limpiarSesion();

        // Vincular elementos de la interfaz
        etIdentificador = findViewById(
                R.id.etIdentificadorRecovery);
        campoRecuperacion = CampoTelefono.instalar(etIdentificador, true);

        btnEnviarCodigo = findViewById(
                R.id.btnEnviarCodigoRecovery);

        progress = findViewById(
                R.id.progressRecovery);

        tvVolverLogin = findViewById(
                R.id.tvVolverLoginRecovery);

        configurarTeclado(savedInstanceState == null);
        configurarAnimaciones();
        etIdentificador.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etIdentificador.setOnEditorActionListener((v, accion, evento) -> {
            if (accion == EditorInfo.IME_ACTION_DONE) {
                buscarCuenta();
                return true;
            }
            return false;
        });

        // Buscar cuenta
        btnEnviarCodigo.setOnClickListener(
                v -> buscarCuenta());

        // Regresar al inicio de sesión
        tvVolverLogin.setOnClickListener(
                v -> finish());
    }

    // ==================================================
    // VALIDAR IDENTIFICADOR
    // ==================================================

    private void buscarCuenta() {

        if (procesando) {
            return;
        }

        if (!campoRecuperacion.validarEntrada()) {
            return;
        }

        String identificador = campoRecuperacion.obtenerValor();

        if (campoRecuperacion.esModoCorreo()) {
            // Los correos se usan como identificadores de documentos.
            if (identificador.contains("/")) {
                etIdentificador.setError("Ingresa un correo válido");
                etIdentificador.requestFocus();
                return;
            }
            buscarPorCorreo(identificador);
        } else {
            buscarPorTelefono(identificador);
        }
    }

    // ==================================================
    // BUSCAR CUENTA POR CORREO
    // ==================================================

    private void buscarPorCorreo(String correo) {

        mostrarCarga(true);

        db.collection("correos")
                .document(correo)
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    if (!documento.exists()) {

                        mostrarCuentaNoEncontrada();
                        return;
                    }

                    String telefono =
                            documento.getString("telefono");

                    if (!esTelefonoPrueba(telefono)) {

                        mostrarCuentaNoEncontrada();
                        return;
                    }

                    comprobarIndices(correo, telefono);
                })
                .addOnFailureListener(e -> {

                    Log.e(
                            "MOVI_RECOVERY",
                            "Error al buscar correo",
                            e
                    );

                    mostrarCuentaNoEncontrada();
                });
    }

    // ==================================================
    // BUSCAR CUENTA POR TELÉFONO
    // ==================================================

    private void buscarPorTelefono(String telefono) {

        if (!esTelefonoPrueba(telefono)) {

            mostrarCuentaNoEncontrada();
            return;
        }

        mostrarCarga(true);

        db.collection("telefonos")
                .document(telefono)
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    if (!documento.exists()) {

                        mostrarCuentaNoEncontrada();
                        return;
                    }

                    String correo =
                            documento.getString("correo");

                    if (correo == null || correo.isEmpty()) {

                        mostrarCuentaNoEncontrada();
                        return;
                    }

                    comprobarIndices(correo, telefono);
                })
                .addOnFailureListener(e -> {

                    Log.e(
                            "MOVI_RECOVERY",
                            "Error al buscar teléfono",
                            e
                    );

                    mostrarCuentaNoEncontrada();
                });
    }

    // ==================================================
    // COMPROBAR QUE LOS ÍNDICES COINCIDAN
    // ==================================================

    private void comprobarIndices(
            String correo,
            String telefono) {

        db.collection("telefonos")
                .document(telefono)
                .get(Source.SERVER)
                .addOnSuccessListener(documentoTelefono -> {

                    if (!documentoTelefono.exists() ||
                            !correo.equals(
                                    documentoTelefono.getString("correo"))) {

                        mostrarCuentaNoEncontrada();
                        return;
                    }

                    db.collection("correos")
                            .document(correo)
                            .get(Source.SERVER)
                            .addOnSuccessListener(documentoCorreo -> {

                                if (!documentoCorreo.exists() ||
                                        !telefono.equals(
                                                documentoCorreo
                                                        .getString("telefono"))) {

                                    mostrarCuentaNoEncontrada();
                                    return;
                                }

                                abrirVerificacion(
                                        correo,
                                        telefono
                                );
                            })
                            .addOnFailureListener(e -> {

                                mostrarCuentaNoEncontrada();
                            });
                })
                .addOnFailureListener(e -> {

                    mostrarCuentaNoEncontrada();
                });
    }

    // ==================================================
    // VALIDAR NÚMEROS DE PRUEBA
    // ==================================================

    private boolean esTelefonoPrueba(String telefono) {

        return BuildConfig.DEBUG && telefono != null
                && TelefonoUtils.esTelefonoPrueba(telefono);
    }

    // ==================================================
    // ABRIR VERIFICACIÓN DE RECUPERACIÓN
    // ==================================================

    private void abrirVerificacion(
            String correo,
            String telefono) {

        mostrarCarga(false);

        if (isFinishing() || isDestroyed()) {
            return;
        }

        Intent intent = new Intent(
                RecoveryActivity.this,
                RecoveryVerificationActivity.class
        );

        intent.putExtra("correo", correo);
        intent.putExtra("telefono", telefono);

        startActivity(intent);

        finish();
    }

    // ==================================================
    // CUENTA NO DISPONIBLE PARA RECUPERACIÓN
    // ==================================================

    private void mostrarCuentaNoEncontrada() {

        mostrarCarga(false);

        if (isFinishing() || isDestroyed()) {
            return;
        }

        new MoviDialog(this)
                .setTitle("No se pudo recuperar la cuenta")
                .setMessage(
                        "Comprueba los datos ingresados e inténtalo " +
                                "nuevamente.\n\n" +
                                "Si te registraste con Google o Facebook, " +
                                "utiliza ese método para iniciar sesión."
                )
                .setPositiveButton("Aceptar", null)
                .show();
    }

    // ==================================================
    // LIMPIAR SESIÓN ANTERIOR
    // ==================================================

    private void limpiarSesion() {

        auth.signOut();

        LoginManager.getInstance().logOut();

        getSharedPreferences(
                "movi_session",
                MODE_PRIVATE
        ).edit()
                .remove("uid_confirmado")
                .commit();
    }

    // ==================================================
    // CONTROL DEL ESTADO DE CARGA
    // ==================================================

    private void mostrarCarga(boolean cargando) {

        procesando = cargando;

        progress.setVisibility(
                cargando ? View.VISIBLE : View.GONE
        );

        campoRecuperacion.habilitar(!cargando);
        btnEnviarCodigo.setEnabled(!cargando);
        tvVolverLogin.setEnabled(!cargando);

        btnEnviarCodigo.setText(
                cargando
                        ? "Buscando cuenta..."
                        : "Enviar código"
        );
    }

    // ==================================================
    // TECLADO Y ANIMACIONES
    // ==================================================

    private void configurarTeclado(boolean primeraApertura) {
        scrollRecovery = findViewById(R.id.main);
        heroRecovery = findViewById(R.id.heroRecoveryContainer);

        etIdentificador.setOnFocusChangeListener((v, tieneFoco) -> {
            if (tieneFoco && tecladoVisible) {
                programarAjusteFormulario();
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(scrollRecovery, (v, insets) -> {
            Insets espacio = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
            v.setPadding(espacio.left, espacio.top, espacio.right, espacio.bottom);

            boolean estabaVisible = tecladoVisible;
            tecladoVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            heroRecovery.setVisibility(tecladoVisible ? View.GONE : View.VISIBLE);

            if (tecladoVisible) {
                programarAjusteFormulario();
            } else if (estabaVisible) {
                OneShotPreDrawListener.add(scrollRecovery, () -> {
                    if (!tecladoVisible) scrollRecovery.scrollTo(0, 0);
                });
            }
            return insets;
        });

        if (primeraApertura) scrollRecovery.requestFocus();
        ViewCompat.requestApplyInsets(scrollRecovery);
    }

    private void programarAjusteFormulario() {
        OneShotPreDrawListener.add(scrollRecovery, this::ajustarFormularioVisible);
        scrollRecovery.invalidate();
    }

    private void ajustarFormularioVisible() {
        if (!tecladoVisible || isFinishing() || isDestroyed() || !etIdentificador.hasFocus()) {
            return;
        }
        int altoDisponible = scrollRecovery.getHeight()
                - scrollRecovery.getPaddingTop() - scrollRecovery.getPaddingBottom();
        if (altoDisponible <= 0) return;

        Rect objetivo = rectanguloEnScroll(etIdentificador);
        Rect ambos = new Rect(objetivo);
        ambos.union(rectanguloEnScroll(btnEnviarCodigo));
        int margen = dp(12);
        // Si hay suficiente espacio, mantener visible tambien el boton.
        if (ambos.height() + 2 * margen <= altoDisponible) objetivo.set(ambos);
        margen = Math.min(margen, Math.max(0, (altoDisponible - objetivo.height()) / 2));
        objetivo.top -= margen;
        objetivo.bottom += margen;

        int scrollY = scrollRecovery.getScrollY();
        int arriba = scrollY + scrollRecovery.getPaddingTop();
        int abajo = arriba + altoDisponible;
        if (objetivo.top < arriba) {
            scrollRecovery.scrollTo(0, objetivo.top - scrollRecovery.getPaddingTop());
        } else if (objetivo.bottom > abajo) {
            scrollRecovery.scrollTo(0, scrollY + objetivo.bottom - abajo);
        }
    }

    private Rect rectanguloEnScroll(View campo) {
        Rect rect = new Rect(0, 0, campo.getWidth(), campo.getHeight());
        scrollRecovery.offsetDescendantRectToMyCoords(campo, rect);
        return rect;
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    private void configurarAnimaciones() {
        View tarjeta = findViewById(R.id.cardRecoveryContainer);
        tarjeta.startAnimation(AnimationUtils.loadAnimation(this, R.anim.login_form_enter));
        btnEnviarCodigo.setOnTouchListener((v, evento) -> {
            switch (evento.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                    break;
            }
            return false;
        });
    }
}
