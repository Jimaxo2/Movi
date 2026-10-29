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

        //Configuration.getInstance().setUserAgentValue(BuildConfig.APPLICATION_ID);

        Configuration.getInstance()
                .setUserAgentValue("Movi/1.0 (+https://jimaxo.com; contact: silvajimmy0609@gmail.com)");

        super.onCreate(savedInstanceState);

        mapView = new MapView(this);
        setContentView(mapView);

        mapView.setMultiTouchControls(true);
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