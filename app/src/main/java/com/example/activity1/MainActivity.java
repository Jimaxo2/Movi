package com.example.activity1;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import android.graphics.Color;

public class MainActivity extends AppCompatActivity {

    private MapView mapView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Configuración de osmdroid
        Configuration.getInstance().setUserAgentValue(
                "Movi/1.0 (contact: silvajimmy0609@gmail.com)"
        );

        // Crear mapa
        mapView = new MapView(this);

        mapView.setMultiTouchControls(true);
        mapView.setMinZoomLevel(3.0);
        mapView.setMaxZoomLevel(20.0);

        setContentView(mapView);

        // Centro inicial: Hermosillo
        GeoPoint hermosillo = new GeoPoint(
                29.08874,
                -110.96677
        );

        mapView.getController().setCenter(hermosillo);
        mapView.getController().setZoom(13.5);

        GeoPoint ubicacion1 = new GeoPoint(29.08874, -110.96677);
        GeoPoint ubicacion2 = new GeoPoint(29.09000, -110.96500);
        GeoPoint ubicacion3 = new GeoPoint(29.09200, -110.96300);

        // Baches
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
    private void agregarMarcador(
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
}
