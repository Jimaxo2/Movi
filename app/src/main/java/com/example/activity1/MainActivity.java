package com.example.activity1;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private MapView mapView;

    /*
    * Pendiente revisar user agent
    * */

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        Configuration.getInstance()
                .setUserAgentValue("Movi/1.0 (contact: silvajimmy0609@gmail.com)");

        super.onCreate(savedInstanceState);

        mapView = new MapView(this);

        // Configuramos el nivel de zoom maximo y minimo
        mapView.setMinZoomLevel(3.0);
        mapView.setMaxZoomLevel(20.0);

        setContentView(mapView);

        mapView.setMultiTouchControls(true);

        // Establece el iniciio del mapa en Hermosillo
        mapView.getController().setCenter(new GeoPoint(29.08874, -110.96677));

        // Establece el nivel inicial del zoom
        mapView.setZoomLevel(13.5);
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
    }
}