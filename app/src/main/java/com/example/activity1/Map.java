package com.example.activity1;

import android.Manifest;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.ColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.view.MotionEvent;
import androidx.appcompat.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.facebook.login.LoginManager;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * RF07\u2013RF28. All panels share one persistent menu / Home / notifications bar. 
 */
public class Map extends AppCompatActivity {
    private static final int GPS_REQUEST = 410;
    private static final int MAP_BLUE = 0xFF2466A5;
    private static final int ROUTE_TEAL = 0xFF166D69;
    private static final int MUTED_RED = 0xFFAD4038;
    private static final int MAX_DOCS = 500;
    private static final String[] TYPES = {"BACHE_1", "BACHE_2", "BACHE_3", "TRABAJO", "CHOQUE"};
    private static final String[] LABELS = {"Bache nivel 1 \u00b7 simple", "Bache nivel 2 \u00b7 relevante", "Bache nivel 3 \u00b7 grave", "Obra en curso", "Accidente vial"};
    private static final String[] FILTERS = {"Noticias", "Baches", "Inseguridad y delincuencia", "Vialidades y estado de las calles", "Iluminaci\u00f3n e infraestructura urbana", "Limpieza y problemas ambientales"};
    private final boolean[] filters = {true, true, false, true, false, false};
    private final GeoPoint city = new GeoPoint(29.08874, -110.96677);
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<ListenerRegistration> subscriptions = new ArrayList<>();
    private final List<Overlay> layers = new ArrayList<>();
    private final List<DocumentSnapshot> approved = new ArrayList<>();
    private final List<DocumentSnapshot> own = new ArrayList<>();
    private final List<DocumentSnapshot> pending = new ArrayList<>();
    private final List<DocumentSnapshot> news = new ArrayList<>();
    private final List<DocumentSnapshot> zones = new ArrayList<>();
    private List<MoviRoutes.Route> alternatives = new ArrayList<>();
    private MoviRoutes.Route chosen;
    private MoviRoutes.Route baseline;
    private MoviRoutes.Route recommended;
    private List<MoviRoutes.Incident> routeIncidents = new ArrayList<>();
    private String uid;
    private String role = "regular";
    private String period;
    private String panelName = "";
    private Timestamp surveyStart;
    private Timestamp surveyDeadline;
    private Timestamp configuredStart;
    private Timestamp configuredDeadline;
    private String configuredPeriod;
    private boolean restoreSurvey;
    private boolean profileReady;
    private boolean configReady;
    private boolean surveyAnswered;
    private boolean surveyChecked;
    private boolean locked = true;
    private boolean dataStarted;
    private boolean approvedReady;
    private boolean approvedFromCache = true;
    private boolean navigating;
    private boolean routeExpanded;
    private boolean busyRoute;
    private boolean busySearch;
    private boolean surveySending;
    private boolean resumed;
    private boolean locationRequested;
    // Only the first location fix of a new Map activity may move the camera.
    // A manual gesture or explicit selection takes precedence.
    private boolean initialCenterPending = true;
    private boolean initialPermissionAsked;
    private GeoPoint sectionCamera;
    private double sectionZoom;
    private GeoPoint cameraRestoreTarget;
    private double cameraRestoreZoom;
    private int cameraRestoreVersion;
    private final List<LinearLayout> navGroups = new ArrayList<>();
    private boolean active = true;
    private ListenerRegistration answerListener;
    private ListenerRegistration zoneListener;
    private int searchVersion;
    private int routeVersion;
    private int navSegment;
    private int navStep;
    private long lastRouteAt;
    private GeoPoint origin;
    private GeoPoint destination;
    private Location location;
    private LocationManager gps;
    private Runnable gpsAction;
    private final int[] answers = new int[42];
    private String answerPeriod;
    private LinearLayout root;
    private LinearLayout searchBar;
    private LinearLayout nav;
    private LinearLayout routeCard;
    private LinearLayout panelContent;
    private LinearLayout pickerCard;
    private FrameLayout body;
    private ScrollView panel;
    private MapView mapView;
    private Marker gpsMarker;
    private EditText search;
    private TextView routeStatus;
    private TextView crosshair;
    private MaterialButton originButton;
    private MaterialButton destinationButton;
    private MaterialButton calculateButton;
    private MaterialButton startButton;
    private MaterialButton infoButton;
    private MaterialButton quickButton;
    private MaterialButton stopButton;
    private ImageButton locButton;
    private MaterialButton cancelRouteButton;
    private MaterialButton routeToggle;
    private MaterialButton routeCollapse;
    private TextView mapCredit;
    private java.util.function.Consumer<GeoPoint> picker;
    private final LocationListener gpsListener = new LocationListener(){
        
        @Override
        public void onLocationChanged(Location l) {
            if (l == null) return;
            location = l;
            updateGps();
        }
        
        @Override
        public void onStatusChanged(String p, int s, Bundle e) {
        }
        
        @Override
        public void onProviderEnabled(String p) {
        }
        
        @Override
        public void onProviderDisabled(String p) {
            if (navigating) routeStatus.setText("GPS desactivado. Detente para revisar la ubicaci\u00f3n.");
        }
    };
    
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || !user.getUid().equals(getSharedPreferences("movi_session", MODE_PRIVATE).getString("uid_confirmado", null))) {
            logout();
            return;
        }
        uid = user.getUid();
        if (state != null) {
            int[] restored = state.getIntArray("surveyAnswers");
            if (restored != null && restored.length == answers.length) System.arraycopy(restored, 0, answers, 0, answers.length);
            answerPeriod = state.getString("surveyPeriod");
            restoreSurvey = state.getBoolean("surveyOpen");
            routeExpanded = state.getBoolean("routeExpanded", false);
            initialCenterPending = state.getBoolean("initialCenterPending", true);
            initialPermissionAsked = state.getBoolean("initialPermissionAsked", false);
            boolean[] f = state.getBooleanArray("filters");
            if (f != null && f.length == filters.length) System.arraycopy(f, 0, filters, 0, filters.length);
            if (state.containsKey("originLat")) origin = new GeoPoint(state.getDouble("originLat"), state.getDouble("originLon"));
            if (state.containsKey("destLat")) destination = new GeoPoint(state.getDouble("destLat"), state.getDouble("destLon"));
        }
        // OSM: identify Movi itself, not the generic Android project package.
        // Preserve the tile cache and respect the server's expiration headers.
        Configuration.getInstance().load(getApplicationContext(), getSharedPreferences("osmdroid", MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue("Movi-UNISON/1.0 (Android; com.example.activity1)");
        Configuration.getInstance().setUserAgentHttpHeader("User-Agent");
        Configuration.getInstance().getAdditionalHttpRequestProperties().keySet().removeIf(key ->
                "User-Agent".equalsIgnoreCase(key) || "Cache-Control".equalsIgnoreCase(key)
                        || "Pragma".equalsIgnoreCase(key));
        Configuration.getInstance().setTileDownloadThreads((short) 1);
        Configuration.getInstance().setCacheMapTileOvershoot((short) 0);
        Configuration.getInstance().setExpirationOverrideDuration(null);
        Configuration.getInstance().setExpirationExtendedDuration(0L);
        Configuration.getInstance().setDebugMapTileDownloader(BuildConfig.DEBUG);
        if (BuildConfig.DEBUG) {
            android.util.Log.i("MOVI_MAP", "OSM User-Agent: " + Configuration.getInstance().getUserAgentValue());
        }
        EdgeToEdge.enable(this);
        buildUi();
        if (state != null && state.containsKey("cameraLat")) {
            GeoPoint saved = new GeoPoint(state.getDouble("cameraLat"), state.getDouble("cameraLon"));
            if (valid(saved)) {
                mapView.getController().setZoom(state.getDouble("cameraZoom", 13.5));
                mapView.getController().setCenter(saved);
            }
        }
        // The app uses a light background behind the system bars.
        androidx.core.view.WindowInsetsControllerCompat bars =
                androidx.core.view.WindowCompat.getInsetsController(getWindow(), root);
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);
        gps = (LocationManager)getSystemService(Context.LOCATION_SERVICE);
        subscriptions.add(db.collection("usuarios").document(uid).addSnapshotListener((s,e)->{
            if (!alive()) return;
            if (e != null) {
                showError("No se pudo consultar tu perfil", e);
                return;
            }
            if (s == null || !s.exists() || !Boolean.TRUE.equals(s.getBoolean("activo")) || !Boolean.TRUE.equals(s.getBoolean("verificado"))) {
                logout();
                return;
            }
            role = s.getString("rol");
            if (role == null) role = "regular";
            profileReady = true;
            evaluateGate();
        }));
        subscriptions.add(db.collection("configuracion").document("encuesta").addSnapshotListener(MetadataChanges.INCLUDE, (s,e)->{
            if (!alive()) return;
            if (e != null) {
                configReady = false;
                evaluateGate();
                showError("No se pudo leer la encuesta vigente", e);
                return;
            }
            if (s == null || (s.getMetadata().isFromCache() && !configReady)) return;
            Object rawPeriod = s.get("periodo");
            String p = rawPeriod instanceof String ? (String)rawPeriod : null;
            Object rawStart = s.get("inicio");
            Object rawLimit = s.get("limite");
            configuredStart = rawStart instanceof Timestamp ? (Timestamp)rawStart : null;
            configuredDeadline = rawLimit instanceof Timestamp ? (Timestamp)rawLimit : null;
            if (s.exists() && (p == null || !p.matches("[0-9]{4}-T[1-4]") || configuredStart == null || configuredDeadline == null || configuredDeadline.compareTo(configuredStart) <= 0 || !p.equals(MoviSurvey.periodOf(configuredStart.toDate())))) {
                configReady = false;
                evaluateGate();
                message("Configuraci\u00f3n de encuesta inv\u00e1lida. Revisa Firebase.");
                return;
            }
            configReady = true;
            configuredPeriod = p;
            refreshCampaign();
        }));
        handler.postDelayed(deadlineTick, 30000);
    }
    private final Runnable deadlineTick = new Runnable(){
        
        public void run() {
            if (alive()) {
                refreshCampaign();
                handler.postDelayed(this, 30000);
            }
        }
    };
    
    private boolean alive() {
        return active && !isFinishing() && !isDestroyed();
    }
    
    private int dp(float n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }
    
    private int color(int id) {
        return ContextCompat.getColor(this, id);
    }
    
    private GradientDrawable bg(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    
    private TextView text(String s, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color(R.color.login_text_primary));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(dp(4), dp(5), dp(4), dp(5));
        return t;
    }
    
    private MaterialButton button(String s, Runnable action) {
        MaterialButton b = new MaterialButton(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(color(R.color.login_text_primary));
        b.setBackgroundTintList(ColorStateList.valueOf(color(R.color.calcite_orange)));
        b.setCornerRadius(dp(15));
        b.setMinHeight(dp(48));
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setOnClickListener((v)->action.run());
        return b;
    }
    
    private MaterialButton secondary(String label, Runnable action) {
        MaterialButton b = button(label, action);
        b.setBackgroundTintList(ColorStateList.valueOf(color(R.color.login_card)));
        b.setStrokeColor(ColorStateList.valueOf(color(R.color.login_line)));
        b.setStrokeWidth(dp(1));
        return b;
    }

    private void accentButton(MaterialButton b, int tint) {
        b.setBackgroundTintList(ColorStateList.valueOf(tint));
        b.setTextColor(Color.WHITE);
        b.setIconTint(ColorStateList.valueOf(Color.WHITE));
    }

    private void glyph(MaterialButton b, String kind) {
        b.setIcon(new MapGlyph(kind, Color.WHITE, dp(22)));
        b.setIconSize(dp(22));
        b.setIconPadding(dp(8));
        b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
    }

    // Self-contained vector-like icons: no additional resource files required.
    private static final class MapGlyph extends Drawable {
        private final String kind;
        private final int tint;
        private final int size;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        MapGlyph(String kind, int tint, int size) {
            this.kind = kind;
            this.tint = tint;
            this.size = size;
        }
        @Override public void draw(Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            paint.setColor(tint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if ("location".equals(kind)) {
                c.drawCircle(12, 12, 7, paint);
                c.drawLine(12, 1.5f, 12, 5, paint);
                c.drawLine(12, 19, 12, 22.5f, paint);
                c.drawLine(1.5f, 12, 5, 12, paint);
                c.drawLine(19, 12, 22.5f, 12, paint);
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 12, 2.6f, paint);
            } else if ("route".equals(kind)) {
                Path arrow = new Path();
                arrow.moveTo(3, 10); arrow.lineTo(21, 3); arrow.lineTo(14, 21);
                arrow.lineTo(11, 13); arrow.close();
                paint.setStyle(Paint.Style.FILL);
                c.drawPath(arrow, paint);
            } else if ("info".equals(kind)) {
                c.drawCircle(12, 12, 9, paint);
                c.drawLine(12, 11, 12, 17, paint);
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 7, 1, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                c.drawCircle(12, 12, 11, paint);
                paint.setColor(tint);
                c.drawCircle(12, 12, 9, paint);
                paint.setColor(Color.WHITE);
                if ("gps".equals(kind)) c.drawCircle(12, 12, 3, paint);
                else {
                    paint.setTextSize(12);
                    paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    paint.setTextAlign(Paint.Align.CENTER);
                    c.drawText(kind, 12, 16.3f, paint);
                }
            }
            c.restore();
        }
        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private void add(LinearLayout l, View v) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        if (l == panelContent && l.getChildCount() > 0) params.topMargin = dp(10);
        else if (Boolean.TRUE.equals(l.getTag()) && l.getChildCount() > 0) params.topMargin = dp(4);
        l.addView(v, params);
    }
    
    private void weight(LinearLayout l, View v) {
        l.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
    }
    
    private void routePair(LinearLayout row, View child, boolean left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMargins(left ? 0 : dp(4), 0, left ? dp(4) : 0, 0);
        row.addView(child, params);
    }

    private void card(LinearLayout l) {
        l.setPadding(dp(16), dp(13), dp(16), dp(13));
        l.setBackground(bg(color(R.color.login_card), color(R.color.login_line), 20));
        l.setElevation(dp(1));
        l.setTag(Boolean.TRUE);
    }
    
    private EditText field(String hint, int max) {
        EditText t = new EditText(this);
        t.setTextColor(color(R.color.login_text_primary));
        t.setHintTextColor(color(R.color.login_text_secondary));
        t.setHint(hint);
        t.setTextSize(15);
        t.setBackground(bg(color(R.color.login_input_fill), color(R.color.login_line), 14));
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        return t;
    }
    
    private void buildUi() {
        root = column();
        root.setId(R.id.mainRoot);
        root.setBackgroundColor(color(R.color.login_bg));
        setContentView(root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v,i)->{
            Insets s = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(s.left, s.top, s.right, s.bottom);
            return i;
        });
        // Keep the map viewport at a constant size when switching sections.
        // The full-size panel is a sibling overlay, not a change to the map layout.
        FrameLayout stage = new FrameLayout(this);
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout mapColumn = column();
        stage.addView(mapColumn, new FrameLayout.LayoutParams(-1, -1));
        searchBar = row();
        searchBar.setId(R.id.cardSearch);
        searchBar.setPadding(dp(12), dp(7), dp(12), dp(5));
        search = field("Buscar lugar o coordenadas", 180);
        search.setId(R.id.etSearch);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBar.addView(search, new LinearLayout.LayoutParams(0, dp(48), 1));
        searchBar.addView(button("Buscar", this::searchPlaces));
        add(mapColumn, searchBar);
        search.setOnEditorActionListener((v,a,event)->{
            if (a == EditorInfo.IME_ACTION_SEARCH || a == EditorInfo.IME_ACTION_DONE) {
                searchPlaces();
                return true;
            }
            return false;
        });
        body = new FrameLayout(this);
        mapColumn.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        mapView = new MapView(this);
        mapView.setId(R.id.mapView);
        mapView.setSaveEnabled(false);
        mapView.setOnTouchListener((v,event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && !locked && panelName.isEmpty()) {
                initialCenterPending = false;
                cancelCameraRestore();
            }
            return false;
        });
        mapView.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (cameraRestoreTarget != null && panelName.isEmpty() &&
                    (r-l != or-ol || b-t != ob-ot)) {
                mapView.getController().setZoom(cameraRestoreZoom);
                mapView.getController().setCenter(cameraRestoreTarget);
            }
        });
        body.addView(mapView, new FrameLayout.LayoutParams(-1, -1));
        // Keep the same cache namespace and official HTTPS endpoint. The stock
        // MAPNIK policy normalizes the user agent to packageName/versionCode;
        // use the explicitly configured, truthful Movi identification instead.
        mapView.setTileSource(new XYTileSource("Mapnik", 0, 19, 256, ".png",
                new String[]{"https://tile.openstreetmap.org/"},
                "\u00a9 OpenStreetMap contributors",
                new TileSourcePolicy(1, TileSourcePolicy.FLAG_NO_BULK
                        | TileSourcePolicy.FLAG_NO_PREVENTIVE
                        | TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL)));
        mapView.setMultiTouchControls(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.NEVER);
        mapView.setMinZoomLevel(3.0);
        mapView.setMaxZoomLevel(20.0);
        mapView.getController().setZoom(13.5);
        mapView.getController().setCenter(city);
        mapView.getOverlays().add(new MapEventsOverlay(new MapEventsReceiver(){
            
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                return false;
            }
            
            public boolean longPressHelper(GeoPoint p) {
                if (locked || picker != null || navigating) return false;
                choosePoint(p, "Punto seleccionado");
                return true;
            }
        }));
        locButton = new ImageButton(this);
        locButton.setId(R.id.fabLocation);
        locButton.setContentDescription("Mi ubicación");
        locButton.setImageDrawable(new MapGlyph("location", Color.WHITE, dp(26)));
        locButton.setScaleType(ImageView.ScaleType.CENTER);
        locButton.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF),
                bg(MAP_BLUE, 0, 28), null));
        locButton.setElevation(dp(5));
        locButton.setOnClickListener(v -> {
            initialCenterPending = false;
            withLocation(() -> {
                cancelCameraRestore();
                mapView.getController().setZoom(16.0);
                mapView.getController().animateTo(gpsPoint());
            });
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.TOP | Gravity.END);
        lp.setMargins(dp(12), dp(36), dp(12), 0);
        body.addView(locButton, lp);
        crosshair = text("\u271b", 42, true);
        crosshair.setTextColor(color(R.color.calcite_orange));
        crosshair.setGravity(Gravity.CENTER);
        body.addView(crosshair, new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER));
        crosshair.setVisibility(View.GONE);
        routeCard = column();
        card(routeCard);
        routeCard.setElevation(dp(5));
        routeStatus = text("Selecciona origen y destino", 14, true);
        LinearLayout routeHeader = row();
        routeHeader.addView(routeStatus, new LinearLayout.LayoutParams(0, -2, 1));
        routeCollapse = secondary("Ocultar", () -> {
            routeExpanded = false;
            updateRouteUi();
        });
        routeHeader.addView(routeCollapse, new LinearLayout.LayoutParams(-2, -2));
        add(routeCard, routeHeader);
        LinearLayout p = row();
        originButton = button("Origen A", ()->chooseEndpoint(true));
        destinationButton = button("Destino B", ()->chooseEndpoint(false));
        routePair(p, originButton, true);
        routePair(p, destinationButton, false);
        add(routeCard, p);
        calculateButton = button("Calcular ruta", this::calculate);
        accentButton(calculateButton, ROUTE_TEAL);
        glyph(calculateButton, "route");
        add(routeCard, calculateButton);
        LinearLayout actions = row();
        infoButton = button("Informaci\u00f3n", this::routeInfo);
        accentButton(infoButton, MAP_BLUE);
        glyph(infoButton, "info");
        startButton = button("Iniciar ruta", this::startRoute);
        routePair(actions, infoButton, true);
        routePair(actions, startButton, false);
        add(routeCard, actions);
        LinearLayout during = row();
        quickButton = button("Reporte r\u00e1pido", this::quickReport);
        stopButton = button("Finalizar ruta", this::resetRoute);
        accentButton(stopButton, MUTED_RED);
        routePair(during, quickButton, true);
        routePair(during, stopButton, false);
        add(routeCard, during);
        cancelRouteButton = secondary("Cancelar ruta", this::resetRoute);
        cancelRouteButton.setTextColor(MUTED_RED);
        add(routeCard, cancelRouteButton);
        FrameLayout.LayoutParams bottom = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        bottom.setMargins(dp(10), 0, dp(10), dp(10));
        body.addView(routeCard, bottom);
        routeToggle = button("Crear ruta", () -> {
            routeExpanded = true;
            updateRouteUi();
        });
        accentButton(routeToggle, ROUTE_TEAL);
        glyph(routeToggle, "route");
        routeToggle.setElevation(dp(5));
        FrameLayout.LayoutParams toggleParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.END);
        toggleParams.setMargins(dp(10), 0, dp(10), dp(10));
        body.addView(routeToggle, toggleParams);
        pickerCard = column();
        card(pickerCard);
        pickerCard.setElevation(dp(5));
        add(pickerCard, text("Mueve el mapa y fija la ubicaci\u00f3n en la cruceta", 14, true));
        LinearLayout pb = row();
        weight(pb, secondary("Cancelar", this::cancelPicker));
        weight(pb, button("Fijar ubicaci\u00f3n", ()->{
            java.util.function.Consumer<GeoPoint> c = picker;
            GeoPoint pnt = center();
            cancelPicker();
            if (c != null) c.accept(pnt);
        }));
        add(pickerCard, pb);
        body.addView(pickerCard, new FrameLayout.LayoutParams(bottom));
        pickerCard.setVisibility(View.GONE);
        mapCredit = text("\u00a9 OpenStreetMap contributors \u00b7 Rutas OSRM", 10, false);
        mapCredit.setBackgroundColor(color(R.color.login_card));
        mapCredit.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        body.addView(mapCredit, cp);
        mapCredit.setOnClickListener((v)->new MoviDialog(this).setTitle("Fuentes del mapa").setMessage("OpenStreetMap: https://www.openstreetmap.org/copyright\nOSRM: https://project-osrm.org/\nB\u00fasqueda: servicio de geocodificaci\u00f3n de Android.").setPositiveButton("Cerrar", null).show());
        panel = new ScrollView(this);
        panel.setFillViewport(true);
        panel.setClickable(true);
        panel.setElevation(dp(12));
        panel.setBackgroundColor(color(R.color.login_bg));
        panelContent = column();
        panelContent.setPadding(dp(16), dp(12), dp(16), dp(18));
        panel.addView(panelContent);
        stage.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        panel.setVisibility(View.VISIBLE);
        nav = row();
        nav.setId(R.id.cardBottomMenu);
        nav.setPadding(dp(10), dp(3), dp(10), dp(4));
        nav.setBackgroundColor(color(R.color.login_card));
        nav.setElevation(dp(4));
        navItem("Men\u00fa", R.drawable.bars, this::menu);
        navItem("Home", R.drawable.home, this::home);
        navItem("Avisos", R.drawable.bell, this::notifications);
        add(root, nav);
        showPanel("Cargando Movi");
        add(panelContent, text("Comprobando cuenta y encuesta\u2026", 16, false));
        updateRouteUi();
    }
    
    private void navItem(String name, int icon, Runnable r) {
        LinearLayout group = column();
        group.setGravity(Gravity.CENTER);
        ImageButton b = new ImageButton(this);
        b.setId(name.equals("Men\u00fa") ? R.id.btnMenuBars : name.equals("Home") ? R.id.btnMenuHome : R.id.btnMenuBell);
        b.setImageResource(icon);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setPadding(dp(12), dp(9), dp(12), dp(9));
        b.setContentDescription(name);
        group.addView(b, new LinearLayout.LayoutParams(dp(50), dp(44)));
        TextView label = text(name, 12, true);
        label.setGravity(Gravity.CENTER);
        group.addView(label);
        b.setOnClickListener((v)->r.run());
        group.setOnClickListener((v)->r.run());
        LinearLayout.LayoutParams item = new LinearLayout.LayoutParams(0, -2, 1);
        item.setMargins(dp(3), 0, dp(3), 0);
        nav.addView(group, item);
        navGroups.add(group);
    }
    
    private void showPanel(String title) {
        View focused = getCurrentFocus();
        if (focused != null) {
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
        if (panelName.isEmpty() && mapView != null && panel.getVisibility() == View.GONE) {
            mapView.getController().stopAnimation(false);
            sectionCamera = center();
            sectionZoom = mapView.getZoomLevelDouble();
            cancelCameraRestore();
            gpsAction = null;
        }
        panelName = title;
        // A section change cancels point picking, not the existing route.
        picker = null;
        panelContent.removeAllViews();
        LinearLayout hero = column();
        hero.setPadding(dp(18), dp(16), dp(18), dp(18));
        hero.setBackground(bg(color(R.color.login_hero_dark), 0, 24));
        TextView brand = text("MOVI  /  HERMOSILLO", 11, true);
        brand.setTextColor(color(R.color.calcite_peach));
        add(hero, brand);
        TextView h = text(title, 25, true);
        h.setTextColor(Color.WHITE);
        add(hero, h);
        add(panelContent, hero);
        panel.setVisibility(View.VISIBLE);
        panel.scrollTo(0, 0);
        panel.post(() -> {
            if (title.equals(panelName)) panel.scrollTo(0, 0);
        });
        searchBar.setVisibility(View.INVISIBLE);
        updateNavSelection();
        updateRouteUi();
    }
    
    private void showMap() {
        if (locked) {
            showGate();
            return;
        }
        panelName = "";
        panel.setVisibility(View.GONE);
        searchBar.setVisibility(View.VISIBLE);
        restoreSectionCamera();
        updateNavSelection();
        updateRouteUi();
        mapView.invalidate();
        maybeCenterAtStartup();
    }
    
    private void cancelCameraRestore() {
        cameraRestoreTarget = null;
        cameraRestoreVersion++;
    }

    private void restoreSectionCamera() {
        if (sectionCamera == null) return;
        cameraRestoreTarget = sectionCamera;
        cameraRestoreZoom = sectionZoom;
        sectionCamera = null;
        final int version = ++cameraRestoreVersion;
        mapView.getController().setZoom(cameraRestoreZoom);
        mapView.getController().setCenter(cameraRestoreTarget);
        // Also cover an IME resize in flight after leaving a form.
        // Never override an intentional pan, zoom, search or GPS recenter.
        handler.postDelayed(() -> {
            if (version == cameraRestoreVersion) cameraRestoreTarget = null;
        }, 700);
    }

    private void updateNavSelection() {
        int selected = panelName.isEmpty() ? 1 :
                ("Notificaciones".equals(panelName) || "Responder encuesta".equals(panelName) || "Encuesta trimestral".equals(panelName)) ? 2 : 0;
        for (int i = 0; i < navGroups.size(); i++) {
            LinearLayout item = navGroups.get(i);
            boolean current = i == selected;
            item.setBackground(current ? bg(color(R.color.login_accent_soft), 0, 18) : null);
            item.setSelected(current);
        }
    }

    private void home() {
        gpsAction = null;
        if (locked) {
            showGate();
            return;
        }
        cancelPicker();
        showMap();
    }
    
    private void showGate() {
        showPanel("Encuesta trimestral");
        if (!profileReady || !configReady || !surveyChecked) {
            add(panelContent, text("Comprobando acceso. Revisa la conexi\u00f3n si no termina.", 16, false));
        } else {
            add(panelContent, text("El plazo de 15 d\u00edas h\u00e1biles termin\u00f3. Responde la encuesta para continuar.", 16, false));
            add(panelContent, button("Responder encuesta", this::survey));
        }
        add(panelContent, button("Cerrar sesi\u00f3n", this::confirmLogout));
    }
    
    private void watchSurvey() {
        if (answerListener != null) {
            answerListener.remove();
            answerListener = null;
        }
        if (zoneListener != null) {
            zoneListener.remove();
            zoneListener = null;
        }
        zones.clear();
        surveyAnswered = false;
        surveyChecked = period == null;
        if (!Objects.equals(answerPeriod, period)) {
            Arrays.fill(answers, 0);
            answerPeriod = period;
        }
        if (period != null) {
            String observed = period;
            answerListener = MoviSurvey.response(db, period, uid).addSnapshotListener(MetadataChanges.INCLUDE, (s,e)->{
                if (!alive() || !Objects.equals(period, observed)) return;
                if (e != null) {
                    surveyChecked = false;
                    evaluateGate();
                    showError("No se pudo consultar tu respuesta", e);
                    return;
                }
                if (s == null || (s.getMetadata().isFromCache() && !surveyChecked)) return;
                surveyChecked = true;
                surveyAnswered = s.exists() && !s.getMetadata().hasPendingWrites();
                evaluateGate();
            });
        }
        evaluateGate();
    }
    
    private void refreshCampaign() {
        if (!configReady) {
            evaluateGate();
            return;
        }
        MoviSurvey.Campaign c = MoviSurvey.campaign(configuredPeriod, configuredStart, configuredDeadline, new Date());
        String p = c == null ? null : c.period;
        surveyStart = c == null ? null : c.start;
        surveyDeadline = c == null ? null : c.deadline;
        if (!Objects.equals(period, p) || !surveyChecked && answerListener == null) {
            period = p;
            watchSurvey();
        } else evaluateGate();
    }
    
    private String deadlineLabel() {
        DateFormat format = DateFormat.getDateInstance(DateFormat.LONG, new Locale("es", "MX"));
        format.setTimeZone(MoviSurvey.HERMOSILLO);
        return format.format(new Date(surveyDeadline.toDate().getTime() - 1));
    }
    
    private boolean campaignOpen() {
        return period != null && surveyStart != null && new Date().compareTo(surveyStart.toDate()) >= 0;
    }
    
    private void evaluateGate() {
        if (!alive()) return;
        boolean was = locked;
        locked = !profileReady || !configReady || !surveyChecked || (campaignOpen() && !surveyAnswered && surveyDeadline != null && new Date().compareTo(surveyDeadline.toDate()) >= 0);
        if (locked) {
            if (picker != null) cancelPicker();
            if (dataStarted) stopData();
            if (navigating) resetRoute();
            if (!"Responder encuesta".equals(panelName) || !surveyChecked) {
                if (!was || panelName.isEmpty() || "Cargando Movi".equals(panelName) || "Encuesta trimestral".equals(panelName) || !configReady || !profileReady) showGate();
            }
        } else {
            if (!dataStarted) startData();
            if (was && (!"Responder encuesta".equals(panelName) || surveyAnswered)) showMap();
        }
        if (restoreSurvey && profileReady && configReady && surveyChecked) {
            restoreSurvey = false;
            if (campaignOpen() && !surveyAnswered) survey();
        }
        updateRouteUi();
        if (!locked && period != null && zoneListener == null) {
            String observed = period;
            zoneListener = db.collection("encuestas").document(period).collection("zonas").limit(MAX_DOCS).addSnapshotListener((s,e)->{
                if (!alive() || locked || !Objects.equals(observed, period)) return;
                if (e == null && s != null) {
                    zones.clear();
                    zones.addAll(s.getDocuments());
                    if (BuildConfig.DEBUG) {
                        android.util.Log.i("MOVI_HEAT", "Periodo=" + observed + " zonas=" + zones.size()
                                + " cache=" + s.getMetadata().isFromCache());
                        for (DocumentSnapshot z : zones) {
                            android.util.Log.i("MOVI_HEAT", "Zona=" + z.getId()
                                    + " respuestas=" + MoviSurvey.num(z, "cantidad")
                                    + " sumas=" + MoviSurvey.num(z, "inseguridad") + ","
                                    + MoviSurvey.num(z, "vialidad") + ","
                                    + MoviSurvey.num(z, "iluminacion") + ","
                                    + MoviSurvey.num(z, "limpieza"));
                        }
                    }
                    renderMap();
                } else if (e != null) {
                    android.util.Log.w("MOVI_HEAT", "Error al leer zonas de " + observed, e);
                    showError("No se pudo cargar el mapa de calor", e);
                }
            });
        }
    }
    private final List<ListenerRegistration> dataListeners = new ArrayList<>();
    
    private void startData() {
        dataStarted = true;
        listen(db.collection("reportes").whereEqualTo("estado", "aprobado").limit(MAX_DOCS), approved, "reportes aprobados", ()->{
            approvedReady = true;
            refreshRouteChoice();
            renderMap();
        });
        listen(db.collection("reportes").whereEqualTo("autorUid", uid).limit(MAX_DOCS), own, "reportes propios", this::renderMap);
        listen(db.collection("noticias").limit(MAX_DOCS), news, "noticias", ()->{
            renderMap();
            if ("Portal de noticias".equals(panelName)) newsPanel();
        });
    }
    
    private void listen(Query query, List<DocumentSnapshot> list, String name, Runnable action) {
        dataListeners.add(query.addSnapshotListener(MetadataChanges.INCLUDE, (s,e)->{
            if (!alive() || locked) return;
            if (e != null) {
                showError("No se pudieron cargar " + name, e);
                return;
            }
            if (s != null) {
                if (list == approved) approvedFromCache = s.getMetadata().isFromCache();
                list.clear();
                list.addAll(s.getDocuments());
                action.run();
            }
        }));
    }
    
    private void stopData() {
        for (ListenerRegistration r : dataListeners) r.remove();
        dataListeners.clear();
        if (zoneListener != null) {
            zoneListener.remove();
            zoneListener = null;
        }
        dataStarted = false;
        approvedReady = false;
        approvedFromCache = true;
        approved.clear();
        own.clear();
        news.clear();
        zones.clear();
        renderMap();
    }
    
    private void menu() {
        if (locked) {
            showGate();
            return;
        }
        if (picker != null) cancelPicker();
        showPanel("Men\u00fa de opciones");
        LinearLayout filterCard = column();
        card(filterCard);
        add(filterCard, text("Filtros del mapa", 19, true));
        for (int i = 0; i < FILTERS.length; i++) {
            final int idx = i;
            Switch sw = new Switch(this);
            sw.setText(FILTERS[i]);
            sw.setTextColor(color(R.color.login_text_primary));
            sw.setMinHeight(dp(48));
            sw.setChecked(filters[i]);
            sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{ROUTE_TEAL, 0xFF969A9E}));
            sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{0xFFA8D4CD, 0xFFE4DED8}));
            sw.setOnCheckedChangeListener((v,c)->{
                filters[idx] = c;
                renderMap();
            });
            add(filterCard, sw);
        }
        add(filterCard, text("Mapa de calor: verde, amarillo y rojo representan intensidad creciente de percepci\u00f3n; no una garant\u00eda de seguridad.", 12, false));
        add(filterCard, text("Las zonas son aproximadas; con pocas encuestas la intensidad real es baja. Sin respuestas o con puntuaci\u00f3n cero no se dibuja calor.", 12, false));
        add(filterCard, secondary("Ver zona encuestada", this::focusSurveyZone));
        add(panelContent, filterCard);
        LinearLayout options = column();
        card(options);
        add(options, text("Ventanas adicionales", 19, true));
        if (driver()) {
            add(options, button("Reportar", this::chooseReportLocation));
        }
        add(options, secondary("Portal de noticias", this::newsPanel));
        add(options, secondary("Analíticas", this::analytics));
        if ("verificador".equals(role)) add(options, button("Revisar reportes", this::review));
        add(panelContent, options);
        MaterialButton exit = secondary("Cerrar sesión", this::confirmLogout);
        exit.setTextColor(MUTED_RED);
        add(panelContent, exit);
    }
    
    private boolean driver() {
        return "regular".equals(role) || "premium".equals(role);
    }
    
    private GeoPoint center() {
        return new GeoPoint(mapView.getMapCenter().getLatitude(), mapView.getMapCenter().getLongitude());
    }
    
    private void pickPoint(java.util.function.Consumer<GeoPoint> c) {
        if (locked) return;
        initialCenterPending = false;
        showMap();
        picker = c;
        updateRouteUi();
    }
    
    private void cancelPicker() {
        picker = null;
        if (crosshair != null) updateRouteUi();
    }
    
    private static boolean valid(GeoPoint p) {
        return p != null && Double.isFinite(p.getLatitude()) && Double.isFinite(p.getLongitude()) && Math.abs(p.getLatitude()) <= 90 && Math.abs(p.getLongitude()) <= 180;
    }
    
    private static String coordinates(GeoPoint p) {
        return String.format(Locale.US, "%.5f, %.5f", p.getLatitude(), p.getLongitude());
    }
    
    private static GeoPoint point(DocumentSnapshot s) {
        Double a = s.getDouble("latitud");
        Double b = s.getDouble("longitud");
        if (a == null || b == null) return null;
        GeoPoint p = new GeoPoint(a, b);
        return valid(p) ? p : null;
    }
    
    private String str(DocumentSnapshot s, String k) {
        String v = s.getString(k);
        return v == null ? "" : v;
    }
    
    private String date(DocumentSnapshot s, String k) {
        Timestamp t = s.getTimestamp(k);
        return t == null ? "Pendiente de sincronizaci\u00f3n" : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, new Locale("es", "MX")).format(t.toDate());
    }
    
    private static String typeLabel(String t) {
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(t)) return LABELS[i];
        return t;
    }
    
    private void renderMap() {
        if (mapView == null) return;
        mapView.getOverlays().removeAll(layers);
        layers.clear();
        gpsMarker = null;
        if (!locked) {
            for (DocumentSnapshot z : zones) {
                long row = MoviSurvey.num(z, "fila");
                long col = MoviSurvey.num(z, "columna");
                long n = MoviSurvey.num(z, "cantidad");
                if (n <= 0) continue;
                GeoPoint p = MoviSurvey.center(row, col);
                if (!valid(p)) continue;
                for (int g = 0; g < 4; g++) {
                    if (!filters[g + 2]) continue;
                    double intensity = surveyIntensity(z, g);
                    if (intensity <= 0) continue;
                    double radius = 100 + 250 * intensity;
                    int base = intensity < 0.33 ? 0xFF269B50 : intensity < 0.66 ? 0xFFE6B800 : 0xFFD93030;
                    String detail = String.format(Locale.US, "\u00cdndice de percepci\u00f3n: %.1f%% \u00b7 %d respuestas", intensity * 100, n);
                    // Concentric translucent bands make low positive values visible without
                    // changing the index, the geographic radius or the zero-data semantics.
                    drawHeatBand(p, radius, base, 48 + (int)(intensity * 24), g, detail);
                    drawHeatBand(p, radius * 0.72, base, 65 + (int)(intensity * 25), g, detail);
                    drawHeatBand(p, radius * 0.42, base, 92 + (int)(intensity * 35), g, detail);
                }
            }
            if (chosen != null) {
                if (baseline != null && baseline != chosen) drawLine(baseline, -7695720, 5);
                if (recommended != null && recommended != chosen && recommended != baseline) drawLine(recommended, -7695720, 5);
                drawLine(chosen, -14588251, 7);
            }
            for (DocumentSnapshot s : approved) addIncident(s, false);
            for (DocumentSnapshot s : own) if ("pendiente".equals(str(s, "estado")) && Boolean.TRUE.equals(s.getBoolean("rapido"))) addIncident(s, true);
            if (filters[0]) for (DocumentSnapshot s : news) {
                GeoPoint p = point(s);
                if (p != null) marker(p, MarkerType.NOTICIA, str(s, "titulo"), date(s, "fechaPublicacion") + "\n" + str(s, "resumen"));
            }
            if (origin != null) plainMarker(origin, "A \u00b7 Origen");
            if (destination != null) plainMarker(destination, "B \u00b7 Destino");
            updateGpsMarker();
        }
        mapView.invalidate();
    }
    
    private double surveyIntensity(DocumentSnapshot z, int g) {
        double sum = MoviSurvey.num(z, MoviSurvey.SUMS[g]);
        return Math.max(0, Math.min(1, sum / (MoviSurvey.LENGTHS[g] * 4.0 * 61.0)));
    }

    private void drawHeatBand(GeoPoint p, double radius, int base, int alpha, int group, String detail) {
        Polygon poly = new Polygon(mapView);
        List<GeoPoint> ring = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            double theta = i * Math.PI * 2 / 48;
            ring.add(new GeoPoint(p.getLatitude() + Math.cos(theta) * radius / 111320,
                    p.getLongitude() + Math.sin(theta) * radius / (111320 * Math.cos(Math.toRadians(p.getLatitude())))));
        }
        poly.setPoints(ring);
        poly.getFillPaint().setColor((alpha << 24) | (base & 0x00FFFFFF));
        poly.getOutlinePaint().setColor(Color.TRANSPARENT);
        poly.setTitle(MoviSurvey.CATEGORIES[group]);
        poly.setSnippet(detail);
        layer(poly);
    }

    private void focusSurveyZone() {
        if (locked) return;
        if (navigating) {
            message("Finaliza la navegaci\u00f3n para consultar las zonas de la encuesta.");
            return;
        }
        if (zones.isEmpty()) {
            message("No hay zonas encuestadas cargadas para este periodo. Comprueba la conexi\u00f3n y vuelve a abrir Movi.");
            return;
        }
        boolean enabled = false;
        for (int g = 0; g < 4; g++) enabled |= filters[g + 2];
        if (!enabled) {
            message("Activa al menos uno de los cuatro filtros de percepci\u00f3n.");
            return;
        }
        GeoPoint nearest = null;
        double best = Double.POSITIVE_INFINITY;
        GeoPoint from = sectionCamera != null ? sectionCamera : center();
        for (DocumentSnapshot z : zones) {
            if (MoviSurvey.num(z, "cantidad") <= 0) continue;
            boolean positive = false;
            for (int g = 0; g < 4; g++) positive |= filters[g + 2] && surveyIntensity(z, g) > 0;
            if (!positive) continue;
            GeoPoint p = MoviSurvey.center(MoviSurvey.num(z, "fila"), MoviSurvey.num(z, "columna"));
            if (!valid(p) || !inCity(p)) continue;
            double distance = from.distanceToAsDouble(p);
            if (distance < best) { best = distance; nearest = p; }
        }
        if (nearest == null) {
            message("Las categor\u00edas activas no tienen puntuaciones positivas en las zonas cargadas. Prueba otro filtro.");
            return;
        }
        initialCenterPending = false;
        gpsAction = null;
        showMap();
        cancelCameraRestore();
        mapView.getController().stopAnimation(false);
        mapView.getController().setZoom(17.0);
        mapView.getController().setCenter(nearest);
        renderMap();
    }

    private void layer(Overlay o) {
        layers.add(o);
        mapView.getOverlays().add(o);
    }
    
    private void drawLine(MoviRoutes.Route r, int c, int w) {
        Polyline l = new Polyline(mapView);
        l.setPoints(r.points);
        l.getOutlinePaint().setColor(c);
        l.getOutlinePaint().setStrokeWidth(dp(w));
        layer(l);
    }
    
    private void updateGpsMarker() {
        if (mapView == null) return;
        if (locked || !freshLocation()) {
            if (gpsMarker != null) {
                mapView.getOverlays().remove(gpsMarker);
                layers.remove(gpsMarker);
                gpsMarker = null;
            }
            mapView.invalidate();
            return;
        }
        if (gpsMarker == null) {
            gpsMarker = new Marker(mapView);
            gpsMarker.setTitle("Tu ubicaci\u00f3n actual");
            gpsMarker.setIcon(new MapGlyph("gps", MAP_BLUE, dp(22)));
            gpsMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            layer(gpsMarker);
        }
        gpsMarker.setPosition(gpsPoint());
        mapView.invalidate();
    }
    
    private void plainMarker(GeoPoint p, String t) {
        Marker m = new Marker(mapView);
        m.setPosition(p);
        m.setTitle(t);
        boolean start = t.startsWith("A");
        m.setIcon(new MapGlyph(start ? "A" : "B", start ? ROUTE_TEAL : MAP_BLUE, dp(27)));
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        layer(m);
    }
    
    private void addIncident(DocumentSnapshot s, boolean isPending) {
        String type = str(s, "tipo");
        if (type.startsWith("BACHE") ? !filters[1] : !filters[3]) return;
        GeoPoint p = point(s);
        if (p == null) return;
        try {
            MarkerType m = MarkerType.valueOf(type);
            String desc = typeLabel(type) + "\n" + coordinates(p) + "\n" + str(s, "descripcion") + "\n" + date(s, s.getTimestamp("fechaReporte") == null ? "fechaCreacion" : "fechaReporte");
            if (isPending) desc = "Pendiente de verificaci\u00f3n (solo t\u00fa)\n" + desc;
            marker(p, m, (isPending ? "Pendiente \u00b7 " : "") + str(s, "titulo"), desc);
        } catch (IllegalArgumentException ignored) {
        }
    }
    
    private void marker(GeoPoint p, MarkerType type, String title, String details) {
        Marker m = new Marker(mapView);
        m.setPosition(p);
        m.setIcon(MarkerIconFactory.create(this, type));
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        m.setTitle(title);
        m.setOnMarkerClickListener((marker,map)->{
            if (picker != null) return false;
            showMarkerDetails(type, title, details);
            return true;
        });
        layer(m);
    }
    
    private void chooseReportLocation() {
        if (locked || !driver()) return;
        showChoices("Ubicación del reporte", "¿Dónde ocurrió el incidente?",
                new String[]{"Ubicación actual", "Elegir punto en el mapa"}, i -> {
            if (i == 0) withLocation(()->reportForm(gpsPoint())); else pickPoint(this::reportForm);
        }, "Cancelar");
    }
    
    private static boolean inCity(GeoPoint p) {
        return valid(p) && p.getLatitude() >= 28.8 && p.getLatitude() <= 29.4 && p.getLongitude() >= -111.3 && p.getLongitude() <= -110.6;
    }
    
    private void reportForm(GeoPoint p) {
        if (locked || !driver()) return;
        if (!inCity(p)) {
            message("Selecciona una ubicaci\u00f3n dentro del \u00e1rea de Hermosillo.");
            return;
        }
        showPanel("Reportar incidente");
        LinearLayout form = column();
        card(form);
        add(form, text("Ubicación seleccionada", 17, true));
        add(form, text(coordinates(p), 14, false));
        add(form, text("Tipo de incidente", 14, true));
        Spinner type = new Spinner(this);
        type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, LABELS));
        type.setPadding(dp(12), dp(10), dp(12), dp(10));
        add(form, type);
        EditText title = field("T\u00edtulo", 100);
        EditText desc = field("Descripci\u00f3n de la afectaci\u00f3n vial", 1000);
        desc.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        desc.setMinLines(3);
        add(form, text("Título", 14, true));
        add(form, title);
        add(form, text("Descripción", 14, true));
        add(form, desc);
        add(panelContent, form);
        MaterialButton send = button("Enviar reporte", ()->{
        });
        send.setOnClickListener((v)->{
            String t = title.getText().toString().trim();
            String d = desc.getText().toString().trim();
            if (d.isEmpty()) {
                desc.setError("Describe el incidente");
                return;
            }
            int pos = type.getSelectedItemPosition();
            send.setEnabled(false);
            saveReport(p, pos, t.isEmpty() ? LABELS[pos] : t, d, false, send);
            showMap();
        });
        add(panelContent, send);
        add(panelContent, secondary("Cancelar", this::home));
    }
    
    private void saveReport(GeoPoint p, int type, String title, String desc, boolean fast, View control) {
        if (locked || !driver()) return;
        if (!inCity(p)) {
            message("El reporte debe ubicarse en el \u00e1rea de Hermosillo.");
            return;
        }
        java.util.Map<String, Object> data = new HashMap<>();
        data.put("autorUid", uid);
        data.put("tipo", TYPES[type]);
        data.put("titulo", title);
        data.put("descripcion", desc);
        data.put("latitud", p.getLatitude());
        data.put("longitud", p.getLongitude());
        data.put("estado", "pendiente");
        data.put("fechaCreacion", FieldValue.serverTimestamp());
        data.put("fechaReporte", new Timestamp(new Date()));
        data.put("prioridad", "premium".equals(role));
        data.put("rapido", fast);
        db.collection("reportes").document().set(data).addOnSuccessListener((v)->{
            if (alive()) toast("Reporte recibido; pendiente de revisi\u00f3n.");
        }).addOnFailureListener((e)->{
            if (alive()) {
                if (control != null) control.setEnabled(true);
                showError("No se pudo guardar el reporte", e);
            }
        });
        toast("Reporte en cola de sincronizaci\u00f3n");
    }
    
    private void quickReport() {
        if (locked || !driver() || !navigating) return;
        if (!freshLocation()) {
            message("Ubicaci\u00f3n GPS no disponible. Det\u00e9n el veh\u00edculo y espera una ubicaci\u00f3n v\u00e1lida.");
            return;
        }
        GeoPoint p = gpsPoint();
        showChoices("Reporte rápido", "Solo si estás detenido o eres acompañante.", LABELS,
                i -> saveReport(p, i, LABELS[i], "Reporte rápido de " + LABELS[i], true, null), "Cancelar");
    }
    
    private void review() {
        if (locked || !"verificador".equals(role)) return;
        showPanel("Revisar reportes");
        add(panelContent, text("Cargando pendientes\u2026", 15, false));
        db.collection("reportes").whereEqualTo("estado", "pendiente").limit(MAX_DOCS).get(Source.SERVER).addOnSuccessListener((s)->{
            if (!alive() || !"Revisar reportes".equals(panelName)) return;
            pending.clear();
            pending.addAll(s.getDocuments());
            pending.sort((a,b)->{
                int cmp = Boolean.compare(Boolean.TRUE.equals(b.getBoolean("prioridad")), Boolean.TRUE.equals(a.getBoolean("prioridad")));
                return cmp != 0 ? cmp : Long.compare(time(a, "fechaCreacion"), time(b, "fechaCreacion"));
            });
            showPanel("Revisar reportes");
            if (pending.isEmpty()) add(panelContent, text("No hay reportes pendientes.", 16, false));
            for (DocumentSnapshot r : pending) {
                LinearLayout c = column();
                card(c);
                add(c, text((Boolean.TRUE.equals(r.getBoolean("prioridad")) ? "Premium \u00b7 " : "") + typeLabel(str(r, "tipo")), 17, true));
                GeoPoint p = point(r);
                add(c, text(str(r, "titulo") + "\n" + str(r, "descripcion") + "\n" + (p == null ? "Ubicaci\u00f3n inv\u00e1lida" : coordinates(p)) + "\n" + date(r, r.getTimestamp("fechaReporte") == null ? "fechaCreacion" : "fechaReporte"), 14, false));
                if (!uid.equals(str(r, "autorUid"))) {
                    LinearLayout buttons = row();
                    MaterialButton approve = button("Aprobar", ()->reviewAction(r, "aprobado"));
                    accentButton(approve, ROUTE_TEAL);
                    MaterialButton reject = secondary("Rechazar", ()->reviewAction(r, "rechazado"));
                    reject.setTextColor(MUTED_RED);
                    routePair(buttons, approve, true);
                    routePair(buttons, reject, false);
                    add(c, buttons);
                }
                add(panelContent, c);
            }
        }).addOnFailureListener((e)->showError("No se pudieron consultar los pendientes", e));
    }
    
    private void reviewAction(DocumentSnapshot r, String state) {
        new MoviDialog(this).setTitle("Confirmar revisi\u00f3n").setMessage("\u00bfMarcar el reporte como " + state + "?").setNegativeButton("Cancelar", null).setPositiveButton("Confirmar", (d,w)->r.getReference().update("estado", state, "verificadorUid", uid, "fechaRevision", FieldValue.serverTimestamp()).addOnSuccessListener((v)->{
            toast("Revisi\u00f3n guardada");
            review();
        }).addOnFailureListener((e)->showError("No se pudo revisar el reporte", e))).show();
    }
    
    private void newsPanel() {
        if (locked) return;
        showPanel("Portal de noticias");
        if ("periodista".equals(role)) add(panelContent, button("Publicar noticia", ()->pickPoint(this::newsForm)));
        List<DocumentSnapshot> ordered = new ArrayList<>(news);
        ordered.sort((a,b)->Long.compare(time(b, "fechaPublicacion"), time(a, "fechaPublicacion")));
        if (ordered.isEmpty()) add(panelContent, text("No hay noticias publicadas.", 16, false));
        for (DocumentSnapshot n : ordered) {
            LinearLayout c = column();
            card(c);
            add(c, text(str(n, "titulo"), 19, true));
            add(c, text(date(n, "fechaPublicacion"), 12, false));
            add(c, text(str(n, "resumen"), 15, false));
            GeoPoint p = point(n);
            if (p != null) add(c, button("Ver ubicaci\u00f3n", ()->{
                initialCenterPending = false;
                showMap();
                cancelCameraRestore();
                mapView.getController().animateTo(p);
                mapView.getController().setZoom(16.0);
            }));
            add(panelContent, c);
        }
    }
    
    private void newsForm(GeoPoint p) {
        if (locked || !"periodista".equals(role)) return;
        if (!inCity(p)) {
            message("Selecciona una ubicaci\u00f3n dentro del \u00e1rea de Hermosillo.");
            return;
        }
        showPanel("Publicar noticia");
        LinearLayout form = column();
        card(form);
        add(form, text("Ubicación seleccionada", 17, true));
        add(form, text(coordinates(p), 14, false));
        EditText title = field("T\u00edtulo de la noticia", 120);
        EditText summary = field("Resumen de la noticia", 3000);
        summary.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        summary.setMinLines(5);
        add(form, text("Título", 14, true));
        add(form, title);
        add(form, text("Resumen", 14, true));
        add(form, summary);
        add(panelContent, form);
        MaterialButton publish = button("Publicar", ()->{
        });
        publish.setOnClickListener((v)->{
            String t = title.getText().toString().trim();
            String s = summary.getText().toString().trim();
            if (t.isEmpty() || s.isEmpty()) {
                message("Completa t\u00edtulo y resumen");
                return;
            }
            publish.setEnabled(false);
            java.util.Map<String, Object> d = new HashMap<>();
            d.put("autorUid", uid);
            d.put("titulo", t);
            d.put("resumen", s);
            d.put("latitud", p.getLatitude());
            d.put("longitud", p.getLongitude());
            d.put("fechaPublicacion", FieldValue.serverTimestamp());
            db.collection("noticias").add(d).addOnSuccessListener((x)->{
                if (alive()) {
                    toast("Noticia publicada");
                    newsPanel();
                }
            }).addOnFailureListener((e)->{
                publish.setEnabled(true);
                showError("No se pudo publicar", e);
            });
        });
        add(panelContent, publish);
        add(panelContent, secondary("Cancelar", this::newsPanel));
    }
    
    private static long time(DocumentSnapshot d, String field) {
        Timestamp t = "fechaCreacion".equals(field) ? d.getTimestamp("fechaReporte") : null;
        if (t == null) t = d.getTimestamp(field);
        return t == null ? 0 : t.toDate().getTime();
    }
    
    private long monthStart(int delta) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("America/Hermosillo"));
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.MONTH, delta);
        return c.getTimeInMillis();
    }
    
    private int[][] counts() {
        int[][] n = new int[2][5];
        long current = monthStart(0);
        long prev = monthStart(-1);
        for (DocumentSnapshot d : approved) {
            long t = time(d, "fechaCreacion");
            if (t < prev) continue;
            int m = t >= current ? 0 : 1;
            for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(str(d, "tipo"))) n[m][i]++;
        }
        return n;
    }
    
    private void analytics() {
        if (locked) return;
        showPanel("Anal\u00edticas");
        add(panelContent, text("Reportes aprobados \u00b7 mes actual y anterior", 17, true));
        if (!approvedReady) {
            add(panelContent, text("Los datos a\u00fan no se han cargado.", 15, false));
            return;
        }
        if (approvedFromCache) add(panelContent, text("Datos en cach\u00e9; falta confirmar su actualizaci\u00f3n.", 13, false));
        int[][] n = counts();
        int max = 1;
        for (int[] a : n) for (int v : a) max = Math.max(max, v);
        for (int i = 0; i < TYPES.length; i++) {
            LinearLayout metric = column();
            card(metric);
            add(metric, text(LABELS[i], 16, true));
            bar(metric, n[0][i], max, color(R.color.calcite_orange), "Actual");
            bar(metric, n[1][i], max, 0xFF8A949C, "Anterior");
            add(panelContent, metric);
        }
        java.util.Map<String, Integer> cells = new HashMap<>();
        java.util.Map<String, GeoPoint> centers = new HashMap<>();
        for (DocumentSnapshot d : approved) if ("CHOQUE".equals(str(d, "tipo")) && time(d, "fechaCreacion") >= monthStart(0)) {
            GeoPoint p = point(d);
            if (p != null) {
                MoviSurvey.Zone z = new MoviSurvey.Zone(p);
                cells.put(z.id, cells.getOrDefault(z.id, 0) + 1);
                centers.put(z.id, MoviSurvey.center(z.row, z.col));
            }
        }
        String hot = null;
        for (String k : cells.keySet()) if (hot == null || cells.get(k) > cells.get(hot)) hot = k;
        add(panelContent, text(hot == null ? "No se registran accidentes aprobados este mes." : "Mayor concentraci\u00f3n de accidentes: " + coordinates(centers.get(hot)) + " (" + cells.get(hot) + " reportes)", 15, false));
        add(panelContent, text("Baches graves: " + n[0][2] + " este mes frente a " + n[1][2] + " el anterior. Las cifras describen reportes, no prueban que un bache espec\u00edfico haya empeorado.", 15, false));
        add(panelContent, text("Muestra de hasta " + MAX_DOCS + " reportes aprobados cargados. El mes actual puede estar incompleto.", 12, false));
    }
    
    private void bar(LinearLayout parent, int n, int max, int c, String label) {
        LinearLayout r = row();
        TextView t = text(label + " \u00b7 " + n, 13, false);
        r.addView(t, new LinearLayout.LayoutParams(dp(105), -2));
        LinearLayout track = row();
        track.setBackground(bg(color(R.color.login_line), 0, 6));
        track.setClipToOutline(true);
        r.addView(track, new LinearLayout.LayoutParams(0, dp(12), 1));
        if (n > 0) {
            View v = new View(this);
            v.setBackground(bg(c, 0, 6));
            track.addView(v, new LinearLayout.LayoutParams(0, -1, (float)n / max));
        }
        if (n < max) {
            View blank = new View(this);
            track.addView(blank, new LinearLayout.LayoutParams(0, -1, 1.0F - (float)n / max));
        }
        add(parent, r);
    }
    
    private void notifications() {
        showPanel("Notificaciones");
        LinearLayout surveyCard = column();
        card(surveyCard);
        add(surveyCard, text("Encuesta trimestral", 12, true));
        if (campaignOpen()) {
            add(surveyCard, text("Encuesta " + period, 19, true));
            TextView status = text(surveyAnswered ? "Respondida" : "Fecha límite: " + deadlineLabel(), 14, true);
            status.setTextColor(surveyAnswered ? ROUTE_TEAL : color(R.color.movi_dialog_link));
            add(surveyCard, status);
            if (!surveyAnswered) add(surveyCard, button("Responder encuesta", this::survey));
        } else add(surveyCard, text("No hay una encuesta vigente publicada.", 15, false));
        add(panelContent, surveyCard);
        if (!locked && approvedReady) {
            int[][] n = counts();
            int total = 0;
            for (int a : n[0]) total += a;
            LinearLayout stats = column();
            card(stats);
            add(stats, text("Analíticas actualizadas", 18, true));
            add(stats, text(total + " reportes aprobados del mes", 15, false));
            add(stats, secondary("Ver analíticas", this::analytics));
            if (n[0][4] > n[1][4]) {
                TextView warning = text("Hay más reportes de accidentes este mes (" + n[0][4] + ") que el anterior (" + n[1][4] + ").", 15, false);
                warning.setTextColor(MUTED_RED);
                add(stats, warning);
            }
            add(panelContent, stats);
        }
        if (locked) add(panelContent, button("Cerrar sesi\u00f3n", this::confirmLogout));
    }
    
    private void survey() {
        if (!campaignOpen() || surveyAnswered) {
            notifications();
            return;
        }
        showPanel("Responder encuesta");
        add(panelContent, text("Responde las 42 afirmaciones. 1 = totalmente en desacuerdo; 5 = totalmente de acuerdo. Responde sobre tu zona; se almacenar\u00e1 una celda aproximada de la ubicaci\u00f3n que selecciones, no tus coordenadas exactas.", 15, false));
        int offset = 0;
        for (int g = 0; g < 4; g++) {
            add(panelContent, text(MoviSurvey.CATEGORIES[g], 19, true));
            for (String question : MoviSurvey.QUESTIONS[g]) {
                final int idx = offset++;
                LinearLayout c = column();
                card(c);
                add(c, text((idx + 1) + ". " + question, 15, false));
                RadioGroup rg = new RadioGroup(this);
                rg.setOrientation(RadioGroup.HORIZONTAL);
                for (int v = 1; v <= 5; v++) {
                    RadioButton b = new RadioButton(this);
                    b.setId(View.generateViewId());
                    b.setText(String.valueOf(v));
                    b.setTextColor(color(R.color.login_text_primary));
                    b.setTag(v);
                    rg.addView(b, new RadioGroup.LayoutParams(0, -2, 1));
                    if (answers[idx] == v) b.setChecked(true);
                }
                rg.setOnCheckedChangeListener((group,id)->{
                    RadioButton b = group.findViewById(id);
                    if (b != null) answers[idx] = (Integer)b.getTag();
                });
                add(c, rg);
                add(panelContent, c);
            }
        }
        MaterialButton send = button("Enviar encuesta", ()->{
        });
        send.setEnabled(!surveySending);
        send.setOnClickListener((v)->{
            for (int a : answers) if (a == 0) {
                message("Responde todas las afirmaciones antes de enviar.");
                return;
            }
            new MoviDialog(this).setTitle("Zona de la encuesta").setMessage("Usaremos la ubicaci\u00f3n actual aproximada para agrupar tus respuestas. Debes encontrarte en la zona que est\u00e1s evaluando.").setNegativeButton("Cancelar", null).setPositiveButton("Usar ubicaci\u00f3n", (d,w)->withLocation(()->submitSurvey(send, gpsPoint()))).show();
        });
        add(panelContent, send);
    }
    
    private void submitSurvey(MaterialButton send, GeoPoint p) {
        if (surveySending || surveyAnswered || !campaignOpen()) return;
        if (!inCity(p)) {
            message("Responde desde el \u00e1rea de Hermosillo. No se enviaron tus respuestas.");
            return;
        }
        surveySending = true;
        send.setEnabled(false);
        String selectedPeriod = period;
        int[] copy = answers.clone();
        MoviSurvey.submit(db, selectedPeriod, uid, p, copy).addOnSuccessListener((v)->{
            if (!alive()) return;
            surveySending = false;
            toast("Encuesta enviada");
            if (Objects.equals(period, selectedPeriod)) {
                surveyAnswered = true;
                evaluateGate();
                home();
            }
        }).addOnFailureListener((e)->{
            surveySending = false;
            send.setEnabled(true);
            showError("No se pudo enviar la encuesta. Comprueba la conexi\u00f3n.", e);
        });
    }
    
    private void searchPlaces() {
        if (locked || busySearch) return;
        String q = search.getText().toString().trim();
        if (q.isEmpty()) return;
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
        String[] parts = q.split("[,;]");
        if (parts.length == 2) {
            try {
                GeoPoint p = new GeoPoint(Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()));
                if (valid(p)) {
                    choosePoint(p, coordinates(p));
                    return;
                }
                message("Coordenadas fuera de rango.");
                return;
            } catch (NumberFormatException ignored) {
            }
        }
        if (!Geocoder.isPresent()) {
            message("El dispositivo no tiene proveedor de geocodificaci\u00f3n. Puedes introducir latitud,longitud.");
            return;
        }
        busySearch = true;
        int version = ++searchVersion;
        boolean refGps = freshLocation();
        GeoPoint ref = refGps ? gpsPoint() : center();
        toast("Buscando lugares\u2026");
        worker.execute(()->{
            try {
                List<Address> found = new Geocoder(this, new Locale("es", "MX")).getFromLocationName(q + ", Hermosillo, Sonora, M\u00e9xico", 12, 28.8, -111.3, 29.4, -110.6);
                List<Address> results = new ArrayList<>();
                if (found != null) for (Address a : found) if (a.hasLatitude() && a.hasLongitude() && a.getLatitude() >= 28.8 && a.getLatitude() <= 29.4 && a.getLongitude() >= -111.3 && a.getLongitude() <= -110.6) results.add(a);
                results.sort(Comparator.comparingDouble((a)->ref.distanceToAsDouble(new GeoPoint(a.getLatitude(), a.getLongitude()))));
                runOnUiThread(()->{
                    if (!alive() || version != searchVersion) return;
                    busySearch = false;
                    if (locked || !panelName.isEmpty()) return;
                    if (results.isEmpty()) {
                        message("No se encontraron resultados en Hermosillo. Prueba otra b\u00fasqueda o coordenadas.");
                        return;
                    }
                    String[] names = new String[results.size()];
                    for (int i = 0; i < names.length; i++) {
                        Address a = results.get(i);
                        String name = a.getAddressLine(0);
                        if (name == null) name = a.getFeatureName();
                        if (name == null) name = coordinates(new GeoPoint(a.getLatitude(), a.getLongitude()));
                        names[i] = name + String.format(Locale.US, " \u00b7 %.1f km", ref.distanceToAsDouble(new GeoPoint(a.getLatitude(), a.getLongitude())) / 1000);
                    }
                    showChoices(refGps ? "Lugares cercanos a ti" : "Lugares cercanos al mapa",
                            "Selecciona uno de los resultados", names, i -> {
                        Address a = results.get(i);
                        choosePoint(new GeoPoint(a.getLatitude(), a.getLongitude()), names[i]);
                    }, "Cerrar");
                });
            } catch (Exception e) {
                runOnUiThread(()->{
                    if (alive() && version == searchVersion) {
                        busySearch = false;
                        showError("No se pudo buscar. Prueba con coordenadas.", e);
                    }
                });
            }
        });
    }
    
    private void choosePoint(GeoPoint p, String label) {
        if (locked || !valid(p)) return;
        initialCenterPending = false;
        if (navigating) {
            cancelCameraRestore();
            mapView.getController().animateTo(p);
            return;
        }
        showMap();
        cancelCameraRestore();
        mapView.getController().animateTo(p);
        mapView.getController().setZoom(16.0);
        showChoices(label, "¿Qué quieres hacer con este lugar?",
                new String[]{"Usar como origen A", "Usar como destino B", "Solo ver ubicación"}, i -> {
            if (i == 0) setEndpoint(true, p); else if (i == 1) setEndpoint(false, p);
        }, "Cerrar");
    }
    
    private void chooseEndpoint(boolean start) {
        if (locked || navigating) return;
        showChoices(start ? "Origen A" : "Destino B", start ? "¿Desde dónde sales?" : "¿A dónde quieres llegar?",
                new String[]{"Ubicación actual", "Elegir punto en el mapa", "Buscar por nombre o coordenadas"}, i -> {
            if (i == 0) withLocation(()->setEndpoint(start, gpsPoint())); else if (i == 1) pickPoint((p)->setEndpoint(start, p)); else {
                search.requestFocus();
                ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
            }
        }, "Cancelar");
    }
    
    private void setEndpoint(boolean start, GeoPoint p) {
        if (locked || !valid(p) || navigating) return;
        initialCenterPending = false;
        routeExpanded = true;
        if (start) origin = p; else destination = p;
        chosen = null;
        baseline = null;
        recommended = null;
        alternatives.clear();
        routeVersion++;
        busyRoute = false;
        updateRouteUi();
        renderMap();
    }
    
    private List<MoviRoutes.Incident> incidents() {
        List<MoviRoutes.Incident> result = new ArrayList<>();
        for (DocumentSnapshot d : approved) {
            GeoPoint p = point(d);
            if (p != null) result.add(new MoviRoutes.Incident(d.getId(), str(d, "tipo"), p));
        }
        return result;
    }
    
    private void calculate() {
        if (locked || busyRoute || origin == null || destination == null || navigating) return;
        if (!approvedReady || approvedFromCache) {
            message("Espera a que se carguen los reportes aprobados desde Firebase. Con datos no actualizados no se calcular\u00e1 una ruta nueva.");
            return;
        }
        if (origin.distanceToAsDouble(destination) < 10) {
            message("Selecciona puntos distintos.");
            return;
        }
        if (SystemClock.elapsedRealtime() - lastRouteAt < 2000 && lastRouteAt != 0) {
            toast("Espera un momento antes de calcular de nuevo");
            return;
        }
        lastRouteAt = SystemClock.elapsedRealtime();
        busyRoute = true;
        final int version = ++routeVersion;
        GeoPoint a = origin;
        GeoPoint b = destination;
        List<MoviRoutes.Incident> obs = incidents();
        chosen = null;
        baseline = null;
        recommended = null;
        alternatives.clear();
        updateRouteUi();
        renderMap();
        worker.execute(()->{
            try {
                List<MoviRoutes.Route> rs = MoviRoutes.fetch(a, b);
                MoviRoutes.Route shortest = Collections.min(rs, Comparator.comparingDouble((x)->x.meters));
                MoviRoutes.Route best = Collections.min(rs, Comparator.comparingDouble((x)->MoviRoutes.score(x, obs)));
                runOnUiThread(()->{
                    if (!alive() || version != routeVersion) return;
                    busyRoute = false;
                    if (locked) {
                        updateRouteUi();
                        return;
                    }
                    alternatives = rs;
                    baseline = shortest;
                    recommended = best;
                    chosen = best;
                    routeIncidents = obs;
                    updateRouteUi();
                    renderMap();
                    if (panelName.isEmpty() && picker == null) {
                        cancelCameraRestore();
                        try {
                            mapView.zoomToBoundingBox(BoundingBox.fromGeoPoints(best.points), true, dp(70));
                        } catch (Exception ignored) { }
                    }
                });
            } catch (Exception e) {
                runOnUiThread(()->{
                    if (alive() && version == routeVersion) {
                        busyRoute = false;
                        updateRouteUi();
                        showError("No se pudo calcular la ruta", e);
                    }
                });
            }
        });
    }
    
    private void updateRouteUi() {
        if (routeCard == null) return;
        boolean mapActive = !locked && panelName.isEmpty();
        boolean selecting = mapActive && picker != null;
        boolean controls = mapActive && !selecting;
        // Explicit visibility is necessary: elevated cards can otherwise
        // render above a ScrollView even when it was added after the cards.
        routeCard.setVisibility(controls && (routeExpanded || navigating) ? View.VISIBLE : View.GONE);
        routeToggle.setVisibility(controls && !routeExpanded && !navigating ? View.VISIBLE : View.GONE);
        routeToggle.setText(chosen == null && origin == null && destination == null ? "Crear ruta" : "Ver ruta");
        routeCollapse.setVisibility(navigating ? View.GONE : View.VISIBLE);
        crosshair.setVisibility(selecting ? View.VISIBLE : View.GONE);
        pickerCard.setVisibility(selecting ? View.VISIBLE : View.GONE);
        locButton.setVisibility(controls ? View.VISIBLE : View.GONE);
        mapCredit.setVisibility(mapActive ? View.VISIBLE : View.GONE);
        originButton.setVisibility(navigating ? View.GONE : View.VISIBLE);
        destinationButton.setVisibility(navigating ? View.GONE : View.VISIBLE);
        originButton.setText(origin == null ? "Origen A" : "A \u2713");
        destinationButton.setText(destination == null ? "Destino B" : "B \u2713");
        calculateButton.setVisibility(navigating ? View.GONE : View.VISIBLE);
        calculateButton.setEnabled(!busyRoute && origin != null && destination != null && !locked);
        calculateButton.setText(busyRoute ? "Calculando\u2026" : "Calcular ruta");
        infoButton.setVisibility(!navigating && chosen != null ? View.VISIBLE : View.GONE);
        startButton.setVisibility(!navigating && chosen != null ? View.VISIBLE : View.GONE);
        quickButton.setVisibility(navigating && driver() ? View.VISIBLE : View.GONE);
        stopButton.setVisibility(navigating ? View.VISIBLE : View.GONE);
        cancelRouteButton.setVisibility(!navigating ? View.VISIBLE : View.GONE);
        if (!navigating) routeStatus.setText(chosen == null ? "Selecciona origen y destino" : routeLabel(chosen));
    }
    
    private String routeLabel(MoviRoutes.Route r) {
        return String.format(Locale.US, "%.1f km \u00b7 %.0f min estimados", r.meters / 1000, r.seconds / 60);
    }
    
    private void refreshRouteChoice() {
        if (navigating || alternatives.isEmpty() || chosen == null) return;
        boolean wasRecommended = chosen == recommended;
        routeIncidents = incidents();
        recommended = Collections.min(alternatives, Comparator.comparingDouble((x)->MoviRoutes.score(x, routeIncidents)));
        if (wasRecommended) chosen = recommended;
        updateRouteUi();
    }
    
    private void showChoices(String title, String subtitle, String[] items,
                             java.util.function.IntConsumer action, String close) {
        LinearLayout content = column();
        content.setTag(Boolean.TRUE);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView hint = text(subtitle, 14, false);
            hint.setTextColor(color(R.color.login_text_secondary));
            add(content, hint);
        }
        AlertDialog[] dialog = new AlertDialog[1];
        for (int i = 0; i < items.length; i++) {
            final int choice = i;
            LinearLayout item = row();
            item.setPadding(dp(12), dp(10), dp(12), dp(10));
            item.setMinimumHeight(dp(52));
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FD7B41),
                    bg(color(R.color.login_bg), color(R.color.login_line), 15), null));
            TextView label = text(items[i], 15, true);
            item.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            TextView arrow = text("›", 24, true);
            arrow.setTextColor(color(R.color.movi_dialog_link));
            item.addView(arrow);
            item.setFocusable(true);
            item.setContentDescription(items[i]);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            item.setOnClickListener(v -> {
                if (dialog[0] != null) dialog[0].dismiss();
                action.accept(choice);
            });
            add(content, item);
        }
        MoviDialog builder = new MoviDialog(this);
        builder.setTitle(title).setView(dialogScroll(content)).setNegativeButton(close, null);
        dialog[0] = builder.create();
        dialog[0].show();
    }

    private ScrollView dialogScroll(LinearLayout content) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        content.setPadding(dp(18), dp(4), dp(18), dp(12));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        return scroll;
    }

    private void showMarkerDetails(MarkerType type, String title, String details) {
        LinearLayout content = column();
        LinearLayout header = row();
        ImageView symbol = new ImageView(this);
        symbol.setImageDrawable(MarkerIconFactory.create(this, type));
        header.addView(symbol, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView category = text(type == MarkerType.NOTICIA ? "Noticia publicada" : typeLabel(type.name()), 15, true);
        header.addView(category, new LinearLayout.LayoutParams(0, -2, 1));
        add(content, header);
        LinearLayout detail = column();
        card(detail);
        detail.setElevation(0);
        detail.setBackground(bg(color(R.color.login_bg), 0, 16));
        add(detail, text(details, 15, false));
        add(content, detail);
        new MoviDialog(this).setTitle(title).setView(dialogScroll(content)).setPositiveButton("Cerrar", null).show();
    }

    private void routeInfo() {
        if (chosen == null || baseline == null) return;
        int[] n = MoviRoutes.avoided(baseline, chosen, routeIncidents);
        LinearLayout content = column();
        content.setTag(Boolean.TRUE);
        LinearLayout summary = column();
        card(summary);
        summary.setElevation(0);
        summary.setBackground(bg(0xFFE7F1F8, 0, 18));
        TextView main = text(routeLabel(chosen), 23, true);
        main.setTextColor(MAP_BLUE);
        add(summary, text("Ruta seleccionada", 13, true));
        add(summary, main);
        add(summary, text("Referencia más corta: " + routeLabel(baseline), 13, false));
        add(content, summary);
        add(content, text("Obstáculos evitados", 17, true));
        int total = 0;
        for (int i = 0; i < n.length; i++) {
            total += n[i];
            LinearLayout line = row();
            line.setPadding(dp(6), dp(5), dp(6), dp(5));
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(MarkerIconFactory.create(this, MarkerType.valueOf(TYPES[i])));
            line.addView(icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
            line.addView(text(LABELS[i], 14, false), new LinearLayout.LayoutParams(0, -2, 1));
            TextView amount = text(String.valueOf(n[i]), 20, true);
            amount.setTextColor(MAP_BLUE);
            line.addView(amount);
            add(content, line);
        }
        TextView count = text("Total evitado  ·  " + total, 18, true);
        count.setTextColor(Color.WHITE);
        count.setGravity(Gravity.CENTER);
        count.setPadding(dp(10), dp(12), dp(10), dp(12));
        count.setBackground(bg(MAP_BLUE, 0, 14));
        add(content, count);
        add(content, text("Comparación de " + alternatives.size() + " ruta(s) disponibles. Se consideran incidentes aprobados a 25 m de la trayectoria; no garantiza ausencia de obstáculos.", 12, false));
        MoviDialog builder = new MoviDialog(this);
        builder.setTitle("Información de la ruta").setView(dialogScroll(content));
        if (recommended != null && recommended != baseline) {
            builder.setNegativeButton("Cerrar", null);
            builder.setPositiveButton(chosen == baseline ? "Usar ruta propuesta" : "Usar ruta más corta", (d,w)->{
                if (chosen == null || baseline == null || recommended == null) return;
                chosen = chosen == baseline ? recommended : baseline;
                updateRouteUi();
                renderMap();
            });
        } else builder.setPositiveButton("Cerrar", null);
        builder.show();
    }

    private void startRoute() {
        if (locked || chosen == null) return;
        withLocation(()->{
            if (chosen == null || locked) return;
            if (gpsPoint().distanceToAsDouble(origin) > 150) {
                new MoviDialog(this).setTitle("Origen distante").setMessage("Est\u00e1s a m\u00e1s de 150 m del origen seleccionado. Ac\u00e9rcate al punto A o calcula desde tu ubicaci\u00f3n actual.").setNegativeButton("Cancelar", null).setPositiveButton("Recalcular desde aqu\u00ed", (d,w)->{
                    setEndpoint(true, gpsPoint());
                    calculate();
                }).show();
                return;
            }
            navigating = true;
            routeExpanded = true;
            navSegment = 0;
            navStep = 0;
            updateRouteUi();
            updateGps();
        });
    }
    
    private void resetRoute() {
        routeVersion++;
        searchVersion++;
        busySearch = false;
        initialCenterPending = false;
        cancelCameraRestore();
        gpsAction = null;
        picker = null;
        busyRoute = false;
        navigating = false;
        routeExpanded = false;
        chosen = null;
        baseline = null;
        recommended = null;
        alternatives.clear();
        routeIncidents.clear();
        origin = null;
        destination = null;
        navSegment = 0;
        navStep = 0;
        updateRouteUi();
        renderMap();
    }
    
    private void updateGps() {
        if (!alive()) return;
        maybeCenterAtStartup();
        if (freshLocation() && gpsAction != null) {
            Runnable a = gpsAction;
            gpsAction = null;
            a.run();
        }
        if (navigating && chosen != null && freshLocation()) {
            GeoPoint p = gpsPoint();
            navSegment = MoviRoutes.closestSegment(chosen, p, navSegment);
            double deviation = MoviRoutes.segmentDistance(p, chosen.points.get(navSegment), chosen.points.get(navSegment + 1));
            if (p.distanceToAsDouble(destination) < 35) {
                navigating = false;
                updateRouteUi();
                message("Has llegado cerca de tu destino.");
            } else {
                while (navStep + 1 < chosen.steps.size() && (chosen.steps.get(navStep).segment <= navSegment || p.distanceToAsDouble(chosen.steps.get(navStep).point) < 35)) navStep++;
                String instruction = chosen.steps.isEmpty() ? "Sigue la ruta azul" : chosen.steps.get(Math.min(navStep, chosen.steps.size() - 1)).text;
                double left = p.distanceToAsDouble(chosen.points.get(navSegment + 1));
                for (int i = navSegment + 2; i < chosen.points.size(); i++) left += chosen.points.get(i - 1).distanceToAsDouble(chosen.points.get(i));
                routeStatus.setText(deviation > 65 ? "Fuera de la ruta. Detente para recalcular." : instruction + String.format(Locale.US, "\n%.1f km restantes", left / 1000));
                if (panelName.isEmpty() && picker == null) {
                    cancelCameraRestore();
                    mapView.getController().animateTo(p);
                }
            }
        }
        updateGpsMarker();
    }
    
    private void maybeCenterAtStartup() {
        if (!alive() || !resumed || locked || !panelName.isEmpty() || !initialCenterPending || mapView == null) return;
        if (freshLocation()) {
            initialCenterPending = false;
            cancelCameraRestore();
            mapView.getController().setZoom(16.0);
            mapView.getController().setCenter(gpsPoint());
        } else if (!hasLocation() && !initialPermissionAsked) {
            initialPermissionAsked = true;
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, GPS_REQUEST);
        }
    }

    private boolean hasLocation() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }
    
    private boolean freshLocation() {
        return hasLocation() && location != null && location.hasAccuracy() && location.getAccuracy() <= 150 && (SystemClock.elapsedRealtimeNanos() - location.getElapsedRealtimeNanos()) / 1000000 < 60000;
    }
    
    private GeoPoint gpsPoint() {
        return new GeoPoint(location.getLatitude(), location.getLongitude());
    }
    
    private void withLocation(Runnable action) {
        if (freshLocation()) {
            action.run();
            return;
        }
        gpsAction = action;
        if (!hasLocation()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, GPS_REQUEST);
            return;
        }
        startGps();
        toast("Esperando una ubicaci\u00f3n GPS v\u00e1lida\u2026");
        handler.postDelayed(()->{
            if (gpsAction == action) {
                gpsAction = null;
                message("No se obtuvo ubicaci\u00f3n precisa. Activa GPS y vuelve a intentar.");
            }
        }, 20000);
    }
    
    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == GPS_REQUEST) {
            Runnable pendingAction = gpsAction;
            gpsAction = null;
            if (hasLocation()) {
                startGps();
                if (pendingAction != null) withLocation(pendingAction);
                else maybeCenterAtStartup();
            } else {
                initialCenterPending = false;
                if (pendingAction != null) message("Permiso de ubicación denegado.");
                else toast("Activa la ubicación cuando quieras centrar el mapa en ti.");
            }
        }
    }
    
    private void startGps() {
        if (gps == null || !hasLocation() || locationRequested || !resumed) return;
        try {
            for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) if (gps.isProviderEnabled(provider)) {
                gps.requestLocationUpdates(provider, 2000, 3, gpsListener, Looper.getMainLooper());
                locationRequested = true;
                Location last = gps.getLastKnownLocation(provider);
                if (last != null && (location == null || last.getElapsedRealtimeNanos() > location.getElapsedRealtimeNanos())) location = last;
            }
            if (freshLocation()) updateGps();
        } catch (SecurityException | IllegalArgumentException e) {
            showError("No se pudo activar la ubicaci\u00f3n", e);
        }
    }
    
    private void stopGps() {
        if (gps != null && locationRequested) {
            gps.removeUpdates(gpsListener);
            locationRequested = false;
        }
    }
    
    private void confirmLogout() {
        new MoviDialog(this).setTitle("Cerrar sesi\u00f3n").setMessage("\u00bfDeseas cerrar sesi\u00f3n?").setNegativeButton("Cancelar", null).setPositiveButton("Cerrar sesi\u00f3n", (d,w)->logout()).show();
    }
    
    private void logout() {
        active = false;
        auth.signOut();
        LoginManager.getInstance().logOut();
        getSharedPreferences("movi_session", MODE_PRIVATE).edit().remove("uid_confirmado").apply();
        Intent i = new Intent(this, LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
    
    private void toast(String s) {
        if (alive()) Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
    
    private void message(String s) {
        if (alive()) new MoviDialog(this).setTitle("Movi").setMessage(s).setPositiveButton("Aceptar", null).show();
    }
    
    private void showError(String text, Exception e) {
        if (alive()) {
            android.util.Log.w("MOVI_MAP", text, e);
            toast(text + ". Revisa la conexi\u00f3n o los permisos.");
        }
    }
    
    @Override
    protected void onSaveInstanceState(Bundle out) {
        out.putIntArray("surveyAnswers", answers.clone());
        out.putString("surveyPeriod", answerPeriod);
        out.putBoolean("surveyOpen", "Responder encuesta".equals(panelName));
        out.putBoolean("routeExpanded", routeExpanded);
        out.putBoolean("initialCenterPending", initialCenterPending);
        out.putBoolean("initialPermissionAsked", initialPermissionAsked);
        if (mapView != null) {
            GeoPoint p = sectionCamera != null ? sectionCamera : center();
            out.putDouble("cameraLat", p.getLatitude());
            out.putDouble("cameraLon", p.getLongitude());
            out.putDouble("cameraZoom", sectionCamera != null ? sectionZoom : mapView.getZoomLevelDouble());
        }
        out.putBooleanArray("filters", filters.clone());
        if (origin != null) {
            out.putDouble("originLat", origin.getLatitude());
            out.putDouble("originLon", origin.getLongitude());
        }
        if (destination != null) {
            out.putDouble("destLat", destination.getLatitude());
            out.putDouble("destLon", destination.getLongitude());
        }
        super.onSaveInstanceState(out);
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (mapView != null) {
            mapView.onResume();
            startGps();
            refreshCampaign();
            maybeCenterAtStartup();
        }
    }
    
    @Override
    protected void onPause() {
        resumed = false;
        stopGps();
        if (mapView != null) mapView.onPause();
        super.onPause();
    }
    
    @Override
    protected void onDestroy() {
        active = false;
        handler.removeCallbacksAndMessages(null);
        stopGps();
        worker.shutdownNow();
        for (ListenerRegistration r : subscriptions) r.remove();
        for (ListenerRegistration r : dataListeners) r.remove();
        if (answerListener != null) answerListener.remove();
        if (zoneListener != null) zoneListener.remove();
        if (mapView != null) mapView.onDetach();
        super.onDestroy();
    }
    
    @Override
    public void onBackPressed() {
        if (picker != null) {
            cancelPicker();
            return;
        }
        if (!panelName.isEmpty()) {
            home();
            return;
        }
        if (navigating) {
            new MoviDialog(this).setTitle("Finalizar ruta").setMessage("\u00bfDeseas detener la navegaci\u00f3n?").setPositiveButton("Finalizar", (d,w)->resetRoute()).setNegativeButton("Cancelar", null).show();
            return;
        }
        if (routeExpanded) {
            routeExpanded = false;
            updateRouteUi();
            return;
        }
        if (origin != null || destination != null || busyRoute || chosen != null) {
            new MoviDialog(this).setTitle("Cancelar ruta").setMessage("¿Quitar el origen, destino y trayecto del mapa?")
                    .setNegativeButton("Conservar", null).setPositiveButton("Cancelar ruta", (d,w)->resetRoute()).show();
            return;
        }
        super.onBackPressed();
    }
}
