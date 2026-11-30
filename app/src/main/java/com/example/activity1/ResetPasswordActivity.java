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

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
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

        btnActualizar.setEnabled(false);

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

        if (usuario == null ||
                uid == null ||
                correo == null ||
                telefono == null ||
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

        new AlertDialog.Builder(this)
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

        new AlertDialog.Builder(this)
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

        new AlertDialog.Builder(this)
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

        new AlertDialog.Builder(this)
                .setTitle("Error")
                .setMessage(mensaje)
                .setPositiveButton("Aceptar", null)
                .show();
    }
}