package com.example.activity1;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.concurrent.TimeUnit;

public class RecoveryVerificationActivity
        extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etCodigo;
    private Button btnVerificar;
    private ProgressBar progress;

    private TextView tvMensaje;
    private TextView tvTelefono;
    private TextView tvReenviar;
    private TextView tvCancelar;

    private String correo;
    private String telefono;
    private String verificationId;

    private PhoneAuthProvider.ForceResendingToken resendToken;

    private boolean procesando = false;
    private boolean autenticando = false;
    private boolean finalizado = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_recovery_verification);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                });

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        limpiarSesion();

        // Vincular elementos
        etCodigo = findViewById(R.id.etCodigoRecovery);

        btnVerificar = findViewById(
                R.id.btnVerificarRecovery);

        progress = findViewById(
                R.id.progressRecoveryVerification);

        tvMensaje = findViewById(
                R.id.tvMensajeRecoveryVerification);

        tvTelefono = findViewById(
                R.id.tvTelefonoRecovery);

        tvReenviar = findViewById(
                R.id.tvReenviarRecovery);

        tvCancelar = findViewById(
                R.id.tvCancelarRecovery);

        // Recuperar información de la cuenta
        correo = getIntent().getStringExtra("correo");
        telefono = getIntent().getStringExtra("telefono");

        if (correo == null ||
                correo.isEmpty() ||
                !esTelefonoPrueba(telefono)) {

            cancelarRecuperacion();
            return;
        }

        // Configuración exclusiva para pruebas
        auth.getFirebaseAuthSettings()
                .setAppVerificationDisabledForTesting(true);

        // Mostrar únicamente los últimos cuatro dígitos
        tvTelefono.setText(
                "Número terminado en " +
                        telefono.substring(telefono.length() - 4)
        );

        btnVerificar.setEnabled(false);

        btnVerificar.setOnClickListener(
                v -> verificarCodigo());

        tvReenviar.setOnClickListener(v -> {

            if (!procesando && !autenticando && !finalizado) {
                solicitarCodigo(true);
            }
        });

        tvCancelar.setOnClickListener(
                v -> cancelarRecuperacion());

        // Controlar retroceso
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        cancelarRecuperacion();
                    }
                });

        // Solicitar código automáticamente
        solicitarCodigo(false);
    }

    // ==================================================
    // VALIDAR TELÉFONOS DE PRUEBA
    // ==================================================

    private boolean esTelefonoPrueba(String numero) {

        return BuildConfig.DEBUG &&
                ("+16505553434".equals(numero) ||
                        "+16505553435".equals(numero) ||
                        "+16505553436".equals(numero) ||
                        "+16505553437".equals(numero) ||
                        "+16505553438".equals(numero) ||
                        "+16505553439".equals(numero));
    }

    // ==================================================
    // SOLICITAR CÓDIGO DE VERIFICACIÓN
    // ==================================================

    private void solicitarCodigo(boolean reenviar) {

        if (finalizado || autenticando) {
            return;
        }

        if (!esTelefonoPrueba(telefono)) {

            mostrarError(
                    "Solo se permiten números de prueba.");

            return;
        }

        verificationId = null;

        mostrarCarga(true);

        tvMensaje.setText(
                "Solicitando código de verificación...");

        PhoneAuthOptions.Builder options =
                PhoneAuthOptions.newBuilder(auth)
                        .setPhoneNumber(telefono)
                        .setTimeout(60L, TimeUnit.SECONDS)
                        .setActivity(this)
                        .setCallbacks(callbacks);

        if (reenviar && resendToken != null) {

            options.setForceResendingToken(resendToken);
        }

        PhoneAuthProvider.verifyPhoneNumber(
                options.build());
    }

    // ==================================================
    // RESPUESTAS DE FIREBASE
    // ==================================================

    private final PhoneAuthProvider
            .OnVerificationStateChangedCallbacks callbacks =

            new PhoneAuthProvider
                    .OnVerificationStateChangedCallbacks() {

                @Override
                public void onVerificationCompleted(
                        @NonNull PhoneAuthCredential credential) {

                    autenticarTelefono(credential);
                }

                @Override
                public void onVerificationFailed(
                        @NonNull FirebaseException e) {

                    if (autenticando || finalizado) {
                        return;
                    }

                    mostrarCarga(false);

                    tvMensaje.setText(
                            "No se pudo solicitar el código.");

                    Log.e(
                            "MOVI_RECOVERY",
                            "Error al solicitar código",
                            e
                    );

                    mostrarError(e.getMessage());
                }

                @Override
                public void onCodeSent(
                        @NonNull String id,
                        @NonNull PhoneAuthProvider
                                .ForceResendingToken token) {

                    if (autenticando || finalizado) {
                        return;
                    }

                    verificationId = id;
                    resendToken = token;

                    mostrarCarga(false);

                    tvMensaje.setText(
                            "Ingresa el código de 6 dígitos.");
                }

                @Override
                public void onCodeAutoRetrievalTimeOut(
                        @NonNull String id) {

                    if (!autenticando && !finalizado) {

                        verificationId = id;

                        mostrarCarga(false);
                    }
                }
            };

    // ==================================================
    // VALIDAR CÓDIGO INGRESADO
    // ==================================================

    private void verificarCodigo() {

        if (procesando || autenticando || finalizado) {
            return;
        }

        String codigo = etCodigo.getText()
                .toString().trim();

        if (!codigo.matches("[0-9]{6}")) {

            etCodigo.setError(
                    "Ingresa los 6 dígitos");

            etCodigo.requestFocus();
            return;
        }

        if (verificationId == null) {

            mostrarError(
                    "Primero solicita un código.");

            return;
        }

        PhoneAuthCredential credential =
                PhoneAuthProvider.getCredential(
                        verificationId,
                        codigo
                );

        autenticarTelefono(credential);
    }

    // ==================================================
    // AUTENTICAR TEMPORALMENTE CON EL TELÉFONO
    // ==================================================

    private void autenticarTelefono(
            PhoneAuthCredential credential) {

        if (autenticando || finalizado) {
            return;
        }

        autenticando = true;

        mostrarCarga(true);

        tvMensaje.setText(
                "Verificando tu identidad...");

        auth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {

                    if (isFinishing() || isDestroyed()) {

                        auth.signOut();
                        return;
                    }

                    if (!task.isSuccessful()) {

                        autenticando = false;

                        limpiarSesion();

                        mostrarCarga(false);

                        tvMensaje.setText(
                                "No se pudo verificar el código.");

                        Log.e(
                                "MOVI_RECOVERY",
                                "Error de autenticación telefónica",
                                task.getException()
                        );

                        mostrarError(
                                "Código incorrecto o expirado. " +
                                        "Inténtalo nuevamente.");

                        return;
                    }

                    // La recuperación no debe crear cuentas
                    if (task.getResult() != null &&
                            task.getResult()
                                    .getAdditionalUserInfo() != null &&
                            task.getResult()
                                    .getAdditionalUserInfo()
                                    .isNewUser()) {

                        FirebaseUser usuarioNuevo =
                                auth.getCurrentUser();

                        if (usuarioNuevo != null) {

                            usuarioNuevo.delete()
                                    .addOnCompleteListener(
                                            deleteTask -> {

                                                if (!deleteTask.isSuccessful()) {

                                                    Log.e(
                                                            "MOVI_RECOVERY",
                                                            "No se pudo eliminar la cuenta nueva",
                                                            deleteTask.getException()
                                                    );
                                                }

                                                rechazarRecuperacion(
                                                        "La cuenta no está disponible.");
                                            });

                        } else {

                            rechazarRecuperacion(
                                    "La cuenta no está disponible.");
                        }

                        return;
                    }

                    comprobarCuenta();
                });
    }

    // ==================================================
    // COMPROBAR CUENTA AUTENTICADA
    // ==================================================

    private void comprobarCuenta() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null) {

            rechazarRecuperacion(
                    "No se pudo identificar la cuenta.");

            return;
        }

        // Comprobar correo
        if (usuario.getEmail() == null ||
                !correo.equalsIgnoreCase(
                        usuario.getEmail())) {

            rechazarRecuperacion(
                    "La cuenta no corresponde a los datos ingresados.");

            return;
        }

        // Comprobar teléfono
        if (!telefono.equals(
                usuario.getPhoneNumber())) {

            rechazarRecuperacion(
                    "El teléfono no corresponde a la cuenta.");

            return;
        }

        // Comprobar que tenga proveedor de contraseña
        boolean tieneContrasena = false;

        for (UserInfo proveedor : usuario.getProviderData()) {

            if ("password".equals(
                    proveedor.getProviderId())) {

                tieneContrasena = true;
                break;
            }
        }

        if (!tieneContrasena) {

            rechazarRecuperacion(
                    "Esta cuenta no tiene una contraseña. " +
                            "Utiliza Google o Facebook para iniciar sesión.");

            return;
        }

        comprobarPerfil(usuario);
    }

    // ==================================================
    // COMPROBAR PERFIL EN FIRESTORE
    // ==================================================

    private void comprobarPerfil(FirebaseUser usuario) {

        tvMensaje.setText(
                "Comprobando estado de la cuenta...");

        db.collection("usuarios")
                .document(usuario.getUid())
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    if (isFinishing() || isDestroyed()) {

                        auth.signOut();
                        return;
                    }

                    if (!documento.exists()) {

                        rechazarRecuperacion(
                                "No se encontró el perfil.");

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

                    if (!Boolean.TRUE.equals(activo) ||
                            !Boolean.TRUE.equals(verificado)) {

                        rechazarRecuperacion(
                                "La cuenta no está activa o verificada.");

                        return;
                    }

                    if (!usuario.getUid().equals(
                            documento.getString("uid")) ||
                            !telefono.equals(telefonoPerfil) ||
                            correoPerfil == null ||
                            !correo.equalsIgnoreCase(correoPerfil)) {

                        rechazarRecuperacion(
                                "Los datos de la cuenta no coinciden.");

                        return;
                    }

                    identidadVerificada(usuario);
                })
                .addOnFailureListener(e -> {

                    Log.e(
                            "MOVI_RECOVERY",
                            "Error al consultar perfil",
                            e
                    );

                    rechazarRecuperacion(
                            "No se pudo comprobar el perfil.");
                });
    }

    // ==================================================
    // IDENTIDAD VERIFICADA
    // ==================================================

    private void identidadVerificada(FirebaseUser usuario) {

        autenticando = false;
        finalizado = true;

        mostrarCarga(false);

        tvMensaje.setText(
                "Identidad verificada correctamente.");

        Intent intent = new Intent(
                RecoveryVerificationActivity.this,
                ResetPasswordActivity.class
        );

        intent.putExtra("uid", usuario.getUid());
        intent.putExtra("correo", correo);
        intent.putExtra("telefono", telefono);

        startActivity(intent);

        finish();
    }

    // ==================================================
    // RECHAZAR RECUPERACIÓN
    // ==================================================

    private void rechazarRecuperacion(String mensaje) {

        autenticando = false;
        finalizado = true;

        limpiarSesion();

        if (isFinishing() || isDestroyed()) {
            return;
        }

        mostrarCarga(false);

        new AlertDialog.Builder(this)
                .setTitle("Recuperación no disponible")
                .setMessage(mensaje)
                .setCancelable(false)
                .setPositiveButton("Aceptar", (dialog, which) -> {

                    regresarLogin();
                })
                .show();
    }

    // ==================================================
    // CANCELAR RECUPERACIÓN
    // ==================================================

    private void cancelarRecuperacion() {

        if (autenticando) {
            return;
        }

        finalizado = true;

        regresarLogin();
    }

    // ==================================================
    // LIMPIAR SESIÓN
    // ==================================================

    private void limpiarSesion() {

        auth.signOut();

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

        finalizado = true;

        limpiarSesion();

        Intent intent = new Intent(
                RecoveryVerificationActivity.this,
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

        btnVerificar.setEnabled(
                !cargando &&
                        !finalizado &&
                        verificationId != null
        );

        etCodigo.setEnabled(
                !cargando && !finalizado
        );

        tvReenviar.setEnabled(
                !cargando && !finalizado
        );

        tvCancelar.setEnabled(
                !autenticando && !finalizado
        );

        btnVerificar.setText(
                cargando
                        ? "Verificando..."
                        : "Verificar código"
        );
    }

    // ==================================================
    // MOSTRAR ERRORES
    // ==================================================

    private void mostrarError(String mensaje) {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Error de verificación")
                .setMessage(
                        mensaje != null
                                ? mensaje
                                : "Error desconocido."
                )
                .setPositiveButton("Aceptar", null)
                .show();
    }
}