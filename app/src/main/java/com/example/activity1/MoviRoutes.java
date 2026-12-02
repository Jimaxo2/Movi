package com.example.activity1;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RF16, RF25, RF26. No synthetic straight-line fallback. 
 */
final class MoviRoutes {
    
    private MoviRoutes() {
    }
    static final String ENDPOINT = "https://router.project-osrm.org/route/v1/driving/";
    static final String USER_AGENT = "MoviUniversidad/1.0 Android (prototipo universitario)";
    
    static final class Route {
        final List<GeoPoint> points = new ArrayList<>();
        final List<Step> steps = new ArrayList<>();
        double meters;
        double seconds;
    }
    
    static final class Step {
        GeoPoint point;
        String text;
        int segment;
    }
    
    static final class Incident {
        final String id;
        final String type;
        final GeoPoint point;
        
        Incident(String id, String type, GeoPoint point) {
            this.id = id;
            this.type = type;
            this.point = point;
        }
    }
    
    static List<Route> fetch(GeoPoint a, GeoPoint b) throws Exception {
        String coords = String.format(Locale.US, "%.6f,%.6f;%.6f,%.6f", a.getLongitude(), a.getLatitude(), b.getLongitude(), b.getLatitude());
        JSONObject json = new JSONObject(read(ENDPOINT + coords + "?alternatives=3&steps=true&overview=full&geometries=geojson"));
        if (!"Ok".equals(json.optString("code"))) throw new IllegalStateException("No se encontr\u00f3 una ruta vial.");
        JSONArray rs = json.getJSONArray("routes");
        List<Route> result = new ArrayList<>();
        for (int i = 0; i < rs.length(); i++) {
            JSONObject raw = rs.getJSONObject(i);
            Route r = new Route();
            r.meters = raw.getDouble("distance");
            r.seconds = raw.getDouble("duration");
            JSONArray line = raw.getJSONObject("geometry").getJSONArray("coordinates");
            for (int j = 0; j < line.length(); j++) r.points.add(point(line.getJSONArray(j)));
            JSONArray legs = raw.getJSONArray("legs");
            for (int j = 0; j < legs.length(); j++) {
                JSONArray steps = legs.getJSONObject(j).getJSONArray("steps");
                for (int k = 0; k < steps.length(); k++) {
                    JSONObject s = steps.getJSONObject(k);
                    JSONObject m = s.getJSONObject("maneuver");
                    Step step = new Step();
                    step.point = point(m.getJSONArray("location"));
                    step.text = instruction(m.optString("type"), m.optString("modifier"), s.optString("name"), m.optInt("exit", 0));
                    r.steps.add(step);
                }
            }
            if (r.points.size() > 1) {
                int last = 0;
                for (Step step : r.steps) {
                    step.segment = Math.max(last, closestSegment(r, step.point, last));
                    last = step.segment;
                }
                result.add(r);
            }
        }
        if (result.isEmpty()) throw new IllegalStateException("No se recibi\u00f3 geometr\u00eda de ruta.");
        return result;
    }
    
    private static GeoPoint point(JSONArray c) throws Exception {
        return new GeoPoint(c.getDouble(1), c.getDouble(0));
    }
    
    private static String instruction(String type, String mod, String road, int exit) {
        String direction;
        switch (mod) {
        case "left":
            direction = "a la izquierda";
            break;
        
        case "right":
            direction = "a la derecha";
            break;
        
        case "slight left":
            direction = "ligeramente a la izquierda";
            break;
        
        case "slight right":
            direction = "ligeramente a la derecha";
            break;
        
        case "sharp left":
            direction = "pronunciadamente a la izquierda";
            break;
        
        case "sharp right":
            direction = "pronunciadamente a la derecha";
            break;
        
        case "uturn":
            direction = "en U";
            break;
        
        default:
            direction = "de frente";
        
        }
        String action;
        switch (type) {
        case "arrive":
            return "Llegada al destino";
        
        case "depart":
            action = "Inicia el recorrido";
            break;
        
        case "roundabout":
        
        case "rotary":
            action = "En la glorieta" + (exit > 0 ? ", toma la salida " + exit : "");
            break;
        
        case "merge":
            action = "Incorp\u00f3rate " + direction;
            break;
        
        case "fork":
            action = "Mantente " + direction;
            break;
        
        case "turn":
        
        case "end of road":
            action = "Gira " + direction;
            break;
        
        case "on ramp":
        
        case "off ramp":
            action = "Toma la rampa " + direction;
            break;
        
        default:
            action = "Contin\u00faa " + direction;
        
        }
        return action + (road.isEmpty() ? "" : " por " + road);
    }
    
    private static String read(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection)new URL(url).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(25000);
            c.setRequestProperty("User-Agent", USER_AGENT);
            if (c.getResponseCode() != 200) throw new IllegalStateException("Servicio de rutas no disponible (" + c.getResponseCode() + ").");
            try (InputStream in = c.getInputStream();
ByteArrayOutputStream out = new ByteArrayOutputStream();) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        if (out.size() > 8000000) throw new IllegalStateException("Respuesta demasiado grande");
                    }
                    return out.toString("UTF-8");
                }
            } finally {
                c.disconnect();
            }
        }
        
        static double distance(GeoPoint a, GeoPoint b) {
            return a.distanceToAsDouble(b);
        }
        
        static double segmentDistance(GeoPoint p, GeoPoint a, GeoPoint b) {
            double scale = 111320 * Math.cos(Math.toRadians(p.getLatitude()));
            double ax = (a.getLongitude() - p.getLongitude()) * scale;
            double ay = (a.getLatitude() - p.getLatitude()) * 111320;
            double bx = (b.getLongitude() - p.getLongitude()) * scale;
            double by = (b.getLatitude() - p.getLatitude()) * 111320;
            double dx = bx - ax;
            double dy = by - ay;
            double len = dx * dx + dy * dy;
            double t = len == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len));
            return Math.hypot(ax + t * dx, ay + t * dy);
        }
        
        static boolean intersects(Route r, GeoPoint p) {
            for (int i = 1; i < r.points.size(); i++) if (segmentDistance(p, r.points.get(i - 1), r.points.get(i)) <= 25) return true;
            return false;
        }
        
        static double score(Route r, List<Incident> incidents) {
            double s = r.seconds;
            for (Incident i : incidents) if (intersects(r, i.point)) {
                switch (i.type) {
                case "BACHE_1":
                    s += 25;
                    break;
                
                case "BACHE_2":
                    s += 70;
                    break;
                
                case "BACHE_3":
                    s += 180;
                    break;
                
                case "TRABAJO":
                    s += 240;
                    break;
                
                case "CHOQUE":
                    s += 300;
                    break;
                
                default:
                    break;
                
                }
            }
            return s;
        }
        
        static int[] avoided(Route baseline, Route chosen, List<Incident> incidents) {
            int[] n = new int[5];
            for (Incident i : incidents) if (intersects(baseline, i.point) && !intersects(chosen, i.point)) {
                switch (i.type) {
                case "BACHE_1":
                    n[0]++;
                    break;
                
                case "BACHE_2":
                    n[1]++;
                    break;
                
                case "BACHE_3":
                    n[2]++;
                    break;
                
                case "TRABAJO":
                    n[3]++;
                    break;
                
                case "CHOQUE":
                    n[4]++;
                    break;
                
                default:
                    break;
                
                }
            }
            return n;
        }
        
        static int closestSegment(Route r, GeoPoint p, int start) {
            int best = 0;
            double min = Double.MAX_VALUE;
            for (int i = Math.max(0, start - 3); i < r.points.size() - 1; i++) {
                double d = segmentDistance(p, r.points.get(i), r.points.get(i + 1));
                if (d < min) {
                    min = d;
                    best = i;
                }
            }
            return best;
        }
    }
