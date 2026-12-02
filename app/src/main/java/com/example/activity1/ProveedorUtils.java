package com.example.activity1;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;

public final class ProveedorUtils {

    private static final String COLECCION = "proveedores";

    private ProveedorUtils() {
        // Evitar crear instancias de esta clase
    }

    // ==================================================
    // COMPROBAR SI EXISTE UN PROVEEDOR VINCULADO
    // ==================================================

    public static boolean tieneProveedor(
            FirebaseUser usuario,
            String proveedor
    ) {

        if (usuario == null || proveedor == null) {
            return false;
        }

        for (UserInfo informacion : usuario.getProviderData()) {

            if (proveedor.equals(informacion.getProviderId())) {

                return true;
            }
        }

        return false;
    }

    // ==================================================
    // VALIDAR LA SESION ACTUAL
    // ==================================================

    private static FirebaseUser comprobarUsuario(
            FirebaseUser usuario
    ) {

        FirebaseUser actual = FirebaseAuth
                .getInstance()
                .getCurrentUser();

        if (usuario == null ||
                actual == null ||
                !usuario.getUid().equals(actual.getUid())) {

            throw new IllegalStateException(
                    "No existe una sesión válida."
            );
        }

        if (actual.getEmail() == null ||
                actual.getEmail().trim().isEmpty()) {

            throw new IllegalStateException(
                    "La cuenta no tiene correo electrónico."
            );
        }

        if (actual.getPhoneNumber() == null ||
                actual.getPhoneNumber().isEmpty()) {

            throw new IllegalStateException(
                    "La cuenta no tiene teléfono vinculado."
            );
        }

        return actual;
    }

    // ==================================================
    // GENERAR LOS DATOS DEL INDICE
    // ==================================================

    public static HashMap<String, Object> generarDatos(
            FirebaseUser usuario
    ) {

        FirebaseUser actual = comprobarUsuario(usuario);

        HashMap<String, Object> datos = new HashMap<>();

        datos.put("uid", actual.getUid());

        datos.put(
                "google",
                tieneProveedor(actual, "google.com")
        );

        datos.put(
                "facebook",
                tieneProveedor(actual, "facebook.com")
        );

        datos.put(
                "password",
                tieneProveedor(actual, "password")
        );

        return datos;
    }

    // ==================================================
    // OBTENER REFERENCIA DEL DOCUMENTO
    // ==================================================

    private static DocumentReference obtenerDocumento(
            FirebaseUser usuario
    ) {

        FirebaseUser actual = comprobarUsuario(usuario);

        return FirebaseFirestore.getInstance()
                .collection(COLECCION)
                .document(actual.getEmail());
    }

    // ==================================================
    // AGREGAR INDICE AL LOTE DEL REGISTRO
    // ==================================================

    public static void agregarAlLote(
            WriteBatch batch,
            FirebaseUser usuario
    ) {

        FirebaseUser actual = comprobarUsuario(usuario);

        batch.set(
                obtenerDocumento(actual),
                generarDatos(actual)
        );
    }

    // ==================================================
    // CREAR O ACTUALIZAR INDICE DE UNA CUENTA EXISTENTE
    // ==================================================

    public static Task<Void> sincronizar(
            FirebaseUser usuario
    ) {

        final FirebaseUser actual;

        try {

            actual = comprobarUsuario(usuario);

        } catch (IllegalStateException e) {

            return Tasks.forException(e);
        }

        // Actualizar los datos del usuario en Authentication
        return actual.reload()
                .onSuccessTask(unused -> {

                    FirebaseUser actualizado =
                            comprobarUsuario(actual);

                    // Actualizar el token de autenticacion
                    return actualizado.getIdToken(true);
                })
                .onSuccessTask(token -> {

                    FirebaseUser actualizado =
                            comprobarUsuario(actual);

                    // Crear o actualizar el documento
                    return obtenerDocumento(actualizado)
                            .set(generarDatos(actualizado));
                });
    }
}