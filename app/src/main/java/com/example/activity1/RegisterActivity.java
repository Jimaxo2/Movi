package com.example.activity1;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;

public class RegisterActivity extends AppCompatActivity {

    private EditText etCorreo;
    private EditText etTelefono;
    private EditText etDireccion;
    private EditText etContrasena;
    private EditText etConfirmarContrasena;

    private Button btnCrearCuenta;
    private TextView tvVolverLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_register);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {
                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());
                    v.setPadding(systemBars.left, systemBars.top,
                            systemBars.right, systemBars.bottom);
                    return insets;
                });

        // Vincular elementos de la interfaz
        etCorreo = findViewById(R.id.etCorreoRegistro);
        etTelefono = findViewById(R.id.etTelefonoRegistro);
        etDireccion = findViewById(R.id.etDireccionRegistro);
        etContrasena = findViewById(R.id.etContrasenaRegistro);
        etConfirmarContrasena = findViewById(R.id.etConfirmarContrasena);

        btnCrearCuenta = findViewById(R.id.btnCrearCuenta);
        tvVolverLogin = findViewById(R.id.tvVolverLogin);

        // Botón crear cuenta
        btnCrearCuenta.setOnClickListener(v -> validarRegistro());

        // Regresar al login
        tvVolverLogin.setOnClickListener(v -> finish());
    }

    private void validarRegistro() {

        String correo = etCorreo.getText().toString().trim();
        String telefono = etTelefono.getText().toString().trim();
        String direccion = etDireccion.getText().toString().trim();
        String contrasena = etContrasena.getText().toString();
        String confirmar = etConfirmarContrasena.getText().toString();

        // Validar correo electrónico
        if (correo.isEmpty()) {
            etCorreo.setError("Ingresa tu correo electrónico");
            etCorreo.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            etCorreo.setError("Ingresa un correo válido");
            etCorreo.requestFocus();
            return;
        }

        // Validar teléfono
        if (telefono.isEmpty()) {
            etTelefono.setError("Ingresa tu número de teléfono");
            etTelefono.requestFocus();
            return;
        }

        if (!telefono.matches("\\+[1-9][0-9]{7,14}")) {
            etTelefono.setError("Incluye el código de país. Ejemplo: +16505553434");
            etTelefono.requestFocus();
            return;
        }

        // Validar dirección
        if (direccion.isEmpty()) {
            etDireccion.setError("Ingresa tu dirección");
            etDireccion.requestFocus();
            return;
        }

        // Validar contraseña
        if (contrasena.length() < 6) {
            etContrasena.setError("Utiliza al menos 6 caracteres");
            etContrasena.requestFocus();
            return;
        }

        // Confirmar contraseña
        if (!contrasena.equals(confirmar)) {
            etConfirmarContrasena.setError("Las contraseñas no coinciden");
            etConfirmarContrasena.requestFocus();
            return;
        }

        // Abrir pantalla de verificación
        btnCrearCuenta.setEnabled(false);

        FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(correo, contrasena)
                .addOnCompleteListener(this, task -> {

                    btnCrearCuenta.setEnabled(true);

                    if (task.isSuccessful()) {

                        Intent intent = new Intent(
                                RegisterActivity.this,
                                VerificationActivity.class
                        );

                        intent.putExtra("correo", correo);
                        intent.putExtra("telefono", telefono);
                        intent.putExtra("direccion", direccion);

                        startActivity(intent);

                    } else {
                        String mensaje = task.getException() != null
                                ? task.getException().getMessage()
                                : "Error desconocido";

                        etCorreo.setError(mensaje);
                    }
                });
    }
}