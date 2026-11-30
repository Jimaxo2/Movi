package com.example.activity1;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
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

public class ExternalRegisterActivity extends AppCompatActivity {

    private FirebaseAuth auth;

    private EditText etTelefono;
    private EditText etDireccion;

    private Button btnCompletarRegistro;

    private TextView tvNombre;
    private TextView tvCorreo;
    private TextView tvCancelar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_external_register);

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

        auth = FirebaseAuth.getInstance();

        // Vincular elementos
        etTelefono = findViewById(R.id.etTelefonoExterno);
        etDireccion = findViewById(R.id.etDireccionExterno);

        btnCompletarRegistro = findViewById(
                R.id.btnCompletarRegistro);

        tvNombre = findViewById(R.id.tvNombreExterno);
        tvCorreo = findViewById(R.id.tvCorreoExterno);

        tvCancelar = findViewById(
                R.id.tvCancelarRegistroExterno);

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null || usuario.getEmail() == null) {
            cancelarRegistro();
            return;
        }

        // Mostrar datos obtenidos de Google o Facebook
        tvNombre.setText(
                usuario.getDisplayName() != null
                        ? usuario.getDisplayName()
                        : "Bienvenido"
        );

        tvCorreo.setText(usuario.getEmail());

        // Si ya tiene un teléfono vinculado
        if (usuario.getPhoneNumber() != null) {
            etTelefono.setText(usuario.getPhoneNumber());
            etTelefono.setEnabled(false);
        }

        btnCompletarRegistro.setOnClickListener(
                v -> continuarRegistro()
        );

        tvCancelar.setOnClickListener(
                v -> cancelarRegistro()
        );

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        cancelarRegistro();
                    }
                }
        );
    }

    private void continuarRegistro() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null || usuario.getEmail() == null) {
            cancelarRegistro();
            return;
        }

        String telefono = etTelefono.getText()
                .toString().trim();

        String direccion = etDireccion.getText()
                .toString().trim();

        // Validar teléfono
        if (!telefono.matches("\\+[1-9][0-9]{7,14}")) {

            etTelefono.setError(
                    "Ingresa el número con código de país");

            etTelefono.requestFocus();
            return;
        }

        // Permitir únicamente números de prueba
        if (!BuildConfig.DEBUG ||
                (!telefono.equals("+16505553434") &&
                        !telefono.equals("+16505553435") &&
                        !telefono.equals("+16505553436") &&
                        !telefono.equals("+16505553437") &&
                        !telefono.equals("+16505553438") &&
                        !telefono.equals("+16505553439") )) {

            etTelefono.setError(
                    "Utiliza un número de prueba de Firebase");

            return;
        }

        // Validar dirección
        if (direccion.isEmpty()) {

            etDireccion.setError("Ingresa tu dirección");
            etDireccion.requestFocus();
            return;
        }

        // Abrir verificación telefónica
        Intent intent = new Intent(
                ExternalRegisterActivity.this,
                VerificationActivity.class
        );

        intent.putExtra("correo", usuario.getEmail());
        intent.putExtra("telefono", telefono);
        intent.putExtra("direccion", direccion);
        intent.putExtra("registroExterno", true);

        startActivity(intent);
    }

    private void cancelarRegistro() {

        auth.signOut();

        Toast.makeText(
                this,
                "Registro cancelado",
                Toast.LENGTH_SHORT
        ).show();

        Intent intent = new Intent(
                this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}