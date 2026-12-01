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
import android.graphics.Typeface;
import android.text.method.PasswordTransformationMethod;
import android.view.inputmethod.InputMethodManager;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.UserInfo;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import com.facebook.login.LoginManager;

public class ResetPasswordActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etNuevaContrasena;
    private EditText etConfirmarContrasena;

    private Button btnActualizar;
    private ProgressBar progress;
    private TextView tvCancelar;
    private TextView visorNueva;
    private TextView visorConfirmar;
    private ScrollView scrollReset;
    private View heroReset;
    private boolean tecladoVisible = false;

    private String uid;
    private String correo;
    private String telefono;

    private boolean procesando = false;
    private boolean identidadValidada = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_reset_password);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(true);

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Vincular elementos de la interfaz
        etNuevaContrasena = findViewById(
                R.id.etNuevaContrasena);

        etConfirmarContrasena = findViewById(
                R.id.etConfirmarNuevaContrasena);

        btnActualizar = findViewById(
                R.id.btnActualizarContrasena);

        progress = findViewById(
                R.id.progressResetPassword);

        tvCancelar = findViewById(
                R.id.tvCancelarResetPassword);

        visorNueva = findViewById(R.id.tvToggleNuevaContrasena);
        visorConfirmar = findViewById(R.id.tvToggleConfirmarNuevaContrasena);
        configurarVisor(etNuevaContrasena, visorNueva, "nueva contraseña");
        configurarVisor(etConfirmarContrasena, visorConfirmar, "confirmación de contraseña");
        configurarTeclado(savedInstanceState == null);
        configurarAnimaciones();
        configurarAccionesTeclado();

        // Recuperar información de la verificación
        uid = getIntent().getStringExtra("uid");
        correo = getIntent().getStringExtra("correo");
        telefono = getIntent().getStringExtra("telefono");

        // Impedir el acceso al mapa durante la recuperación
        getSharedPreferences(
                "movi_session",
                MODE_PRIVATE
        ).edit()
                .remove("uid_confirmado")
                .commit();

        mostrarCarga(true);

        btnActualizar.setOnClickListener(
                v -> actualizarContrasena());

        tvCancelar.setOnClickListener(
                v -> confirmarCancelacion());

        // Controlar botón de retroceso
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        confirmarCancelacion();
                    }
                });

        comprobarSesion();
    }

    // ==================================================
    // COMPROBAR SESIÓN DE RECUPERACIÓN
    // ==================================================

    private boolean correspondeCuenta(FirebaseUser usuario) {

        if (!BuildConfig.DEBUG ||
                usuario == null ||
                uid == null ||
                correo == null ||
                telefono == null ||
                !TelefonoUtils.esTelefonoPrueba(telefono) ||
                usuario.getEmail() == null ||
                !uid.equals(usuario.getUid()) ||
                !correo.equalsIgnoreCase(usuario.getEmail()) ||
                !telefono.equals(usuario.getPhoneNumber())) {

            return false;
        }

        // Solo permitir cuentas con contraseña
        for (UserInfo proveedor : usuario.getProviderData()) {

            if ("password".equals(proveedor.getProviderId())) {

                return true;
            }
        }

        return false;
    }

    private void comprobarSesion() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (!correspondeCuenta(usuario)) {

            finalizarConError(
                    "No existe una sesión de recuperación válida.");

            return;
        }

        mostrarCarga(true);

        // Comprobar el proveedor de la sesión actual
        usuario.getIdToken(true)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful() ||
                            task.getResult() == null) {

                        finalizarConError(
                                "No se pudo comprobar la sesión.");

                        return;
                    }

                    String proveedor = task.getResult()
                            .getSignInProvider();

                    if (!"phone".equals(proveedor)) {

                        finalizarConError(
                                "Debes verificar primero tu teléfono.");

                        return;
                    }

                    comprobarPerfil(usuario);
                });
    }

    // ==================================================
    // COMPROBAR PERFIL DE FIRESTORE
    // ==================================================

    private void comprobarPerfil(FirebaseUser usuario) {

        db.collection("usuarios")
                .document(usuario.getUid())
                .get(Source.SERVER)
                .addOnSuccessListener(this, documento -> {

                    if (!documento.exists()) {

                        finalizarConError(
                                "No se encontró el perfil de la cuenta.");

                        return;
                    }

                    Boolean activo =
                            documento.getBoolean("activo");

                    Boolean verificado =
                            documento.getBoolean("verificado");

                    String telefonoPerfil =
                            documento.getString("telefono");

                    String correoPerfil =
                            documento.getString("correo");

                    if (!correspondeCuenta(auth.getCurrentUser()) ||
                            !Boolean.TRUE.equals(activo) ||
                            !Boolean.TRUE.equals(verificado) ||
                            !uid.equals(documento.getString("uid")) ||
                            !telefono.equals(telefonoPerfil) ||
                            correoPerfil == null ||
                            !correo.equalsIgnoreCase(correoPerfil)) {

                        finalizarConError(
                                "La cuenta no está disponible " +
                                        "para recuperar su contraseña.");

                        return;
                    }

                    identidadValidada = true;

                    mostrarCarga(false);
                })
                .addOnFailureListener(this, e -> {

                    finalizarConError(
                            "No se pudo comprobar el perfil.");
                });
    }

    // ==================================================
    // VALIDAR NUEVA CONTRASEÑA
    // ==================================================

    private void actualizarContrasena() {

        if (procesando || !identidadValidada) {
            return;
        }

        String nuevaContrasena =
                etNuevaContrasena.getText().toString();

        String confirmarContrasena =
                etConfirmarContrasena.getText().toString();

        if (nuevaContrasena.isEmpty()) {

            etNuevaContrasena.setError(
                    "Ingresa una nueva contraseña");

            etNuevaContrasena.requestFocus();
            return;
        }

        if (nuevaContrasena.length() < 6) {

            etNuevaContrasena.setError(
                    "Debe contener al menos 6 caracteres");

            etNuevaContrasena.requestFocus();
            return;
        }

        if (confirmarContrasena.isEmpty()) {

            etConfirmarContrasena.setError(
                    "Confirma tu contraseña");

            etConfirmarContrasena.requestFocus();
            return;
        }

        if (!nuevaContrasena.equals(confirmarContrasena)) {

            etConfirmarContrasena.setError(
                    "Las contraseñas no coinciden");

            etConfirmarContrasena.requestFocus();
            return;
        }

        FirebaseUser usuario = auth.getCurrentUser();

        if (!correspondeCuenta(usuario)) {

            finalizarConError(
                    "La sesión de recuperación ya no es válida.");

            return;
        }

        ocultarTeclado();
        guardarNuevaContrasena(
                usuario,
                nuevaContrasena
        );
    }

    // ==================================================
    // ACTUALIZAR CONTRASEÑA EN FIREBASE AUTH
    // ==================================================

    private void guardarNuevaContrasena(
            FirebaseUser usuario,
            String nuevaContrasena) {

        mostrarCarga(true);

        usuario.updatePassword(nuevaContrasena)
                .addOnCompleteListener(task -> {

                    if (task.isSuccessful()) {

                        identidadValidada = false;

                        limpiarSesion();

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        mostrarCarga(false);

                        etNuevaContrasena.setText("");
                        etConfirmarContrasena.setText("");

                        mostrarResultadoExitoso();

                    } else {

                        if (isFinishing() || isDestroyed()) {

                            limpiarSesion();
                            return;
                        }

                        mostrarCarga(false);

                        Exception error = task.getException();

                        Log.e(
                                "MOVI_RECOVERY",
                                "Error al actualizar contraseña",
                                error
                        );

                        if (error instanceof
                                FirebaseAuthRecentLoginRequiredException) {

                            finalizarConError(
                                    "La sesión de verificación expiró. " +
                                            "Realiza nuevamente la recuperación.");

                        } else if (error instanceof
                                FirebaseAuthWeakPasswordException) {

                            etNuevaContrasena.setError(
                                    "La contraseña no cumple " +
                                            "los requisitos de seguridad.");

                        } else {

                            mostrarError(
                                    "No se pudo actualizar la contraseña. " +
                                            "Inténtalo nuevamente.");
                        }
                    }
                });
    }

    // ==================================================
    // CONTRASEÑA ACTUALIZADA
    // ==================================================

    private void mostrarResultadoExitoso() {

        new MoviDialog(this)
                .setTitle("Contraseña actualizada")
                .setMessage(
                        "Tu contraseña se actualizó correctamente.\n\n" +
                                "Ya puedes iniciar sesión utilizando " +
                                "tu nueva contraseña."
                )
                .setCancelable(false)
                .setPositiveButton(
                        "Iniciar sesión",
                        (dialog, which) -> regresarLogin()
                )
                .show();
    }

    // ==================================================
    // CANCELAR RECUPERACIÓN
    // ==================================================

    private void confirmarCancelacion() {

        if (procesando) {
            return;
        }

        new MoviDialog(this)
                .setTitle("Cancelar recuperación")
                .setMessage(
                        "¿Deseas cancelar el cambio de contraseña?")
                .setNegativeButton("Continuar", null)
                .setPositiveButton(
                        "Cancelar recuperación",
                        (dialog, which) -> regresarLogin()
                )
                .show();
    }

    // ==================================================
    // LIMPIAR SESIONES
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
    // REGRESAR AL LOGIN
    // ==================================================

    private void regresarLogin() {

        identidadValidada = false;

        limpiarSesion();

        Intent intent = new Intent(
                ResetPasswordActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    // ==================================================
    // CONTROL DEL ESTADO DE CARGA
    // ==================================================

    private void mostrarCarga(boolean cargando) {

        procesando = cargando;

        progress.setVisibility(
                cargando ? View.VISIBLE : View.GONE
        );

        btnActualizar.setEnabled(
                !cargando && identidadValidada
        );

        etNuevaContrasena.setEnabled(
                !cargando && identidadValidada
        );

        etConfirmarContrasena.setEnabled(
                !cargando && identidadValidada
        );

        visorNueva.setEnabled(!cargando && identidadValidada);
        visorConfirmar.setEnabled(!cargando && identidadValidada);
        tvCancelar.setEnabled(!cargando);

        btnActualizar.setText(
                cargando
                        ? "Procesando..."
                        : "Actualizar contraseña"
        );
    }

    // ==================================================
    // CONTROL DE ERRORES
    // ==================================================

    private void finalizarConError(String mensaje) {

        identidadValidada = false;

        limpiarSesion();

        if (isFinishing() || isDestroyed()) {
            return;
        }

        mostrarCarga(false);

        new MoviDialog(this)
                .setTitle("Recuperación no disponible")
                .setMessage(mensaje)
                .setCancelable(false)
                .setPositiveButton(
                        "Aceptar",
                        (dialog, which) -> regresarLogin()
                )
                .show();
    }

    private void mostrarError(String mensaje) {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        new MoviDialog(this)
                .setTitle("Error")
                .setMessage(mensaje)
                .setPositiveButton("Aceptar", null)
                .show();
    }

    private void configurarVisor(EditText campo, TextView visor, String nombre) {
        Typeface tipo = campo.getTypeface();
        campo.setTransformationMethod(PasswordTransformationMethod.getInstance());
        campo.setTypeface(tipo);
        visor.setOnClickListener(v -> {
            boolean oculta = campo.getTransformationMethod() instanceof PasswordTransformationMethod;
            int inicio = campo.getSelectionStart();
            int fin = campo.getSelectionEnd();
            campo.setTransformationMethod(oculta ? null : PasswordTransformationMethod.getInstance());
            campo.setTypeface(tipo);
            visor.setText(oculta ? "Ocultar" : "Mostrar");
            visor.setContentDescription((oculta ? "Ocultar " : "Mostrar ") + nombre);
            int n = campo.length();
            if (inicio >= 0 && fin >= 0) campo.setSelection(Math.min(inicio, n), Math.min(fin, n));
            else campo.setSelection(n);
        });
    }

    private void configurarAccionesTeclado() {
        etNuevaContrasena.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        etNuevaContrasena.setOnEditorActionListener((v, accion, evento) -> {
            if (accion != EditorInfo.IME_ACTION_NEXT) return false;
            etConfirmarContrasena.requestFocus();
            return true;
        });
        etConfirmarContrasena.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etConfirmarContrasena.setOnEditorActionListener((v, accion, evento) -> {
            if (accion != EditorInfo.IME_ACTION_DONE) return false;
            if (btnActualizar.isEnabled()) btnActualizar.performClick();
            else ocultarTeclado();
            return true;
        });
    }

    private void ocultarTeclado() {
        InputMethodManager teclado = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (teclado != null) teclado.hideSoftInputFromWindow(etNuevaContrasena.getWindowToken(), 0);
    }

    private void configurarTeclado(boolean primeraApertura) {
        scrollReset = findViewById(R.id.main);
        heroReset = findViewById(R.id.heroResetContainer);

        View.OnFocusChangeListener listener = (v, tieneFoco) -> {
            if (tieneFoco && tecladoVisible) programarAjusteFormulario();
        };
        etNuevaContrasena.setOnFocusChangeListener(listener);
        etConfirmarContrasena.setOnFocusChangeListener(listener);

        ViewCompat.setOnApplyWindowInsetsListener(scrollReset, (v, insets) -> {
            Insets espacio = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
            v.setPadding(espacio.left, espacio.top, espacio.right, espacio.bottom);

            boolean estabaVisible = tecladoVisible;
            tecladoVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            heroReset.setVisibility(tecladoVisible ? View.GONE : View.VISIBLE);

            if (tecladoVisible) {
                programarAjusteFormulario();
            } else if (estabaVisible) {
                OneShotPreDrawListener.add(scrollReset, () -> {
                    if (!tecladoVisible) scrollReset.scrollTo(0, 0);
                });
            }
            return insets;
        });

        if (primeraApertura) scrollReset.requestFocus();
        ViewCompat.requestApplyInsets(scrollReset);
    }

    private void programarAjusteFormulario() {
        OneShotPreDrawListener.add(scrollReset, this::ajustarFormularioVisible);
        scrollReset.invalidate();
    }

    private void ajustarFormularioVisible() {
        if (!tecladoVisible || isFinishing() || isDestroyed()) {
            return;
        }
        int altoDisponible = scrollReset.getHeight()
                - scrollReset.getPaddingTop() - scrollReset.getPaddingBottom();
        if (altoDisponible <= 0) return;

        View campoActivo = scrollReset.findFocus();
        if (!(campoActivo instanceof EditText)) return;
        Rect objetivo = rectanguloEnScroll(campoActivo);
        Rect ambos = rectanguloEnScroll(etNuevaContrasena);
        ambos.union(rectanguloEnScroll(etConfirmarContrasena));
        int margen = dp(12);
        if (ambos.height() + 2 * margen <= altoDisponible) objetivo.set(ambos);
        margen = Math.min(margen, Math.max(0, (altoDisponible - objetivo.height()) / 2));
        objetivo.top -= margen;
        objetivo.bottom += margen;

        int scrollY = scrollReset.getScrollY();
        int arriba = scrollY + scrollReset.getPaddingTop();
        int abajo = arriba + altoDisponible;
        if (objetivo.top < arriba) {
            scrollReset.scrollTo(0, objetivo.top - scrollReset.getPaddingTop());
        } else if (objetivo.bottom > abajo) {
            scrollReset.scrollTo(0, scrollY + objetivo.bottom - abajo);
        }
    }

    private Rect rectanguloEnScroll(View campo) {
        Rect rect = new Rect(0, 0, campo.getWidth(), campo.getHeight());
        scrollReset.offsetDescendantRectToMyCoords(campo, rect);
        return rect;
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    private void configurarAnimaciones() {
        View tarjeta = findViewById(R.id.cardResetContainer);
        tarjeta.startAnimation(AnimationUtils.loadAnimation(this, R.anim.login_form_enter));
        btnActualizar.setOnTouchListener((v, evento) -> {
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
