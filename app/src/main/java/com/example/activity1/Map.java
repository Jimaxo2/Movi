package com.example.activity1;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;

import java.util.Locale;
import android.content.Intent;
import android.widget.LinearLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.facebook.login.LoginManager;

public class Map extends AppCompatActivity {

    private MapView mapView;
    private EditText etSearch;

    private View cardSearch;
    private View cardBottomMenu;
    private View fabLocation;
    private View layoutCrosshairOverlay;
    private View cardCrosshairControls;

    private final GeoPoint hermosillo = new GeoPoint(29.08874, -110.96677);

    // Variables para el modo de creación de reportes
    private boolean isCreatingReport = false;
    private GeoPoint selectedReportLocation;
    private MarkerType selectedReportType = MarkerType.BACHE_1;
    private Marker previewMarker;
    private TextView tvReportCoords;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Configuración de osmdroid
        Configuration.getInstance().setUserAgentValue(
                "Movi/1.0 (contact: silvajimmy0609@gmail.com)"
        );

        EdgeToEdge.enable(this);
        setContentView(R.layout.map_view);

        View mainRoot = findViewById(R.id.mainRoot);
        cardSearch = findViewById(R.id.cardSearch);
        cardBottomMenu = findViewById(R.id.cardBottomMenu);
        fabLocation = findViewById(R.id.fabLocation);
        layoutCrosshairOverlay = findViewById(R.id.layoutCrosshairOverlay);
        cardCrosshairControls = findViewById(R.id.cardCrosshairControls);

        View btnCancelLocationPicker = findViewById(R.id.btnCancelLocationPicker);
        View btnConfirmLocationPicker = findViewById(R.id.btnConfirmLocationPicker);

        ViewCompat.setOnApplyWindowInsetsListener(mainRoot, (v, windowInsets) -> {
            Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            Insets navigationBars = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());

            // Ajustar la barra de búsqueda para la barra de estado del teléfono
            ViewGroup.MarginLayoutParams searchParams = (ViewGroup.MarginLayoutParams) cardSearch.getLayoutParams();
            searchParams.topMargin = statusBars.top + dpToPx(16);
            cardSearch.setLayoutParams(searchParams);

            // Ajustar el menú inferior para la barra de navegación del celular
            ViewGroup.MarginLayoutParams menuParams = (ViewGroup.MarginLayoutParams) cardBottomMenu.getLayoutParams();
            menuParams.bottomMargin = navigationBars.bottom + dpToPx(16);
            cardBottomMenu.setLayoutParams(menuParams);

            // Ajustar los controles de la cruceta para la barra de navegación del celular
            ViewGroup.MarginLayoutParams crosshairParams = (ViewGroup.MarginLayoutParams) cardCrosshairControls.getLayoutParams();
            crosshairParams.bottomMargin = navigationBars.bottom + dpToPx(24);
            cardCrosshairControls.setLayoutParams(crosshairParams);

            return windowInsets;
        });

        mapView = findViewById(R.id.mapView);
        etSearch = findViewById(R.id.etSearch);
        ImageButton btnMenuBars = findViewById(R.id.btnMenuBars);
        ImageButton btnMenuHome = findViewById(R.id.btnMenuHome);
        ImageButton btnMenuBell = findViewById(R.id.btnMenuBell);

        fabLocation.setOnClickListener(v -> {
            // Por ahora no hace nada
        });

        btnCancelLocationPicker.setOnClickListener(v -> ocultarSelectorUbicacionCruceta());

        btnConfirmLocationPicker.setOnClickListener(v -> {
            selectedReportLocation = (GeoPoint) mapView.getMapCenter();
            ocultarSelectorUbicacionCruceta();
            abrirFormularioReporte();
        });

        mapView.setMultiTouchControls(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.NEVER);
        mapView.setMinZoomLevel(3.0);
        mapView.setMaxZoomLevel(20.0);

        // Escuchador de toques en el mapa para ubicar el reporte (cuando esté en formulario)
        MapEventsReceiver mReceive = new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                if (isCreatingReport) {
                    actualizarPosicionReporte(p);
                    return true;
                }
                return false;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        };
        MapEventsOverlay overlayEvents = new MapEventsOverlay(mReceive);
        mapView.getOverlays().add(0, overlayEvents);

        // Centro inicial: Hermosillo
        mapView.getController().setCenter(hermosillo);
        mapView.getController().setZoom(13.5);

        // Acción de la barra de búsqueda al presionar Enter/Buscar en el teclado
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                String query = etSearch.getText().toString().trim();
                if (!query.isEmpty()) {
                    Toast.makeText(this, "Buscando: " + query, Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            return false;
        });

        // Listeners para las opciones del menú inferior
        btnMenuHome.setOnClickListener(v -> {
            mapView.getController().animateTo(hermosillo);
            Toast.makeText(this, "Centrado en inicio", Toast.LENGTH_SHORT).show();
        });

        btnMenuBars.setOnClickListener(v -> mostrarDialogoOpciones());

        btnMenuBell.setOnClickListener(v -> mostrarDialogoNotificaciones());

        GeoPoint ubicacion1 = new GeoPoint(29.08874, -110.96677);
        GeoPoint ubicacion2 = new GeoPoint(29.09000, -110.96500);
        GeoPoint ubicacion3 = new GeoPoint(29.09200, -110.96300);

        // Baches iniciales
        agregarMarcador(
                ubicacion1,
                "Bache pequeño",
                "Molestia leve",
                MarkerType.BACHE_1
        );

        agregarMarcador(
                ubicacion2,
                "Bache mediano",
                "Se recomienda reducir la velocidad",
                MarkerType.BACHE_2
        );

        agregarMarcador(
                ubicacion3,
                "Bache peligroso",
                "Se recomienda rodear el bache",
                MarkerType.BACHE_3
        );

        agregarMarcador(
                new GeoPoint(29.09500, -110.96000),
                "Obra en curso",
                "Reparación de calle",
                MarkerType.TRABAJO
        );

        agregarMarcador(
                new GeoPoint(29.09700, -110.95800),
                "Noticia local",
                "Información importante",
                MarkerType.NOTICIA
        );

        agregarMarcador(
                new GeoPoint(29.09900, -110.96000),
                "Noticia local",
                "Información importante",
                MarkerType.CHOQUE
        );
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void mostrarDialogoNotificaciones() {
        String[] notificaciones = new String[]{
                "Encuesta 2026 trimestre 4"
        };

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Notificaciones")
                .setItems(notificaciones, (dialog, which) -> {
                    // Elemento clickeable por el usuario; por ahora no hace nada
                })
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private void mostrarDialogoOpciones() {

        com.google.android.material.bottomsheet.BottomSheetDialog bottomSheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);

        View view = getLayoutInflater().inflate(
                R.layout.dialog_options_menu, null
        );

        // Reportar
        view.findViewById(R.id.btnReportar).setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            mostrarSelectorUbicacionCruceta();
        });

        // Portal de noticias
        view.findViewById(R.id.btnPortalNoticias).setOnClickListener(v -> {
            // Por ahora no hace nada
        });

        // Analíticas
        view.findViewById(R.id.btnAnaliticas).setOnClickListener(v -> {
            // Por ahora no hace nada
        });

        // Contenedor del menú
        LinearLayout contenedor = new LinearLayout(this);
        contenedor.setOrientation(LinearLayout.VERTICAL);

        contenedor.addView(view);

        // Separador
        View separador = new View(this);
        separador.setBackgroundColor(0xFFDDDCDB);

        LinearLayout.LayoutParams separadorParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dpToPx(1)
                );

        separadorParams.setMargins(
                dpToPx(24), dpToPx(8),
                dpToPx(24), dpToPx(8)
        );

        contenedor.addView(separador, separadorParams);

        // Botón cerrar sesión
        com.google.android.material.button.MaterialButton btnCerrarSesion =
                new com.google.android.material.button.MaterialButton(this);

        btnCerrarSesion.setText("Cerrar sesión");
        btnCerrarSesion.setTextColor(0xFFFFFFFF);
        btnCerrarSesion.setTextSize(16);
        btnCerrarSesion.setAllCaps(false);
        btnCerrarSesion.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(0xFFD32F2F)
        );

        btnCerrarSesion.setCornerRadius(dpToPx(12));

        LinearLayout.LayoutParams botonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dpToPx(56)
                );

        botonParams.setMargins(
                dpToPx(24), dpToPx(8),
                dpToPx(24), dpToPx(24)
        );

        contenedor.addView(btnCerrarSesion, botonParams);

        // Acción de cerrar sesión
        btnCerrarSesion.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            confirmarCerrarSesion();
        });

        bottomSheetDialog.setContentView(contenedor);
        bottomSheetDialog.show();
    }

    private void mostrarSelectorUbicacionCruceta() {
        cardSearch.setVisibility(View.GONE);
        cardBottomMenu.setVisibility(View.GONE);
        fabLocation.setVisibility(View.GONE);
        layoutCrosshairOverlay.setVisibility(View.VISIBLE);
    }

    private void ocultarSelectorUbicacionCruceta() {
        layoutCrosshairOverlay.setVisibility(View.GONE);
        cardSearch.setVisibility(View.VISIBLE);
        cardBottomMenu.setVisibility(View.VISIBLE);
        fabLocation.setVisibility(View.VISIBLE);
    }

    private void abrirFormularioReporte() {
        isCreatingReport = true;
        if (selectedReportLocation == null) {
            selectedReportLocation = (GeoPoint) mapView.getMapCenter();
        }
        selectedReportType = MarkerType.BACHE_1;

        // Crear marcador de vista previa temporal en el mapa
        previewMarker = new Marker(mapView);
        previewMarker.setPosition(selectedReportLocation);
        previewMarker.setTitle("Vista Previa");
        previewMarker.setIcon(MarkerIconFactory.create(this, selectedReportType));
        previewMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        mapView.getOverlays().add(previewMarker);
        mapView.invalidate();

        com.google.android.material.bottomsheet.BottomSheetDialog reportBottomSheet =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View reportView = getLayoutInflater().inflate(R.layout.dialog_create_report, null);

        ImageView imgPreview = reportView.findViewById(R.id.imgReportPreview);
        Spinner spinnerType = reportView.findViewById(R.id.spinnerMarkerType);
        tvReportCoords = reportView.findViewById(R.id.tvReportCoords);
        EditText etTitle = reportView.findViewById(R.id.etReportTitle);
        EditText etDescription = reportView.findViewById(R.id.etReportDescription);
        View btnConfirm = reportView.findViewById(R.id.btnConfirmReport);
        View btnCancel = reportView.findViewById(R.id.btnCancelReport);

        String[] typeNames = new String[]{
                "Bache Leve (Verde)",
                "Bache Mediano (Amarillo)",
                "Bache Peligroso (Rojo)",
                "Obra en Curso (Naranja)",
                "Choque (Rojo)",
                "Noticia Local (Blanco)"
        };
        MarkerType[] types = MarkerType.values();

        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, typeNames
        );
        spinnerType.setAdapter(adapter);

        imgPreview.setImageDrawable(MarkerIconFactory.create(this, selectedReportType));
        actualizarTextoCoordenadas(selectedReportLocation);

        spinnerType.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View v, int position, long id) {
                selectedReportType = types[position];
                imgPreview.setImageDrawable(MarkerIconFactory.create(Map.this, selectedReportType));
                if (previewMarker != null) {
                    previewMarker.setIcon(MarkerIconFactory.create(Map.this, selectedReportType));
                    mapView.invalidate();
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });

        btnConfirm.setOnClickListener(v -> {
            String title = etTitle.getText().toString().trim();
            if (title.isEmpty()) {
                title = typeNames[spinnerType.getSelectedItemPosition()];
            }
            String desc = etDescription.getText().toString().trim();
            if (desc.isEmpty()) {
                desc = "Reporte ingresado por el usuario";
            }

            // Guardar marcador definitivo en el mapa
            agregarMarcador(selectedReportLocation, title, desc, selectedReportType);

            cancelarCreacionReporte();
            reportBottomSheet.dismiss();
            Toast.makeText(this, "Reporte agregado exitosamente", Toast.LENGTH_SHORT).show();
        });

        btnCancel.setOnClickListener(v -> {
            cancelarCreacionReporte();
            reportBottomSheet.dismiss();
            Toast.makeText(this, "Reporte cancelado", Toast.LENGTH_SHORT).show();
        });

        reportBottomSheet.setOnDismissListener(dialog -> cancelarCreacionReporte());

        reportBottomSheet.setContentView(reportView);
        reportBottomSheet.show();
    }

    private void actualizarPosicionReporte(GeoPoint p) {
        selectedReportLocation = p;
        if (previewMarker != null) {
            previewMarker.setPosition(p);
            mapView.invalidate();
        }
        actualizarTextoCoordenadas(p);
    }

    private void actualizarTextoCoordenadas(GeoPoint p) {
        if (tvReportCoords != null && p != null) {
            tvReportCoords.setText(String.format(
                    Locale.getDefault(),
                    "Ubicación: %.5f, %.5f",
                    p.getLatitude(),
                    p.getLongitude()
            ));
        }
    }

    private void cancelarCreacionReporte() {
        if (isCreatingReport) {
            isCreatingReport = false;
            if (previewMarker != null) {
                mapView.getOverlays().remove(previewMarker);
                previewMarker = null;
                mapView.invalidate();
            }
            tvReportCoords = null;
        }
    }

    public Marker agregarMarcador(
            GeoPoint posicion,
            String titulo,
            String descripcion,
            MarkerType tipo
    ) {
        Marker marcador = new Marker(mapView);

        marcador.setPosition(posicion);
        marcador.setTitle(titulo);
        marcador.setSnippet(descripcion);

        // Crear icono personalizado
        marcador.setIcon(
                MarkerIconFactory.create(this, tipo)
        );

        // Centrar el icono en la coordenada
        marcador.setAnchor(
                Marker.ANCHOR_CENTER,
                Marker.ANCHOR_CENTER
        );

        mapView.getOverlays().add(marcador);

        mapView.invalidate();

        return marcador;
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (mapView != null) {
            mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();

        if (mapView != null) {
            mapView.onPause();
        }
    }
    private void confirmarCerrarSesion() {

        new MaterialAlertDialogBuilder(this)
                .setTitle("Cerrar sesión")
                .setMessage("¿Estás seguro de que deseas cerrar sesión?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Cerrar sesión", (dialog, which) -> {
                    cerrarSesion();
                })
                .show();
    }

    private void cerrarSesion() {

        // Cerrar sesión de Firebase
        FirebaseAuth.getInstance().signOut();

        // Cerrar sesión de Facebook
        LoginManager.getInstance().logOut();

        // Eliminar confirmación de sesión
        getSharedPreferences(
                "movi_session",
                MODE_PRIVATE
        ).edit()
                .remove("uid_confirmado")
                .commit();

        Toast.makeText(
                this,
                "Sesión cerrada correctamente",
                Toast.LENGTH_SHORT
        ).show();

        Intent intent = new Intent(
                Map.this,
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