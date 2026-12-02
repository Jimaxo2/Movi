package com.example.activity1;

import java.util.*;
import org.osmdroid.util.GeoPoint;
import com.google.firebase.firestore.*;
import com.google.firebase.Timestamp;
import com.google.android.gms.tasks.Task;

/**
 * RF24 / RF17: exact questions from the supplied ERS; no precise home location stored. 
 */
final class MoviSurvey {
    static final String[] CATEGORIES = {"Inseguridad y delincuencia", "Vialidades y estado de las calles", "Iluminaci\u00f3n e infraestructura urbana", "Limpieza y problemas ambientales"};
    static final String[][] QUESTIONS = {{"Me da miedo salir solo a la calle en mi zona.", "Me preocupa ser v\u00edctima de un robo al caminar por mi zona.", "En mi zona ocurren robos con frecuencia.", "En mi zona ocurren asaltos o agresiones con frecuencia.", "Hay lugares de mi zona que evito por temor a sufrir alg\u00fan delito.", "Me siento inseguro al caminar por mi zona durante la noche.", "Es frecuente escuchar amenazas, peleas o discusiones violentas en mi zona.", "Hay presencia frecuente de personas que intimidan o acosan a los transe\u00fantes.", "Me preocupa la posibilidad de sufrir acoso en los espacios p\u00fablicos de mi zona.", "En mi zona hay lugares donde se realizan actividades ilegales con frecuencia.", "Considero que es arriesgado esperar el transporte p\u00fablico en algunos puntos de mi zona.", "En mi zona es frecuente encontrar objetos o se\u00f1ales que sugieren que ocurri\u00f3 un delito recientemente."}, {"Hay muchos baches en las calles de mi zona.", "Hay pavimento da\u00f1ado o irregular en las calles de mi zona.", "Hay alcantarillas, registros o tapas da\u00f1adas que representan un peligro.", "Hay calles que se inundan o acumulan agua cuando llueve.", "Hay obst\u00e1culos en las calles que dificultan el tr\u00e1nsito de veh\u00edculos.", "Hay se\u00f1ales de tr\u00e1nsito da\u00f1adas, ocultas o inexistentes.", "Las marcas del pavimento, como las l\u00edneas de carril, est\u00e1n muy desgastadas.", "Hay sem\u00e1foros que no funcionan correctamente.", "Hay veh\u00edculos estacionados que obstruyen la circulaci\u00f3n.", "Hay cruces donde los veh\u00edculos circulan a velocidades peligrosas.", "Hay zonas donde los conductores no respetan los se\u00f1alamientos de tr\u00e1nsito.", "Hay calles que carecen de espacio suficiente para que los veh\u00edculos circulen con seguridad."}, {"Hay calles con iluminaci\u00f3n insuficiente durante la noche.", "Hay postes de luz que permanecen apagados o funcionan de manera intermitente.", "Hay terrenos bald\u00edos o edificios abandonados que generan inseguridad en mi zona.", "Hay espacios p\u00fablicos deteriorados que pueden representar un peligro.", "Hay paradas de transporte p\u00fablico en mal estado o con poca iluminaci\u00f3n.", "Hay \u00e1rboles, anuncios u otros objetos que bloquean la visibilidad en las calles.", "Hay zonas donde la vegetaci\u00f3n impide ver claramente a peatones, veh\u00edculos o posibles obst\u00e1culos.", "Hay espacios p\u00fablicos que carecen de mantenimiento adecuado.", "Hay lugares donde la falta de se\u00f1alizaci\u00f3n dificulta orientarse o encontrar una ruta segura."}, {"Hay mucha basura acumulada en las calles de mi zona.", "Hay contenedores de basura desbordados o insuficientes.", "Hay acumulaci\u00f3n de escombros u objetos abandonados en la v\u00eda p\u00fablica.", "Hay malos olores frecuentes provenientes de la v\u00eda p\u00fablica.", "Hay aguas estancadas que pueden favorecer la proliferaci\u00f3n de mosquitos.", "Hay fugas de agua que permanecen sin reparar.", "Hay drenajes que desprenden malos olores o presentan desbordamientos.", "Hay humo, polvo u otros contaminantes que afectan el entorno de mi zona.", "Hay lotes bald\u00edos con basura, maleza excesiva o falta de mantenimiento."}};
    static final int[] LENGTHS = {12, 12, 9, 9};
    static final String[] SUMS = {"inseguridad", "vialidad", "iluminacion", "limpieza"};
    static final TimeZone HERMOSILLO = TimeZone.getTimeZone("America/Hermosillo");
    
    static final class Campaign {
        final String period;
        final Timestamp start;
        final Timestamp deadline;
        
        Campaign(String p, Timestamp s, Timestamp d) {
            period = p;
            start = s;
            deadline = d;
        }
    }
    
    static String periodOf(Date date) {
        Calendar c = Calendar.getInstance(HERMOSILLO);
        c.setTime(date);
        return c.get(Calendar.YEAR) + "-T" + (c.get(Calendar.MONTH) / 3 + 1);
    }
    
    /**
     * First campaign uses the administrator's dates. Later quarters activate automatically. 
     */
    static Campaign campaign(String configuredPeriod, Timestamp configuredStart, Timestamp configuredDeadline, Date now) {
        if (configuredPeriod == null || configuredStart == null || configuredDeadline == null || now.before(configuredStart.toDate())) return null;
        String current = periodOf(now);
        if (current.equals(configuredPeriod)) return new Campaign(current, configuredStart, configuredDeadline);
        Calendar c = Calendar.getInstance(HERMOSILLO);
        c.setTime(now);
        int month = c.get(Calendar.MONTH) / 3 * 3;
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.MONTH, month);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        Timestamp start = new Timestamp(c.getTime());
        int count = 0;
        while (count < 15) {
            c.add(Calendar.DAY_OF_MONTH, 1);
            int day = c.get(Calendar.DAY_OF_WEEK);
            if (day != Calendar.SATURDAY && day != Calendar.SUNDAY) count++;
        }
        c.add(Calendar.DAY_OF_MONTH, 1);
        return new Campaign(current, start, new Timestamp(c.getTime()));
    }
    static final double LAT_STEP = 0.009;
    static final double LON_STEP = 0.0103;
    
    static final class Zone {
        final int row;
        final int col;
        final String id;
        
        Zone(GeoPoint p) {
            row = (int)Math.floor((p.getLatitude() + 90) / LAT_STEP);
            col = (int)Math.floor((p.getLongitude() + 180) / LON_STEP);
            id = row + "_" + col;
        }
    }
    
    static GeoPoint center(long row, long col) {
        return new GeoPoint((row + 0.5) * LAT_STEP - 90, (col + 0.5) * LON_STEP - 180);
    }
    
    static DocumentReference response(FirebaseFirestore db, String period, String uid) {
        return db.collection("encuestas").document(period).collection("respuestas").document(uid);
    }
    
    static Task<Void> submit(FirebaseFirestore db, String period, String uid, GeoPoint location, int[] answers) {
        if (answers.length != 42) throw new IllegalArgumentException("Encuesta incompleta");
        List<Integer> values = new ArrayList<>();
        long[] scores = new long[4];
        int offset = 0;
        for (int g = 0; g < 4; g++) for (int i = 0; i < LENGTHS[g]; i++) {
            int v = answers[offset++];
            if (v < 1 || v > 5) throw new IllegalArgumentException("Encuesta incompleta");
            values.add(v);
            scores[g] += v - 1;
        }
        Zone z = new Zone(location);
        DocumentReference own = response(db, period, uid);
        DocumentReference aggregate = db.collection("encuestas").document(period).collection("zonas").document(z.id);
        return db.runTransaction((tr)->{
            DocumentSnapshot existing = tr.get(own);
            if (existing.exists()) throw new FirebaseFirestoreException("Encuesta ya respondida", FirebaseFirestoreException.Code.ALREADY_EXISTS);
            DocumentSnapshot old = tr.get(aggregate);
            java.util.Map<String, Object> data = new HashMap<>();
            java.util.Map<String, Object> summary = new HashMap<>();
            data.put("respuestas", values);
            data.put("zona", z.id);
            data.put("fecha", FieldValue.serverTimestamp());
            summary.put("fila", z.row);
            summary.put("columna", z.col);
            summary.put("cantidad", num(old, "cantidad") + 1);
            for (int g = 0; g < 4; g++) {
                data.put(SUMS[g], scores[g]);
                summary.put(SUMS[g], num(old, SUMS[g]) + scores[g]);
            }
            tr.set(own, data);
            tr.set(aggregate, summary);
            return null;
        });
    }
    
    static long num(DocumentSnapshot s, String field) {
        Long n = s.getLong(field);
        return n == null ? 0 : n;
    }
    
    private MoviSurvey() {
    }
}
