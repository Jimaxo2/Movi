package com.example.activity1;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;

import java.util.Locale;

public class ExternalRegisterActivity extends AppCompatActivity {

    // ==================================================
    // FIREBASE
    // ==================================================

    private FirebaseAuth auth;

    // ==================================================
    // ELEMENTOS DE LA INTERFAZ
    // ==================================================

    private EditText etTelefono;
    private EditText etDireccion;

    private CampoTelefono campoTelefonoExterno;

    private Button btnCompletarRegistro;

    private TextView tvNombre;
    private TextView tvCorreo;
    private TextView tvCancelar;

    private TextView tvInicial;
    private TextView tvProveedor;
    private TextView tvAyudaTelefono;

    private ImageView imgProveedor;

    private ScrollView scrollExterno;
    private View heroExterno;

    private boolean tecladoVisible = false;

    // ==================================================
    // INICIALIZACION
    // ==================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(
                R.layout.activity_external_register
        );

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

        // Vincular elementos

        etTelefono = findViewById(
                R.id.etTelefonoExterno
        );

        etDireccion = findViewById(
                R.id.etDireccionExterno
        );

        btnCompletarRegistro = findViewById(
                R.id.btnCompletarRegistro
        );

        tvNombre = findViewById(
                R.id.tvNombreExterno
        );

        tvCorreo = findViewById(
                R.id.tvCorreoExterno
        );

        tvCancelar = findViewById(
                R.id.tvCancelarRegistroExterno
        );

        tvInicial = findViewById(
                R.id.tvInicialExterno
        );

        tvProveedor = findViewById(
                R.id.tvProveedorExterno
        );

        imgProveedor = findViewById(
                R.id.imgProveedorExterno
        );

        tvAyudaTelefono = findViewById(
                R.id.tvAyudaTelefonoExterno
        );

        // Instalar selector telefonico

        campoTelefonoExterno =
                CampoTelefono.instalar(
                        etTelefono,
                        false
                );

        // Comprobar usuario autenticado

        FirebaseUser usuario =
                auth.getCurrentUser();

        if (usuario == null ||
                usuario.getEmail() == null) {

            cancelarRegistro();

            return;
        }

        // Mostrar informacion de la cuenta

        mostrarDatosUsuario(usuario);

        // Comprobar si ya existe telefono vinculado

        cargarTelefonoVinculado(usuario);

        // Configurar teclado y desplazamiento

        configurarTeclado(
                savedInstanceState == null
        );

        configurarAccionesTeclado();

        configurarAnimaciones();

        // Continuar registro

        btnCompletarRegistro.setOnClickListener(
                v -> continuarRegistro()
        );

        // Cancelar registro

        tvCancelar.setOnClickListener(
                v -> cancelarRegistro()
        );

        // Controlar boton fisico o gesto de regresar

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

    // ==================================================
    // MOSTRAR INFORMACION DEL USUARIO
    // ==================================================

    private void mostrarDatosUsuario(
            FirebaseUser usuario
    ) {

        String nombre = usuario.getDisplayName();

        if (nombre == null ||
                nombre.trim().isEmpty()) {

            nombre = "Bienvenido";
        }

        String correo = usuario.getEmail();

        tvNombre.setText(nombre);

        tvCorreo.setText(correo);

        // Mostrar inicial del nombre

        String inicial = nombre.trim()
                .substring(0, 1)
                .toUpperCase(Locale.ROOT);

        tvInicial.setText(inicial);

        // Mostrar proveedor de autenticacion

        boolean google = tieneProveedor(
                usuario,
                "google.com"
        );

        boolean facebook = tieneProveedor(
                usuario,
                "facebook.com"
        );

        if (google && facebook) {

            imgProveedor.setVisibility(View.GONE);

            tvProveedor.setText(
                    "Google y Facebook conectados"
            );

        } else if (google) {

            imgProveedor.setImageResource(
                    R.drawable.ic_movi_google
            );

            imgProveedor.setVisibility(
                    View.VISIBLE
            );

            tvProveedor.setText(
                    "Cuenta de Google conectada"
            );

        } else if (facebook) {

            imgProveedor.setImageResource(
                    R.drawable.ic_movi_facebook
            );

            imgProveedor.setVisibility(
                    View.VISIBLE
            );

            tvProveedor.setText(
                    "Cuenta de Facebook conectada"
            );

        } else {

            imgProveedor.setVisibility(
                    View.GONE
            );

            tvProveedor.setText(
                    "Cuenta conectada"
            );
        }
    }

    // ==================================================
    // COMPROBAR PROVEEDOR
    // ==================================================

    private boolean tieneProveedor(
            FirebaseUser usuario,
            String proveedor
    ) {

        for (UserInfo informacion :
                usuario.getProviderData()) {

            if (proveedor.equals(
                    informacion.getProviderId()
            )) {

                return true;
            }
        }

        return false;
    }

    // ==================================================
    // CARGAR TELEFONO PREVIAMENTE VINCULADO
    // ==================================================

    private void cargarTelefonoVinculado(
            FirebaseUser usuario
    ) {

        String telefonoVinculado =
                usuario.getPhoneNumber();

        if (telefonoVinculado == null ||
                telefonoVinculado.isEmpty()) {

            return;
        }

        boolean cargado =
                campoTelefonoExterno.cargarNumero(
                        telefonoVinculado
                );

        campoTelefonoExterno.habilitar(false);

        if (cargado) {

            tvAyudaTelefono.setText(
                    "Este teléfono ya está vinculado a tu cuenta."
            );

        } else {

            btnCompletarRegistro.setEnabled(false);

            new MoviDialog(this)
                    .setTitle(
                            "Teléfono no compatible"
                    )
                    .setMessage(
                            "El teléfono vinculado a tu cuenta "
                                    + "utiliza un prefijo que Movi "
                                    + "todavía no admite."
                    )
                    .setPositiveButton(
                            "Aceptar",
                            null
                    )
                    .show();
        }
    }

    // ==================================================
    // CONTINUAR REGISTRO
    // ==================================================

    private void continuarRegistro() {

        FirebaseUser usuario =
                auth.getCurrentUser();

        if (usuario == null ||
                usuario.getEmail() == null) {

            cancelarRegistro();

            return;
        }

        // Validar telefono

        if (!campoTelefonoExterno.validarEntrada()) {

            return;
        }

        String telefono =
                campoTelefonoExterno.obtenerValor();

        String direccion =
                etDireccion.getText()
                        .toString().trim();

        // Permitir solamente telefonos de prueba

        if (!BuildConfig.DEBUG ||
                !TelefonoUtils.esTelefonoPrueba(
                        telefono
                )) {

            etTelefono.setError(
                    "Utiliza un número de prueba de Firebase"
            );

            return;
        }

        // Comprobar telefono previamente vinculado

        String telefonoVinculado =
                usuario.getPhoneNumber();

        if (telefonoVinculado != null &&
                !telefonoVinculado.equals(telefono)) {

            new MoviDialog(this)
                    .setTitle(
                            "Teléfono incorrecto"
                    )
                    .setMessage(
                            "El teléfono debe coincidir con "
                                    + "el que ya está asociado "
                                    + "a tu cuenta."
                    )
                    .setPositiveButton(
                            "Aceptar",
                            null
                    )
                    .show();

            return;
        }

        // Validar direccion

        if (direccion.isEmpty()) {

            etDireccion.setError(
                    "Ingresa tu dirección"
            );

            etDireccion.requestFocus();

            return;
        }

        // Abrir pantalla de verificacion

        Intent intent = new Intent(
                ExternalRegisterActivity.this,
                VerificationActivity.class
        );

        intent.putExtra(
                "correo",
                usuario.getEmail()
        );

        intent.putExtra(
                "telefono",
                telefono
        );

        intent.putExtra(
                "direccion",
                direccion
        );

        intent.putExtra(
                "registroExterno",
                true
        );

        startActivity(intent);
    }

    // ==================================================
    // CANCELAR REGISTRO
    // ==================================================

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

    // ==================================================
    // CONFIGURACION DEL TECLADO
    // ==================================================

    private void configurarTeclado(
            boolean primeraApertura
    ) {

        scrollExterno = findViewById(
                R.id.main
        );

        heroExterno = findViewById(
                R.id.heroExternalContainer
        );

        // Detectar cambios de foco

        View.OnFocusChangeListener listener =
                (v, tieneFoco) -> {

                    if (tieneFoco && tecladoVisible) {

                        programarAjusteFormulario();
                    }
                };

        etTelefono.setOnFocusChangeListener(
                listener
        );

        etDireccion.setOnFocusChangeListener(
                listener
        );

        // Detectar teclado y barras del sistema

        ViewCompat.setOnApplyWindowInsetsListener(
                scrollExterno,
                (v, insets) -> {

                    Insets espacio = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    v.setPadding(
                            espacio.left,
                            espacio.top,
                            espacio.right,
                            espacio.bottom
                    );

                    boolean estabaVisible =
                            tecladoVisible;

                    tecladoVisible = insets.isVisible(
                            WindowInsetsCompat.Type.ime()
                    );

                    // Ocultar encabezado mientras se escribe

                    heroExterno.setVisibility(
                            tecladoVisible
                                    ? View.GONE
                                    : View.VISIBLE
                    );

                    if (tecladoVisible) {

                        programarAjusteFormulario();

                    } else if (estabaVisible) {

                        OneShotPreDrawListener.add(
                                scrollExterno,
                                () -> {

                                    if (!tecladoVisible) {

                                        scrollExterno.scrollTo(
                                                0,
                                                0
                                        );
                                    }
                                }
                        );
                    }

                    return insets;
                }
        );

        // Evitar apertura automatica del teclado

        if (primeraApertura) {

            scrollExterno.requestFocus();
        }

        ViewCompat.requestApplyInsets(
                scrollExterno
        );
    }

    // ==================================================
    // PROGRAMAR DESPLAZAMIENTO
    // ==================================================

    private void programarAjusteFormulario() {

        OneShotPreDrawListener.add(
                scrollExterno,
                this::ajustarFormularioVisible
        );

        scrollExterno.invalidate();
    }

    // ==================================================
    // MANTENER VISIBLE EL CAMPO ACTIVO
    // ==================================================

    private void ajustarFormularioVisible() {

        if (!tecladoVisible ||
                isFinishing() ||
                isDestroyed()) {

            return;
        }

        View campoActivo =
                scrollExterno.findFocus();

        if (!(campoActivo instanceof EditText)) {

            return;
        }

        int altoDisponible =
                scrollExterno.getHeight()
                        - scrollExterno.getPaddingTop()
                        - scrollExterno.getPaddingBottom();

        if (altoDisponible <= 0) {

            return;
        }

        Rect objetivo = new Rect(
                0,
                0,
                campoActivo.getWidth(),
                campoActivo.getHeight()
        );

        scrollExterno.offsetDescendantRectToMyCoords(
                campoActivo,
                objetivo
        );

        int margen = Math.min(
                dp(16),
                Math.max(
                        0,
                        (altoDisponible
                                - objetivo.height()) / 2
                )
        );

        objetivo.top -= margen;
        objetivo.bottom += margen;

        int scrollY =
                scrollExterno.getScrollY();

        int limiteSuperior =
                scrollY
                        + scrollExterno.getPaddingTop();

        int limiteInferior =
                limiteSuperior + altoDisponible;

        if (objetivo.top < limiteSuperior) {

            scrollExterno.scrollTo(
                    0,
                    objetivo.top
                            - scrollExterno.getPaddingTop()
            );

        } else if (objetivo.bottom > limiteInferior) {

            scrollExterno.scrollTo(
                    0,
                    scrollY
                            + objetivo.bottom
                            - limiteInferior
            );
        }
    }

    // ==================================================
    // BOTON SIGUIENTE DEL TECLADO
    // ==================================================

    private void configurarAccionesTeclado() {

        etTelefono.setImeOptions(
                EditorInfo.IME_ACTION_NEXT
        );

        etTelefono.setOnEditorActionListener(
                (v, actionId, event) -> {

                    if (actionId ==
                            EditorInfo.IME_ACTION_NEXT) {

                        etDireccion.requestFocus();

                        return true;
                    }

                    return false;
                }
        );

        etDireccion.setImeOptions(
                EditorInfo.IME_ACTION_DONE
        );
    }

    // ==================================================
    // ANIMACIONES
    // ==================================================

    private void configurarAnimaciones() {

        View tarjeta = findViewById(
                R.id.cardExternalContainer
        );

        tarjeta.startAnimation(
                AnimationUtils.loadAnimation(
                        this,
                        R.anim.login_form_enter
                )
        );

        btnCompletarRegistro.setOnTouchListener(
                (v, event) -> {

                    switch (event.getActionMasked()) {

                        case MotionEvent.ACTION_DOWN:

                            v.animate()
                                    .scaleX(0.97f)
                                    .scaleY(0.97f)
                                    .setDuration(80)
                                    .start();

                            break;

                        case MotionEvent.ACTION_UP:

                        case MotionEvent.ACTION_CANCEL:

                            v.animate()
                                    .scaleX(1f)
                                    .scaleY(1f)
                                    .setDuration(120)
                                    .start();

                            break;
                    }

                    return false;
                }
        );
    }

    // ==================================================
    // CONVERTIR DP A PIXELES
    // ==================================================

    private int dp(int valor) {

        return Math.round(
                valor * getResources()
                        .getDisplayMetrics().density
        );
    }
}