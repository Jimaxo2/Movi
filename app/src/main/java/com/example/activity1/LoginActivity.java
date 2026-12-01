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
import com.facebook.GraphRequest;
import androidx.core.content.ContextCompat;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;

import java.util.Arrays;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.ProgressBar;
import android.graphics.Rect;
import android.text.method.PasswordTransformationMethod;
import android.text.method.HideReturnsTransformationMethod;
import android.view.inputmethod.EditorInfo;
import androidx.core.view.OneShotPreDrawListener;
import android.view.WindowManager;
import android.widget.ScrollView;

public class LoginActivity extends AppCompatActivity {

    private ProgressBar progressLogin;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private CallbackManager callbackManager;

    // Credencial pendiente: solo en memoria durante la vinculacion.
    private AuthCredential credencialPendiente;
    private String correoPendiente;
    // UID esperado segun el indice; nunca sustituye la autenticacion.
    private String uidCuentaEsperada;

    private EditText etCorreo;
    private CampoTelefono campoIdentificador;
    private EditText etContrasena;
    private TextView tvTogglePassword;
    private boolean passwordVisible = false;
    private ScrollView scrollLogin;
    private View heroLogin;
    private boolean tecladoVisible = false;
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
        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        // Iconos oscuros sobre las barras claras
        WindowCompat.getInsetsController(
                getWindow(),
                getWindow().getDecorView()
        ).setAppearanceLightStatusBars(true);

        WindowCompat.getInsetsController(
                getWindow(),
                getWindow().getDecorView()
        ).setAppearanceLightNavigationBars(true);

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Inicializar Facebook
        callbackManager = CallbackManager.Factory.create();

        // Vincular elementos de la interfaz
        etCorreo = findViewById(R.id.etCorreo);
        campoIdentificador =
                CampoTelefono.instalar(etCorreo, true);
        etContrasena = findViewById(R.id.etContrasena);
        tvTogglePassword = findViewById(R.id.tvTogglePassword);


        btnIniciarSesion = findViewById(R.id.btnIniciarSesion);
        btnGoogle = findViewById(R.id.btnGoogle);
        btnFacebook = findViewById(R.id.btnFacebook);

        tvRegistrarse = findViewById(R.id.tvRegistrarse);

        tvRecuperarContrasena = findViewById(
                R.id.tvRecuperarContrasena);

        progressLogin = findViewById(R.id.progressLogin);

        configurarToggleContrasena();
        configurarTecladoLogin(savedInstanceState == null);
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

        if (!campoIdentificador.validarEntrada()) {
            return;
        }
        String identificador =
                campoIdentificador.obtenerValor();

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
        solicitarGoogle();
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
                ContextCompat.getMainExecutor(this),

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

                        new MoviDialog(LoginActivity.this)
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

    private void procesarCredencialGoogle(Credential credencial) {
        if (!(credencial instanceof CustomCredential) ||
                !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        .equals(credencial.getType())) {
            rechazarAcceso("Credencial de Google no válida.");
            return;
        }

        try {
            GoogleIdTokenCredential cuenta = GoogleIdTokenCredential
                    .createFrom(credencial.getData());
            recibirCredencialExterna(cuenta.getId(),
                    GoogleAuthProvider.getCredential(cuenta.getIdToken(), null));
        } catch (Exception e) {
            mostrarErrorProveedor("Error al procesar Google", e);
        }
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

    private void autenticarFacebookFirebase(AccessToken token) {
        if (token == null || token.isExpired()) {
            rechazarAcceso("No se obtuvo una credencial válida de Facebook.");
            return;
        }

        // Obtener el correo autorizado ANTES de autenticar en Firebase.
        GraphRequest solicitud = GraphRequest.newMeRequest(token, (objeto, respuesta) -> {
            if (isFinishing() || isDestroyed()) return;
            if (respuesta.getError() != null || objeto == null) {
                rechazarAcceso("No se pudo consultar la cuenta de Facebook. Intenta de nuevo.");
                return;
            }
            String correo = objeto.optString("email", "");
            if (correo.isEmpty()) {
                rechazarAcceso("Facebook no proporcionó un correo. Autoriza el permiso de correo o usa otro método.");
                return;
            }
            recibirCredencialExterna(correo,
                    FacebookAuthProvider.getCredential(token.getToken()));
        });
        Bundle parametros = new Bundle();
        parametros.putString("fields", "email");
        solicitud.setParameters(parametros);
        solicitud.executeAsync();
    }

    // ==================================================
    // DECISION ANTES DE AUTENTICAR EN FIREBASE
    // ==================================================

    private void recibirCredencialExterna(String correo, AuthCredential credencial) {
        if (correo == null || correo.isEmpty() || correo.contains("/") ||
                !Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            rechazarAcceso("El proveedor no proporcionó un correo válido.");
            return;
        }
        String proveedor = credencial.getProvider();
        if (!"google.com".equals(proveedor) && !"facebook.com".equals(proveedor)) {
            rechazarAcceso("Proveedor no compatible.");
            return;
        }

        // En la segunda seleccion solo se admite el proveedor original.
        if (credencialPendiente != null) {
            String original = "google.com".equals(credencialPendiente.getProvider())
                    ? "facebook.com" : "google.com";
            if (correoPendiente == null || !correoPendiente.equalsIgnoreCase(correo) ||
                    !original.equals(proveedor) || uidCuentaEsperada == null) {
                rechazarAcceso("Selecciona la cuenta original con el mismo correo para vincular.");
                return;
            }
            autenticarExterno(correo, credencial);
            return;
        }

        // Source.SERVER: un error de red nunca se interpreta como cuenta nueva.
        db.collection("proveedores").document(correo).get(Source.SERVER)
                .addOnCompleteListener(this, tarea -> {
                    if (!tarea.isSuccessful()) {
                        mostrarErrorProveedor("No se pudo consultar el índice de proveedores",
                                tarea.getException());
                        return;
                    }
                    com.google.firebase.firestore.DocumentSnapshot doc = tarea.getResult();
                    if (doc == null) {
                        rechazarAcceso("No se obtuvo respuesta de Firestore.");
                        return;
                    }
                    if (!doc.exists()) {
                        // Concesion del prototipo: el indice debe estar migrado.
                        // Ausencia NO prueba que Authentication no tenga la cuenta.
                        uidCuentaEsperada = null;
                        autenticarExterno(correo, credencial);
                        return;
                    }

                    Object uid = doc.get("uid");
                    Object google = doc.get("google");
                    Object facebook = doc.get("facebook");
                    Object password = doc.get("password");
                    if (!(uid instanceof String) || ((String) uid).isEmpty() ||
                            !(google instanceof Boolean) || !(facebook instanceof Boolean) ||
                            !(password instanceof Boolean)) {
                        rechazarAcceso("El índice de la cuenta está incompleto. Revisa la sincronización.");
                        return;
                    }
                    boolean esGoogle = "google.com".equals(proveedor);
                    boolean mismo = esGoogle ? (Boolean) google : (Boolean) facebook;
                    boolean otro = esGoogle ? (Boolean) facebook : (Boolean) google;
                    uidCuentaEsperada = (String) uid;
                    if (mismo) {
                        autenticarExterno(correo, credencial);
                    } else if (otro) {
                        ofrecerVinculacion(correo, credencial);
                    } else if ((Boolean) password) {
                        rechazarAcceso("Este correo ya tiene una cuenta con contraseña. Inicia sesión de forma convencional.");
                    } else {
                        rechazarAcceso("El índice no contiene un método de acceso válido.");
                    }
                });
    }

    private void ofrecerVinculacion(String correo, AuthCredential credencial) {
        credencialPendiente = credencial;
        correoPendiente = correo;
        boolean originalGoogle = "facebook.com".equals(credencial.getProvider());
        String original = originalGoogle ? "Google" : "Facebook";
        String nuevo = originalGoogle ? "Facebook" : "Google";
        new MoviDialog(this)
                .setTitle("Ya tienes una cuenta")
                .setMessage("Tu correo ya está registrado con " + original + ". " +
                        "¿Quieres vincular " + nuevo + " a esa misma cuenta de Movi? " +
                        "Primero inicia sesión con " + original + " y confirma tu teléfono.")
                .setCancelable(false)
                .setPositiveButton("Vincular cuentas", (dialog, which) -> {
                    if (originalGoogle) solicitarGoogle();
                    else solicitarFacebook();
                })
                .setNegativeButton("Volver al login", (dialog, which) ->
                        rechazarAcceso("Vinculación cancelada."))
                .show();
    }

    private void autenticarExterno(String correo, AuthCredential credencial) {
        String uidEsperado = uidCuentaEsperada;
        mostrarCarga(true);
        auth.signInWithCredential(credencial)
                .addOnCompleteListener(this, tarea -> {
                    if (!tarea.isSuccessful()) {
                        Exception error = tarea.getException();
                        if (error instanceof FirebaseAuthUserCollisionException) {
                            rechazarAcceso("Ya existe una cuenta o un conflicto con este proveedor. " +
                                    "Inicia sesión con tu método original para sincronizar el índice.");
                        } else {
                            mostrarErrorProveedor("Error de autenticación externa", error);
                        }
                        return;
                    }
                    FirebaseUser usuario = auth.getCurrentUser();
                    if (usuario == null || !correo.equalsIgnoreCase(usuario.getEmail()) ||
                            !tieneProveedor(usuario, credencial.getProvider()) ||
                            (uidEsperado != null && !uidEsperado.equals(usuario.getUid()))) {
                        rechazarAcceso("La cuenta autenticada no coincide con la esperada. Revisa el índice.");
                        return;
                    }
                    comprobarCuentaExterna();
                });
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
                uidCuentaEsperada == null || !uidCuentaEsperada.equals(actual.getUid()) ||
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
                    uidCuentaEsperada = null;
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

        db.collection("usuarios")
                .document(usuario.getUid())
                .get(Source.SERVER)
                .addOnSuccessListener(documento -> {

                    // Usuario nuevo o registro incompleto
                    if (!documento.exists()) {
                        if (credencialPendiente != null || uidCuentaEsperada != null) {
                            rechazarAcceso("No se encontró el perfil asociado al índice. Revisa el registro original.");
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

        // Estilo del campo de texto de Movi
        campoTelefono.setBackgroundResource(
                R.drawable.bg_login_input
        );

        campoTelefono.setBackgroundTintList(null);

        campoTelefono.setTextColor(
                androidx.core.content.ContextCompat.getColor(
                        this,
                        R.color.login_text_primary
                )
        );

        campoTelefono.setHintTextColor(
                androidx.core.content.ContextCompat.getColor(
                        this,
                        R.color.login_text_secondary
                )
        );

        float densidad =
                getResources().getDisplayMetrics().density;

        campoTelefono.setPadding(
                (int) (16 * densidad),
                (int) (12 * densidad),
                (int) (16 * densidad),
                (int) (12 * densidad)
        );

        campoTelefono.setMinHeight(
                (int) (56 * densidad)
        );

        campoTelefono.setTextSize(16);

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
        CampoTelefono entradaTelefono =
                CampoTelefono.instalar(
                        campoTelefono,
                        false
                );

        AlertDialog dialogo = new MoviDialog(this)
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
                            entradaTelefono.obtenerValor();

                    if (telefonoIngresado.isEmpty()) {

                        campoTelefono.setError(
                                "Ingresa los 10 dígitos de tu teléfono"
                        );

                        return;
                    }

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
        uidCuentaEsperada = null;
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

        new MoviDialog(this)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setPositiveButton("Aceptar", null)
                .show();
    }

    // ==================================================
    // CONTROL DE LA INTERFAZ
    // ==================================================

    // ==================================================
    // VISOR DE CONTRASENA
    // ==================================================

    private void configurarToggleContrasena() {
        // Conserva inputType, teclado y tipografia originales.
        actualizarVisorContrasena();

        tvTogglePassword.setOnClickListener(v -> {
            int inicio = etContrasena.getSelectionStart();
            int fin = etContrasena.getSelectionEnd();

            passwordVisible = !passwordVisible;
            actualizarVisorContrasena();

            int longitud = etContrasena.length();
            if (inicio >= 0 && fin >= 0) {
                etContrasena.setSelection(
                        Math.min(inicio, longitud),
                        Math.min(fin, longitud));
            } else {
                etContrasena.setSelection(longitud);
            }
        });
    }

    private void actualizarVisorContrasena() {
        etContrasena.setTransformationMethod(passwordVisible
                ? HideReturnsTransformationMethod.getInstance()
                : PasswordTransformationMethod.getInstance());

        tvTogglePassword.setText(passwordVisible ? "Ocultar" : "Mostrar");
        tvTogglePassword.setContentDescription(passwordVisible
                ? "Ocultar contraseña" : "Mostrar contraseña");
    }

    // ==================================================
    // TECLADO Y DESPLAZAMIENTO DEL FORMULARIO
    // ==================================================

    private void configurarTecladoLogin(boolean primeraApertura) {
        scrollLogin = findViewById(R.id.main);
        heroLogin = findViewById(R.id.heroContainer);

        // Siguiente: pasar del identificador a la contrasena.
        etCorreo.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        etCorreo.setNextFocusForwardId(R.id.etContrasena);
        etCorreo.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                etContrasena.requestFocus();
                return true;
            }
            return false;
        });

        View.OnFocusChangeListener alCambiarFoco = (v, tieneFoco) -> {
            if (tieneFoco && tecladoVisible) {
                programarAjusteFormulario();
            }
        };
        etCorreo.setOnFocusChangeListener(alCambiarFoco);
        etContrasena.setOnFocusChangeListener(alCambiarFoco);

        ViewCompat.setOnApplyWindowInsetsListener(scrollLogin, (v, insets) -> {
            Insets espacio = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());

            v.setPadding(espacio.left, espacio.top,
                    espacio.right, espacio.bottom);

            boolean estabaVisible = tecladoVisible;
            tecladoVisible = insets.isVisible(WindowInsetsCompat.Type.ime());

            // Liberar espacio vertical mientras se escribe. El encabezado
            // vuelve a mostrarse cuando se cierra el teclado.
            heroLogin.setVisibility(tecladoVisible ? View.GONE : View.VISIBLE);

            if (tecladoVisible) {
                programarAjusteFormulario();
            } else if (estabaVisible) {
                OneShotPreDrawListener.add(scrollLogin, () -> {
                    if (!tecladoVisible) {
                        scrollLogin.scrollTo(0, 0);
                    }
                });
            }
            return insets;
        });

        if (primeraApertura) {
            scrollLogin.requestFocus();
        }
        ViewCompat.requestApplyInsets(scrollLogin);
    }

    private void programarAjusteFormulario() {
        // Esperar a que el ScrollView ya tenga el tamano y los margenes
        // correspondientes al teclado, sin retrasos fijos en milisegundos.
        OneShotPreDrawListener.add(scrollLogin, this::ajustarFormularioVisible);
        scrollLogin.invalidate();
    }

    private void ajustarFormularioVisible() {
        if (!tecladoVisible || isFinishing() || isDestroyed()) {
            return;
        }

        View campoActivo = scrollLogin.findFocus();
        if (campoActivo != etCorreo && campoActivo != etContrasena) {
            return;
        }

        int altoDisponible = scrollLogin.getHeight()
                - scrollLogin.getPaddingTop()
                - scrollLogin.getPaddingBottom();
        if (altoDisponible <= 0) {
            return;
        }

        Rect activo = rectanguloEnScroll(campoActivo);
        Rect objetivo = new Rect(activo);
        int margen = dp(12);

        // Si cabe, mostrar tambien la contrasena mientras se escribe
        // el correo o telefono. En pantallas pequenas priorizar el foco.
        if (campoActivo == etCorreo) {
            Rect ambos = new Rect(activo);
            ambos.union(rectanguloEnScroll(etContrasena));
            if (ambos.height() + 2 * margen <= altoDisponible) {
                objetivo.set(ambos);
            }
        }

        int margenReal = Math.min(margen,
                Math.max(0, (altoDisponible - objetivo.height()) / 2));
        objetivo.top -= margenReal;
        objetivo.bottom += margenReal;

        int scrollY = scrollLogin.getScrollY();
        int limiteSuperior = scrollY + scrollLogin.getPaddingTop();
        int limiteInferior = limiteSuperior + altoDisponible;

        if (objetivo.top < limiteSuperior) {
            scrollLogin.scrollTo(0, objetivo.top - scrollLogin.getPaddingTop());
        } else if (objetivo.bottom > limiteInferior) {
            scrollLogin.scrollTo(0, scrollY + objetivo.bottom - limiteInferior);
        }
    }

    private Rect rectanguloEnScroll(View campo) {
        Rect rect = new Rect(0, 0, campo.getWidth(), campo.getHeight());
        // Coordenadas de contenido del ScrollView; no volver a convertirlas.
        scrollLogin.offsetDescendantRectToMyCoords(campo, rect);
        return rect;
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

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

        campoIdentificador.habilitar(!cargando);
        etContrasena.setEnabled(!cargando);
        tvTogglePassword.setEnabled(!cargando);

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
