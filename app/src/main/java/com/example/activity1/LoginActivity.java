package com.example.activity1;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.FacebookAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import com.facebook.AccessToken;
import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;

import java.util.Arrays;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.ProgressBar;

public class LoginActivity extends AppCompatActivity {

    private ProgressBar progressLogin;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private CallbackManager callbackManager;

    // Credencial pendiente: solo en memoria durante la vinculacion.
    private AuthCredential credencialPendiente;
    private String correoPendiente;
    // Ruta preventiva: autenticar primero la cuenta de Facebook.
    private boolean vincularGoogleDesdeFacebook = false;
    private String uidOriginalConfirmado;

    private EditText etCorreo;
    private EditText etContrasena;

    private Button btnIniciarSesion;
    private Button btnGoogle;
    private Button btnFacebook;

    private TextView tvRegistrarse;
    private TextView tvRecuperarContrasena;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_login);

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

        // Inicializar Facebook
        callbackManager = CallbackManager.Factory.create();

        // Vincular elementos de la interfaz
        etCorreo = findViewById(R.id.etCorreo);
        etContrasena = findViewById(R.id.etContrasena);

        btnIniciarSesion = findViewById(R.id.btnIniciarSesion);
        btnGoogle = findViewById(R.id.btnGoogle);
        btnFacebook = findViewById(R.id.btnFacebook);

        tvRegistrarse = findViewById(R.id.tvRegistrarse);

        tvRecuperarContrasena = findViewById(
                R.id.tvRecuperarContrasena);

        progressLogin = findViewById(R.id.progressLogin);
        configurarAnimaciones();

        configurarFacebook();

        // Inicio convencional
        btnIniciarSesion.setOnClickListener(
                v -> iniciarSesion());

        // Registro convencional
        tvRegistrarse.setOnClickListener(v -> {

            limpiarSesion();

            startActivity(new Intent(
                    LoginActivity.this,
                    RegisterActivity.class
            ));
        });

        // Inicio con Google
        btnGoogle.setOnClickListener(
                v -> iniciarConGoogle());

        // Inicio con Facebook
        btnFacebook.setOnClickListener(
                v -> iniciarConFacebook());

        // Recuperación de contraseña
        tvRecuperarContrasena.setOnClickListener(v -> {

            limpiarSesion();

            Intent intent = new Intent(
                    LoginActivity.this,
                    RecoveryActivity.class
            );

            startActivity(intent);
        });
    }

    // ==================================================
    // INICIO DE SESIÓN CONVENCIONAL
    // ==================================================

    private void iniciarSesion() {

        String identificador = etCorreo.getText()
                .toString().trim();

        String contrasena = etContrasena.getText()
                .toString();

        if (identificador.isEmpty()) {

            etCorreo.setError(
                    "Ingresa tu correo electrónico o teléfono");

            etCorreo.requestFocus();
            return;
        }

        if (contrasena.isEmpty()) {

            etContrasena.setError(
                    "Ingresa tu contraseña");

            etContrasena.requestFocus();
            return;
        }

        limpiarSesion();

        if (Patterns.EMAIL_ADDRESS
                .matcher(identificador).matches()) {

            iniciarConCorreo(
                    identificador,
                    contrasena,
                    null
            );

        } else if (
                identificador.matches("\\+[1-9][0-9]{7,14}")) {

            iniciarConTelefono(
                    identificador,
                    contrasena
            );

        } else {

            etCorreo.setError(
                    "Ingresa un correo o teléfono válido");

            etCorreo.requestFocus();
        }
    }

    // ==================================================
    // INICIO CON TELÉFONO Y CONTRASEÑA
    // ==================================================

    private void iniciarConTelefono(
            String telefono,
            String contrasena) {

        mostrarCarga(true);

        db.collection("telefonos")
                .document(telefono)
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    if (!documento.exists()) {

                        rechazarAcceso(
                                "Teléfono o contraseña incorrectos.");

                        return;
                    }

                    String correo =
                            documento.getString("correo");

                    if (correo == null || correo.isEmpty()) {

                        rechazarAcceso(
                                "No se pudo identificar la cuenta.");

                        return;
                    }

                    iniciarConCorreo(
                            correo,
                            contrasena,
                            telefono
                    );
                })
                .addOnFailureListener(e -> {

                    Log.e(
                            "MOVI_FIREBASE",
                            "Error de búsqueda telefónica",
                            e
                    );

                    rechazarAcceso(
                            "No se pudo iniciar sesión con ese teléfono.");
                });
    }

    // ==================================================
    // INICIO CON CORREO Y CONTRASEÑA
    // ==================================================

    private void iniciarConCorreo(
            String correo,
            String contrasena,
            String telefonoIngresado) {

        mostrarCarga(true);

        auth.signInWithEmailAndPassword(
                        correo,
                        contrasena)
                .addOnCompleteListener(this, task -> {

                    if (task.isSuccessful()) {

                        comprobarCuenta(telefonoIngresado);

                    } else {

                        rechazarAcceso(
                                "Credenciales incorrectas.");
                    }
                });
    }

    // ==================================================
    // AUTENTICACIÓN CON GOOGLE
    // ==================================================

    private void iniciarConGoogle() {
        limpiarSesion();
        new AlertDialog.Builder(this)
                .setTitle("Continuar con Google")
                .setItems(new String[]{
                        "Iniciar sesión o registrarme con Google",
                        "Ya tengo cuenta con Facebook: vincular Google"
                }, (dialog, opcion) -> {
                    if (opcion == 0) {
                        solicitarGoogle();
                    } else {
                        ofrecerVinculacionPreventiva();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void ofrecerVinculacionPreventiva() {
        new AlertDialog.Builder(this)
                .setTitle("Vincular cuentas")
                .setMessage("Si ya tienes una cuenta de Movi con Facebook y el mismo " +
                        "correo, puedes vincular Google sin crear otra cuenta. " +
                        "Primero inicia sesión con Facebook y confirma tu teléfono.")
                .setPositiveButton("Vincular cuentas", (d, w) -> {
                    vincularGoogleDesdeFacebook = true;
                    solicitarFacebook();
                })
                .setNegativeButton("Cancelar", (d, w) ->
                        rechazarAcceso("Vinculación cancelada."))
                .show();
    }

    private void solicitarGoogle() {
        mostrarCarga(true);

        CredentialManager credentialManager =
                CredentialManager.create(this);

        GetSignInWithGoogleOption googleOption =
                new GetSignInWithGoogleOption.Builder(
                        getString(R.string.default_web_client_id)
                ).build();

        GetCredentialRequest request =
                new GetCredentialRequest.Builder()
                        .addCredentialOption(googleOption)
                        .build();

        credentialManager.getCredentialAsync(
                this,
                request,
                new CancellationSignal(),
                getMainExecutor(),

                new CredentialManagerCallback<
                        GetCredentialResponse,
                        GetCredentialException>() {

                    @Override
                    public void onResult(
                            GetCredentialResponse resultado) {

                        procesarCredencialGoogle(
                                resultado.getCredential()
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull GetCredentialException e) {

                        limpiarSesion();
                        mostrarCarga(false);

                        Log.e(
                                "MOVI_GOOGLE",
                                "Error al seleccionar cuenta",
                                e
                        );

                        new AlertDialog.Builder(LoginActivity.this)
                                .setTitle("Error de Google")
                                .setMessage(
                                        "Tipo: " +
                                                e.getClass().getSimpleName() +
                                                "\n\nMensaje: " +
                                                e.getMessage()
                                )
                                .setPositiveButton("Aceptar", null)
                                .show();
                    }
                }
        );
    }

    private void procesarCredencialGoogle(
            Credential credencial) {

        if (credencial instanceof CustomCredential &&
                GoogleIdTokenCredential
                        .TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        .equals(credencial.getType())) {

            try {

                GoogleIdTokenCredential googleCredential =
                        GoogleIdTokenCredential.createFrom(
                                credencial.getData()
                        );

                if (credencialPendiente != null &&
                        !correoPendiente.equalsIgnoreCase(googleCredential.getId())) {
                    rechazarAcceso("Selecciona la cuenta de Google con el correo original.");
                    return;
                }
                if (vincularGoogleDesdeFacebook) {
                    FirebaseUser original = auth.getCurrentUser();
                    if (original == null || uidOriginalConfirmado == null ||
                            !uidOriginalConfirmado.equals(original.getUid()) ||
                            original.getEmail() == null ||
                            !original.getEmail().equalsIgnoreCase(googleCredential.getId())) {
                        rechazarAcceso("Selecciona Google con el mismo correo de tu cuenta de Facebook.");
                        return;
                    }
                    correoPendiente = original.getEmail();
                    credencialPendiente = GoogleAuthProvider.getCredential(
                            googleCredential.getIdToken(), null);
                    vincularProveedor(original);
                    return;
                }
                autenticarGoogleFirebase(googleCredential.getIdToken());

            } catch (Exception e) {

                rechazarAcceso(
                        "Error al procesar la cuenta de Google.");
            }

        } else {

            rechazarAcceso(
                    "Credencial de Google no válida.");
        }
    }

    private void autenticarGoogleFirebase(String idToken) {

        AuthCredential credencial =
                GoogleAuthProvider.getCredential(
                        idToken,
                        null
                );

        auth.signInWithCredential(credencial)
                .addOnCompleteListener(this, task -> {

                    if (task.isSuccessful()) {

                        comprobarCuentaExterna();

                    } else {
                        if (!manejarColision(task.getException(), credencial)) {
                            mostrarErrorProveedor("Error de Google", task.getException());
                        }
                    }
                });
    }

    // ==================================================
    // CONFIGURAR FACEBOOK
    // ==================================================

    private void configurarFacebook() {

        LoginManager.getInstance().registerCallback(
                callbackManager,

                new FacebookCallback<LoginResult>() {

                    @Override
                    public void onSuccess(
                            LoginResult loginResult) {

                        autenticarFacebookFirebase(
                                loginResult.getAccessToken()
                        );
                    }

                    @Override
                    public void onCancel() {

                        rechazarAcceso(
                                "Inicio con Facebook cancelado.");
                    }

                    @Override
                    public void onError(
                            @NonNull FacebookException error) {

                        mostrarErrorProveedor(
                                "Error de Facebook",
                                error
                        );
                    }
                }
        );
    }

    // ==================================================
    // INICIAR SESIÓN CON FACEBOOK
    // ==================================================

    private void iniciarConFacebook() {
        limpiarSesion();
        solicitarFacebook();
    }

    private void solicitarFacebook() {
        mostrarCarga(true);

        try {

            LoginManager.getInstance()
                    .logInWithReadPermissions(
                            this,
                            Arrays.asList(
                                    "email",
                                    "public_profile"
                            )
                    );

        } catch (Exception e) {

            mostrarErrorProveedor(
                    "Error de Facebook",
                    e
            );
        }
    }

    // ==================================================
    // RECIBIR RESULTADO DE FACEBOOK
    // ==================================================

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (callbackManager != null) {

            callbackManager.onActivityResult(
                    requestCode,
                    resultCode,
                    data
            );
        }
    }

    // ==================================================
    // AUTENTICAR FACEBOOK EN FIREBASE
    // ==================================================

    private void autenticarFacebookFirebase(
            AccessToken token) {

        if (token == null || token.isExpired()) {

            rechazarAcceso(
                    "No se obtuvo una credencial válida de Facebook.");

            return;
        }

        AuthCredential credencial =
                FacebookAuthProvider.getCredential(
                        token.getToken()
                );

        auth.signInWithCredential(credencial)
                .addOnCompleteListener(this, task -> {

                    if (task.isSuccessful()) {

                        Log.d(
                                "MOVI_FACEBOOK",
                                "Autenticación correcta"
                        );

                        comprobarCuentaExterna();

                    } else {

                        if (!manejarColision(task.getException(), credencial)) {
                            mostrarErrorProveedor("Error de Facebook en Firebase", task.getException());
                        }
                    }
                });
    }

    // ==================================================
    // VINCULACION DE PROVEEDORES
    // ==================================================

    private boolean manejarColision(Exception error, AuthCredential credencial) {
        if (!(error instanceof FirebaseAuthUserCollisionException) ||
                credencialPendiente != null || vincularGoogleDesdeFacebook) {
            return false;
        }
        FirebaseAuthUserCollisionException colision =
                (FirebaseAuthUserCollisionException) error;
        if (!"ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL".equals(colision.getErrorCode())) {
            return false;
        }
        String proveedor = credencial.getProvider();
        if (!"facebook.com".equals(proveedor) && !"google.com".equals(proveedor)) {
            return false;
        }
        String correo = colision.getEmail();
        if (correo == null || correo.trim().isEmpty()) {
            rechazarAcceso("Ya existe una cuenta con ese correo. " +
                    "Inicia sesión con tu método original. No se pudo identificar el correo para vincular.");
            return true;
        }
        auth.signOut();
        AuthCredential actualizada = colision.getUpdatedCredential();
        credencialPendiente = actualizada != null && proveedor.equals(actualizada.getProvider())
                ? actualizada : credencial;
        correoPendiente = correo;
        mostrarCarga(true);

        boolean originalGoogle = "facebook.com".equals(proveedor);
        String nombreOriginal = originalGoogle ? "Google" : "Facebook";
        new AlertDialog.Builder(this)
                .setTitle("Ya tienes una cuenta")
                .setMessage("Ya existe una cuenta de Movi asociada a este correo. " +
                        "¿Deseas vincular Google y Facebook para iniciar sesión con ambos métodos? " +
                        "Para confirmar, inicia sesión con " + nombreOriginal +
                        " y verifica tu número de teléfono. Si tu cuenta original usa contraseña, " +
                        "cancela e inicia sesión de forma convencional.")
                .setCancelable(false)
                .setPositiveButton("Vincular cuentas", (dialog, which) -> {
                    if (originalGoogle) solicitarGoogle();
                    else solicitarFacebook();
                })
                .setNegativeButton("Cancelar", (dialog, which) ->
                        rechazarAcceso("Vinculación cancelada."))
                .show();
        return true;
    }

    private boolean tieneProveedor(FirebaseUser usuario, String proveedor) {
        for (com.google.firebase.auth.UserInfo dato : usuario.getProviderData()) {
            if (proveedor.equals(dato.getProviderId())) return true;
        }
        return false;
    }

    private void vincularProveedor(FirebaseUser usuario) {
        FirebaseUser actual = auth.getCurrentUser();
        AuthCredential pendiente = credencialPendiente;
        if (actual == null || pendiente == null || correoPendiente == null ||
                !actual.getUid().equals(usuario.getUid()) ||
                !correoPendiente.equalsIgnoreCase(actual.getEmail())) {
            rechazarAcceso("No se pudo comprobar la cuenta original.");
            return;
        }
        String uidOriginal = actual.getUid();
        String proveedorNuevo = pendiente.getProvider();
        String proveedorOriginal = "google.com".equals(proveedorNuevo)
                ? "facebook.com" : "google.com";
        if (!tieneProveedor(actual, proveedorOriginal)) {
            rechazarAcceso("No se pudo verificar el proveedor original.");
            return;
        }
        if (tieneProveedor(actual, proveedorNuevo)) {
            // No vincular otra identidad a un proveedor ya asociado.
            rechazarAcceso("Este proveedor ya está vinculado. Inicia sesión normalmente.");
            return;
        }
        mostrarCarga(true);
        actual.linkWithCredential(pendiente)
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful()) {
                        mostrarErrorProveedor("Error al vincular proveedores", task.getException());
                        return;
                    }
                    FirebaseUser vinculado = auth.getCurrentUser();
                    if (vinculado == null || !uidOriginal.equals(vinculado.getUid()) ||
                            !tieneProveedor(vinculado, proveedorOriginal) ||
                            !tieneProveedor(vinculado, proveedorNuevo)) {
                        rechazarAcceso("No se pudo comprobar la cuenta vinculada.");
                        return;
                    }
                    credencialPendiente = null;
                    correoPendiente = null;
                    vincularGoogleDesdeFacebook = false;
                    uidOriginalConfirmado = null;
                    Toast.makeText(this, "Proveedores vinculados correctamente", Toast.LENGTH_LONG).show();
                    abrirMapa();
                });
    }

    // ==================================================
    // COMPROBAR CUENTA EXTERNA
    // ==================================================

    private void comprobarCuentaExterna() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null) {

            rechazarAcceso(
                    "No se pudo obtener la cuenta.");

            return;
        }

        if (usuario.getEmail() == null ||
                usuario.getEmail().isEmpty()) {

            rechazarAcceso(
                    "La cuenta debe proporcionar un correo electrónico.");

            return;
        }

        if (credencialPendiente != null &&
                !correoPendiente.equalsIgnoreCase(usuario.getEmail())) {
            rechazarAcceso("Selecciona la cuenta original con el mismo correo.");
            return;
        }

        if (credencialPendiente != null) {
            String original = "facebook.com".equals(credencialPendiente.getProvider())
                    ? "google.com" : "facebook.com";
            if (!tieneProveedor(usuario, original)) {
                rechazarAcceso("Debes autenticarte con el proveedor original.");
                return;
            }
        }
        if (vincularGoogleDesdeFacebook && !tieneProveedor(usuario, "facebook.com")) {
            rechazarAcceso("Debes iniciar sesión con Facebook primero.");
            return;
        }

        db.collection("usuarios")
                .document(usuario.getUid())
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    // Usuario nuevo o registro incompleto
                    if (!documento.exists()) {
                        if (credencialPendiente != null || vincularGoogleDesdeFacebook) {
                            rechazarAcceso("Completa primero el registro con el proveedor original.");
                            return;
                        }

                        mostrarCarga(false);

                        Intent intent = new Intent(
                                LoginActivity.this,
                                ExternalRegisterActivity.class
                        );

                        startActivity(intent);

                        finish();

                        return;
                    }

                    // Usuario previamente registrado
                    Boolean activo =
                            documento.getBoolean("activo");

                    Boolean verificado =
                            documento.getBoolean("verificado");

                    String telefono =
                            documento.getString("telefono");

                    if (!Boolean.TRUE.equals(activo) ||
                            !Boolean.TRUE.equals(verificado)) {

                        rechazarAcceso(
                                "La cuenta no está activa o verificada.");

                        return;
                    }

                    if (telefono == null ||
                            !telefono.equals(
                                    usuario.getPhoneNumber())) {

                        rechazarAcceso(
                                "El teléfono asociado no es válido.");

                        return;
                    }

                    mostrarConfirmacionTelefono(telefono);
                })
                .addOnFailureListener(e -> {

                    rechazarAcceso(
                            "No se pudo consultar el perfil.");
                });
    }

    // ==================================================
    // CONFIRMACIÓN TELEFÓNICA DE CUENTAS EXTERNAS
    // ==================================================

    private void mostrarConfirmacionTelefono(
            String telefonoRegistrado) {

        EditText campoTelefono = new EditText(this);

        campoTelefono.setHint("Número de teléfono");

        campoTelefono.setInputType(
                android.text.InputType.TYPE_CLASS_PHONE);

        campoTelefono.setSingleLine(true);

        LinearLayout contenedor =
                new LinearLayout(this);

        contenedor.setOrientation(
                LinearLayout.VERTICAL);

        int margen = (int) (
                24 * getResources()
                        .getDisplayMetrics().density
        );

        contenedor.setPadding(
                margen,
                0,
                margen,
                0
        );

        contenedor.addView(campoTelefono);

        AlertDialog dialogo = new AlertDialog.Builder(this)
                .setTitle("Confirma tu identidad")
                .setMessage(
                        "Ingresa el teléfono asociado a tu cuenta de Movi.")
                .setView(contenedor)
                .setCancelable(false)
                .setNegativeButton(
                        "Cancelar",
                        (dialog, which) -> {

                            rechazarAcceso(
                                    "Inicio de sesión cancelado.");
                        }
                )
                .setPositiveButton("Confirmar", null)
                .create();

        dialogo.show();

        dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {

                    String telefonoIngresado =
                            campoTelefono.getText()
                                    .toString().trim();

                    if (!telefonoRegistrado.equals(
                            telefonoIngresado)) {

                        campoTelefono.setError(
                                "El teléfono no coincide");

                        return;
                    }

                    dialogo.dismiss();

                    comprobarCuenta(telefonoIngresado);
                });
    }

    // ==================================================
    // COMPROBAR ESTADO DE LA CUENTA
    // ==================================================

    private void comprobarCuenta(String telefonoIngresado) {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null) {

            rechazarAcceso(
                    "No se pudo obtener la cuenta.");

            return;
        }

        String telefonoFirebase =
                usuario.getPhoneNumber();

        if (telefonoFirebase == null ||
                telefonoFirebase.isEmpty()) {

            rechazarAcceso(
                    "Tu cuenta no tiene un teléfono verificado.");

            return;
        }

        if (telefonoIngresado != null &&
                !telefonoIngresado.equals(telefonoFirebase)) {

            rechazarAcceso(
                    "El teléfono no corresponde a la cuenta.");

            return;
        }

        db.collection("usuarios")
                .document(usuario.getUid())
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    if (!documento.exists()) {

                        rechazarAcceso(
                                "No se encontró el perfil.");

                        return;
                    }

                    Boolean activo =
                            documento.getBoolean("activo");

                    Boolean verificado =
                            documento.getBoolean("verificado");

                    String telefono =
                            documento.getString("telefono");

                    if (!Boolean.TRUE.equals(activo)) {

                        rechazarAcceso(
                                "Tu cuenta no está activa.");

                        return;
                    }

                    if (!Boolean.TRUE.equals(verificado)) {

                        rechazarAcceso(
                                "Tu cuenta no está verificada.");

                        return;
                    }

                    if (!telefonoFirebase.equals(telefono)) {

                        rechazarAcceso(
                                "El teléfono de la cuenta no coincide.");

                        return;
                    }

                    if (credencialPendiente != null) {
                        vincularProveedor(usuario);
                    } else if (vincularGoogleDesdeFacebook) {
                        FirebaseUser actual = auth.getCurrentUser();
                        if (actual == null || !usuario.getUid().equals(actual.getUid()) ||
                                !tieneProveedor(actual, "facebook.com")) {
                            rechazarAcceso("No se pudo verificar la cuenta original.");
                            return;
                        }
                        if (tieneProveedor(actual, "google.com")) {
                            vincularGoogleDesdeFacebook = false;
                            Toast.makeText(this, "Google ya está vinculado", Toast.LENGTH_SHORT).show();
                            abrirMapa();
                            return;
                        }
                        uidOriginalConfirmado = actual.getUid();
                        solicitarGoogle();
                    } else {
                        abrirMapa();
                    }
                })
                .addOnFailureListener(e -> {

                    rechazarAcceso(
                            "No se pudo comprobar el estado de la cuenta.");
                });
    }

    // ==================================================
    // NAVEGACIÓN AL MAPA
    // ==================================================

    // ==================================================
// SINCRONIZAR PROVEEDORES ANTES DE ABRIR EL MAPA
// ==================================================

    private void abrirMapa() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null) {

            rechazarAcceso(
                    "No existe una sesión válida."
            );

            return;
        }

        String uidEsperado = usuario.getUid();

        mostrarCarga(true);

        ProveedorUtils.sincronizar(usuario)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()) {

                        mostrarErrorProveedor(
                                "No se pudieron sincronizar los proveedores",
                                task.getException()
                        );

                        return;
                    }

                    FirebaseUser actual = auth.getCurrentUser();

                    if (actual == null ||
                            !uidEsperado.equals(actual.getUid())) {

                        rechazarAcceso(
                                "La sesión ya no es válida."
                        );

                        return;
                    }

                    Log.d(
                            "MOVI_PROVEEDORES",
                            "Índice sincronizado correctamente"
                    );

                    abrirMapaConSesion();
                });
    }

    private void abrirMapaConSesion() {

        FirebaseUser usuario = auth.getCurrentUser();

        if (usuario == null) {

            rechazarAcceso(
                    "No existe una sesión válida.");

            return;
        }

        boolean guardado = getSharedPreferences(
                "movi_session",
                MODE_PRIVATE
        ).edit()
                .putString(
                        "uid_confirmado",
                        usuario.getUid()
                )
                .commit();

        if (!guardado) {

            rechazarAcceso(
                    "No se pudo guardar la sesión.");

            return;
        }

        mostrarCarga(false);

        Toast.makeText(
                this,
                "Inicio de sesión correcto",
                Toast.LENGTH_SHORT
        ).show();

        Intent intent = new Intent(
                LoginActivity.this,
                Map.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    // ==================================================
    // LIMPIAR SESIONES
    // ==================================================

    private void limpiarSesion() {

        credencialPendiente = null;
        correoPendiente = null;
        vincularGoogleDesdeFacebook = false;
        uidOriginalConfirmado = null;
        auth.signOut();

        // Cerrar sesión del SDK de Facebook
        LoginManager.getInstance().logOut();

        // Eliminar confirmación de Movi
        getSharedPreferences(
                "movi_session",
                MODE_PRIVATE
        ).edit()
                .remove("uid_confirmado")
                .commit();
    }

    // ==================================================
    // CONTROL DE ERRORES
    // ==================================================

    private void rechazarAcceso(String mensaje) {

        limpiarSesion();

        mostrarCarga(false);

        Toast.makeText(
                this,
                mensaje,
                Toast.LENGTH_LONG
        ).show();
    }

    private void mostrarErrorProveedor(
            String titulo,
            Exception error) {

        limpiarSesion();

        mostrarCarga(false);

        String mensaje = error != null
                ? error.getMessage()
                : "Error desconocido";

        Log.e(
                "MOVI_AUTH",
                titulo,
                error
        );

        new AlertDialog.Builder(this)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setPositiveButton("Aceptar", null)
                .show();
    }

    // ==================================================
    // CONTROL DE LA INTERFAZ
    // ==================================================

    private void configurarAnimaciones() {
        // Mantener el logo y el encabezado estáticos.
        View tarjeta = findViewById(R.id.cardLoginContainer);
        tarjeta.startAnimation(AnimationUtils.loadAnimation(
                this, R.anim.login_form_enter));
        btnGoogle.startAnimation(AnimationUtils.loadAnimation(
                this, R.anim.login_social_left_enter));
        btnFacebook.startAnimation(AnimationUtils.loadAnimation(
                this, R.anim.login_social_right_enter));

        aplicarMicrointeraccion(btnIniciarSesion);
        aplicarMicrointeraccion(btnGoogle);
        aplicarMicrointeraccion(btnFacebook);
    }

    private void aplicarMicrointeraccion(View view) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.97f).scaleY(0.97f)
                            .setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(120).start();
                    break;
            }
            return false;
        });
    }

    private void mostrarCarga(boolean cargando) {

        btnIniciarSesion.setEnabled(!cargando);
        btnGoogle.setEnabled(!cargando);
        btnFacebook.setEnabled(!cargando);

        etCorreo.setEnabled(!cargando);
        etContrasena.setEnabled(!cargando);

        tvRegistrarse.setEnabled(!cargando);
        tvRecuperarContrasena.setEnabled(!cargando);

        if (progressLogin != null) {
            progressLogin.setVisibility(cargando ? View.VISIBLE : View.GONE);
        }

        btnIniciarSesion.setText(cargando ? "Cargando..." : "Iniciar sesión");
        btnIniciarSesion.animate().alpha(cargando ? 0.88f : 1f)
                .scaleX(1f).scaleY(1f).setDuration(150).start();
    }
}