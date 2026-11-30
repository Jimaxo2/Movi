package com.example.activity1;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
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
    private Button btnEnviarCodigo;
    private ProgressBar progress;
    private TextView tvVolverLogin;

    private boolean procesando = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_recovery);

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

        // Eliminar cualquier sesión anterior
        limpiarSesion();

        // Vincular elementos de la interfaz
        etIdentificador = findViewById(
                R.id.etIdentificadorRecovery);

        btnEnviarCodigo = findViewById(
                R.id.btnEnviarCodigoRecovery);

        progress = findViewById(
                R.id.progressRecovery);

        tvVolverLogin = findViewById(
                R.id.tvVolverLoginRecovery);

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

        String identificador = etIdentificador
                .getText().toString().trim();

        if (identificador.isEmpty()) {

            etIdentificador.setError(
                    "Ingresa tu correo electrónico o teléfono");

            etIdentificador.requestFocus();
            return;
        }

        // Identificar si es correo electrónico
        if (Patterns.EMAIL_ADDRESS
                .matcher(identificador).matches()) {

            buscarPorCorreo(identificador);

            // Identificar si es número telefónico
        } else if (
                identificador.matches("\\+[1-9][0-9]{7,14}")) {

            buscarPorTelefono(identificador);

        } else {

            etIdentificador.setError(
                    "Ingresa un correo o teléfono válido");

            etIdentificador.requestFocus();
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

        return BuildConfig.DEBUG &&
                ("+16505553434".equals(telefono) ||
                        "+16505553435".equals(telefono) ||
                        "+16505553436".equals(telefono) ||
                        "+16505553437".equals(telefono) ||
                        "+16505553438".equals(telefono) ||
                        "+16505553439".equals(telefono));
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

        new AlertDialog.Builder(this)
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

        etIdentificador.setEnabled(!cargando);
        btnEnviarCodigo.setEnabled(!cargando);
        tvVolverLogin.setEnabled(!cargando);

        btnEnviarCodigo.setText(
                cargando
                        ? "Buscando cuenta..."
                        : "Enviar código"
        );
    }
}