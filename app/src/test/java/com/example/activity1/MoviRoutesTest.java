package com.example.activity1;

import org.junit.Test;
import org.osmdroid.util.GeoPoint;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

/** Tests de la geometría y evaluación de alternativas, sin consultar OSRM. */
public class MoviRoutesTest {
    @Test public void detectsAndCountsOnlyActuallyAvoidedIncidents() {
        GeoPoint a = new GeoPoint(29.09, -110.96);
        GeoPoint b = new GeoPoint(29.09, -110.95);
        MoviRoutes.Route direct = new MoviRoutes.Route();
        direct.points.addAll(Arrays.asList(a,b)); direct.seconds = 100;
        MoviRoutes.Route detour = new MoviRoutes.Route();
        detour.points.addAll(Arrays.asList(a,new GeoPoint(29.092,-110.96),new GeoPoint(29.092,-110.95),b));
        detour.seconds = 160;
        GeoPoint p = new GeoPoint(29.09,-110.955);
        MoviRoutes.Incident obstacle = new MoviRoutes.Incident("test","BACHE_3",p);
        assertTrue(MoviRoutes.intersects(direct,p));
        assertFalse(MoviRoutes.intersects(detour,p));
        assertTrue(MoviRoutes.score(direct,Collections.singletonList(obstacle)) > MoviRoutes.score(detour,Collections.singletonList(obstacle)));
        assertArrayEquals(new int[]{0,0,1,0,0},MoviRoutes.avoided(direct,detour,Collections.singletonList(obstacle)));
        assertArrayEquals(new int[5],MoviRoutes.avoided(direct,direct,Collections.singletonList(obstacle)));
    }
    @Test public void handlesDegenerateSegment() {
        GeoPoint p=new GeoPoint(29.09,-110.96);
        assertEquals(0.0,MoviRoutes.segmentDistance(p,p,p),0.0001);
    }
}
