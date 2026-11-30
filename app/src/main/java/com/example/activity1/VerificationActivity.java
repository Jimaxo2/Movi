package com.example.activity1;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.activity.OnBackPressedCallback;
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
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.concurrent.TimeUnit;

public class VerificationActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etCodigo;
    private Button btnVerificar;
    private ProgressBar progress;

    private TextView tvReenviar;
    private TextView tvCancelar;
    private TextView tvMensaje;

    private String correo;
    private String telefono;
    private String direccion;
    private String verificationId;
    private String uidRegistro;

    private PhoneAuthProvider.ForceResendingToken resendToken;

    private boolean procesando = false;
    private boolean telefonoVinculado = false;
    private boolean registroExterno = false;
    private boolean vinculando = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_verification);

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

        // Configuración exclusiva para pruebas
        if (BuildConfig.DEBUG) {
            auth.getFirebaseAuthSettings()
                    .setAppVerificationDisabledForTesting(true);
        }

        // Vincular elementos de la interfaz
        etCodigo = findViewById(R.id.etCodigoVerificacion);
        btnVerificar = findViewById(R.id.btnVerificarCodigo);
        progress = findViewById(R.id.progressVerificacion);

        tvMensaje = findViewById(R.id.tvMensajeVerificacion);
        tvReenviar = findViewById(R.id.tvReenviarCodigo);
        tvCancelar = findViewById(R.id.tvCancelarVerificacion);

        TextView tvTelefono = findViewById(
                R.id.tvTelefonoVerificacion);

        // Recuperar datos del registro
        correo = getIntent().getStringExtra("correo");
        telefono = getIntent().getStringExtra("telefono");
        direccion = getIntent().getStringExtra("direccion");

        // Identificar si es registro convencional o externo
        registroExterno = getIntent()
                .getBooleanExtra("registroExterno", false);

        FirebaseUser usuario = auth.getCurrentUser();

        // Validar que exista una sesión de registro
        if (usuario == null ||
                correo == null ||
                telefono == null ||
                direccion == null ||
                !correo.equalsIgnoreCase(usuario.getEmail())) {

            regresarLogin();
            return;
        }

        uidRegistro = usuario.getUid();

        tvTelefono.setText(telefono);

        btnVerificar.setEnabled(false);

        // Botón de verificación
        btnVerificar.setOnClickListener(v -> {

            if (telefonoVinculado) {
                guardarUsuario();
            } else {
                verificarCodigo();
            }
        });

        // Reenviar código
        tvReenviar.setOnClickListener(v -> {

            if (!procesando && !telefonoVinculado) {
                solicitarCodigo(true);
            }
        });

        // Cancelar registro
        tvCancelar.setOnClickListener(v -> cancelarRegistro());

        // Controlar botón de retroceso
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        cancelarRegistro();
                    }
                });

        // Comprobar si el teléfono ya fue vinculado
        if (telefono.equals(usuario.getPhoneNumber())) {

            telefonoVinculado = true;
            guardarUsuario();

        } else {

            solicitarCodigo(false);
        }
    }

    // ==================================================
    // VALIDAR NÚMEROS DE PRUEBA
    // ==================================================

    private boolean esTelefonoPrueba(String numero) {

        return "+16505553434".equals(numero) ||
                "+16505553435".equals(numero) ||
                "+16505553436".equals(numero) ||
                "+16505553437".equals(numero) ||
                "+16505553438".equals(numero) ||
                "+16505553439".equals(numero);
    }

    // ==================================================
    // SOLICITAR CÓDIGO DE VERIFICACIÓN
    // ==================================================

    private void solicitarCodigo(boolean reenviar) {

        // Solo permitir números ficticios
        if (!BuildConfig.DEBUG || !esTelefonoPrueba(telefono)) {

            mostrarCarga(false);

            tvMensaje.setText(
                    "Solo se permiten los números de prueba.");

            return;
        }

        mostrarCarga(true);

        verificationId = null;

        tvMensaje.setText(
                "Solicitando código de verificación...");

        PhoneAuthOptions.Builder options =
                PhoneAuthOptions.newBuilder(auth)
                        .setPhoneNumber(telefono)
                        .setTimeout(60L, TimeUnit.SECONDS)
                        .setActivity(this)
                        .setCallbacks(callbacks);

        // Reenviar código cuando sea necesario
        if (reenviar && resendToken != null) {
            options.setForceResendingToken(resendToken);
        }

        PhoneAuthProvider.verifyPhoneNumber(options.build());
    }

    // ==================================================
    // RESPUESTAS DE FIREBASE
    // ==================================================

    private final PhoneAuthProvider.OnVerificationStateChangedCallbacks
            callbacks = new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {

        @Override
        public void onVerificationCompleted(
                @NonNull PhoneAuthCredential credential) {

            vincularTelefono(credential);
        }

        @Override
        public void onVerificationFailed(
                @NonNull FirebaseException e) {

            if (vinculando || telefonoVinculado) {
                return;
            }

            mostrarCarga(false);

            tvMensaje.setText(
                    "No se pudo solicitar el código.");

            mostrarError("Error de Firebase", e);
        }

        @Override
        public void onCodeSent(
                @NonNull String id,
                @NonNull PhoneAuthProvider.ForceResendingToken token) {

            if (vinculando || telefonoVinculado) {
                return;
            }

            verificationId = id;
            resendToken = token;

            mostrarCarga(false);

            tvMensaje.setText(
                    "Ingresa el código de 6 dígitos de verificación.");
        }

        @Override
        public void onCodeAutoRetrievalTimeOut(
                @NonNull String id) {

            if (!vinculando && !telefonoVinculado) {
                verificationId = id;
                mostrarCarga(false);
            }
        }
    };

    // ==================================================
    // VERIFICAR CÓDIGO INGRESADO
    // ==================================================

    private void verificarCodigo() {

        if (procesando || vinculando) {
            return;
        }

        String codigo = etCodigo.getText()
                .toString().trim();

        // Validar longitud y formato
        if (!codigo.matches("[0-9]{6}")) {

            etCodigo.setError("Ingresa los 6 dígitos");
            etCodigo.requestFocus();
            return;
        }

        // Comprobar que Firebase solicitó el código
        if (verificationId == null) {

            Toast.makeText(
                    this,
                    "Primero solicita un código",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        // Generar credencial telefónica
        PhoneAuthCredential credential =
                PhoneAuthProvider.getCredential(
                        verificationId,
                        codigo
                );

        vincularTelefono(credential);
    }

    // ==================================================
    // VINCULAR TELÉFONO CON LA CUENTA
    // ==================================================

    private void vincularTelefono(
            PhoneAuthCredential credential) {

        if (vinculando || telefonoVinculado) {
            return;
        }

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null ||
                !uidRegistro.equals(usuario.getUid())) {

            regresarLogin();
            return;
        }

        vinculando = true;
        mostrarCarga(true);

        // Vincular el teléfono a la cuenta existente
        usuario.linkWithCredential(credential)
                .addOnCompleteListener(this, task -> {

                    vinculando = false;

                    if (task.isSuccessful()) {

                        telefonoVinculado = true;

                        guardarUsuario();

                    } else {

                        mostrarCarga(false);

                        mostrarError(
                                "Error de verificación",
                                task.getException()
                        );
                    }
                });
    }

    // ==================================================
    // PREPARAR GUARDADO DEL USUARIO
    // ==================================================

    private void guardarUsuario() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null ||
                !uidRegistro.equals(usuario.getUid()) ||
                !telefono.equals(usuario.getPhoneNumber()) ||
                usuario.getEmail() == null) {

            mostrarCarga(false);

            mostrarError(
                    "Error de registro",
                    new IllegalStateException(
                            "No se pudo comprobar la cuenta vinculada.")
            );

            return;
        }

        mostrarCarga(true);

        tvMensaje.setText("Guardando cuenta...");

        // Actualizar token para que Firestore reconozca
        // el teléfono recién vinculado
        usuario.getIdToken(true)
                .addOnCompleteListener(this, task -> {

                    if (task.isSuccessful()) {

                        guardarDocumentos(usuario);

                    } else {

                        mostrarCarga(false);

                        btnVerificar.setText("Reintentar guardar");

                        mostrarError(
                                "Error al actualizar sesión",
                                task.getException()
                        );
                    }
                });
    }

    // ==================================================
    // GUARDAR DOCUMENTOS EN FIRESTORE
    // ==================================================

    private void guardarDocumentos(FirebaseUser usuario) {

        String correoFirebase = usuario.getEmail();
        String telefonoFirebase = usuario.getPhoneNumber();

        // Documento principal del usuario
        HashMap<String, Object> datos = new HashMap<>();

        datos.put("uid", usuario.getUid());
        datos.put("correo", correoFirebase);
        datos.put("telefono", telefonoFirebase);
        datos.put("direccion", direccion);
        datos.put("rol", "regular");
        datos.put("verificado", true);
        datos.put("activo", true);
        datos.put("fechaRegistro", FieldValue.serverTimestamp());

        // Crear operación conjunta
        WriteBatch batch = db.batch();

        // Guardar perfil principal
        batch.set(
                db.collection("usuarios")
                        .document(usuario.getUid()),
                datos
        );

        // Crear índices únicamente para registros convencionales
        if (!registroExterno) {

            // Índice teléfono -> correo
            HashMap<String, Object> indiceTelefono =
                    new HashMap<>();

            indiceTelefono.put(
                    "correo",
                    correoFirebase
            );

            // Índice correo -> teléfono
            HashMap<String, Object> indiceCorreo =
                    new HashMap<>();

            indiceCorreo.put(
                    "telefono",
                    telefonoFirebase
            );

            batch.set(
                    db.collection("telefonos")
                            .document(telefonoFirebase),
                    indiceTelefono
            );

            batch.set(
                    db.collection("correos")
                            .document(correoFirebase),
                    indiceCorreo
            );
        }

        // Agregar automáticamente el índice de proveedores
        try {

            ProveedorUtils.agregarAlLote(batch, usuario);

        } catch (IllegalStateException e) {

            mostrarCarga(false);

            tvMensaje.setText(
                    "No se pudo generar el índice de proveedores."
            );

            btnVerificar.setText("Reintentar guardar");

            mostrarError("Error de proveedores", e);

            return;
        }

        // Ejecutar guardado
        batch.commit()
                .addOnSuccessListener(unused -> {

                    mostrarCarga(false);

                    Toast.makeText(
                            this,
                            "Cuenta registrada correctamente",
                            Toast.LENGTH_LONG
                    ).show();

                    regresarLogin();
                })
                .addOnFailureListener(e -> {

                    mostrarCarga(false);

                    tvMensaje.setText(
                            "No se pudo guardar el perfil.");

                    btnVerificar.setText("Reintentar guardar");

                    mostrarError("Error de Firestore", e);
                });
    }

    // ==================================================
    // CANCELAR REGISTRO
    // ==================================================

    private void cancelarRegistro() {

        if (procesando || vinculando) {
            return;
        }

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null ||
                !uidRegistro.equals(usuario.getUid())) {

            regresarLogin();
            return;
        }

        // No eliminar cuentas externas ni cuentas
        // que ya tengan un teléfono vinculado
        if (telefonoVinculado || registroExterno) {

            regresarLogin();
            return;
        }

        mostrarCarga(true);

        // Eliminar cuenta convencional incompleta
        usuario.delete()
                .addOnCompleteListener(task -> {

                    limpiarSesion();

                    if (!task.isSuccessful()) {

                        Toast.makeText(
                                this,
                                "No se pudo eliminar la cuenta pendiente",
                                Toast.LENGTH_LONG
                        ).show();
                    }

                    finish();
                });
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

        limpiarSesion();

        Intent intent = new Intent(
                VerificationActivity.this,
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
                        (verificationId != null || telefonoVinculado)
        );

        tvReenviar.setEnabled(
                !cargando && !telefonoVinculado
        );

        tvCancelar.setEnabled(!cargando);

        etCodigo.setEnabled(
                !cargando && !telefonoVinculado
        );
    }

    // ==================================================
    // MOSTRAR ERRORES
    // ==================================================

    private void mostrarError(String titulo, Exception e) {

        String mensaje = e != null
                ? e.getMessage()
                : "Error desconocido";

        android.util.Log.e(
                "MOVI_FIREBASE",
                titulo,
                e
        );

        new AlertDialog.Builder(this)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setPositiveButton("Aceptar", null)
                .show();
    }
}