package com.example.activity1;

import org.junit.Test;
import com.google.firebase.Timestamp;
import java.util.Calendar;
import java.util.Date;
import static org.junit.Assert.*;

public class MoviSurveyTest {
    private Date date(int year,int month,int day) {
        Calendar c=Calendar.getInstance(MoviSurvey.HERMOSILLO);
        c.clear();c.set(year,month-1,day,0,0,0);return c.getTime();
    }
    @Test public void exactCategorySizes() {
        int[] lengths=new int[4];
        for(int i=0;i<4;i++) lengths[i]=MoviSurvey.QUESTIONS[i].length;
        assertArrayEquals(new int[]{12,12,9,9},lengths);
    }
    @Test public void initialOverrideAndQuarterlyRollovers() {
        Timestamp first=new Timestamp(date(2026,12,1)), limit=new Timestamp(date(2026,12,23));
        assertNull(MoviSurvey.campaign("2026-T4",first,limit,date(2026,11,30)));
        assertEquals(limit,MoviSurvey.campaign("2026-T4",first,limit,date(2026,12,1)).deadline);
        assertEquals(date(2027,1,23),MoviSurvey.campaign("2026-T4",first,limit,date(2027,1,1)).deadline.toDate());
        assertEquals(date(2028,1,22),MoviSurvey.campaign("2026-T4",first,limit,date(2028,1,1)).deadline.toDate());
        assertEquals(date(2028,10,21),MoviSurvey.campaign("2026-T4",first,limit,date(2028,10,1)).deadline.toDate());
    }
}
