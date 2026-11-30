package com.example.activity1;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

public class MainActivity extends AppCompatActivity {

    private static final int SPLASH_DELAY_MS = 3000;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        new Handler(Looper.getMainLooper())
                .postDelayed(
                        this::comprobarSesion,
                        SPLASH_DELAY_MS
                );
    }

    private void comprobarSesion() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null) {

            abrirLogin();
            return;
        }

        // Comprobar que la sesión fue confirmada
        String uidConfirmado = getSharedPreferences(
                "movi_session",
                MODE_PRIVATE
        ).getString("uid_confirmado", null);

        if (!usuario.getUid().equals(uidConfirmado)) {

            abrirLogin();
            return;
        }

        usuario.reload()
                .addOnSuccessListener(unused -> {

                    FirebaseUser usuarioActual =
                            auth.getCurrentUser();

                    if (usuarioActual == null ||
                            usuarioActual.getPhoneNumber() == null ||
                            !usuarioActual.getUid().equals(uidConfirmado)) {

                        abrirLogin();
                        return;
                    }

                    comprobarPerfil(usuarioActual);
                })
                .addOnFailureListener(e -> abrirLogin());
    }

    private void comprobarPerfil(FirebaseUser usuario) {

        db.collection("usuarios")
                .document(usuario.getUid())
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    if (!documento.exists()) {

                        abrirLogin();
                        return;
                    }

                    Boolean activo =
                            documento.getBoolean("activo");

                    Boolean verificado =
                            documento.getBoolean("verificado");

                    String telefono =
                            documento.getString("telefono");

                    if (Boolean.TRUE.equals(activo) &&
                            Boolean.TRUE.equals(verificado) &&
                            usuario.getPhoneNumber().equals(telefono)) {

                        abrirMapa();

                    } else {

                        abrirLogin();
                    }
                })
                .addOnFailureListener(e -> abrirLogin());
    }

    private void abrirLogin() {

        auth.signOut();

        getSharedPreferences(
                "movi_session",
                MODE_PRIVATE
        ).edit()
                .remove("uid_confirmado")
                .commit();

        startActivity(new Intent(
                MainActivity.this,
                LoginActivity.class
        ));

        finish();
    }

    private void abrirMapa() {

        startActivity(new Intent(
                MainActivity.this,
                Map.class
        ));

        finish();
    }
}