package com.jmi.pdm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DashboardServiceTest {

    @Test
    void nearestRankPercentile() throws Exception {
        // percentile() is package-private in com.jmi.pdm.service, so reach it via reflection.
        var m = Class.forName("com.jmi.pdm.service.DashboardService")
                .getDeclaredMethod("percentile", double[].class, double.class);
        m.setAccessible(true);
        double[] v = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
        assertEquals(5.0, (double) m.invoke(null, v, 0.50), 1e-9);
        assertEquals(10.0, (double) m.invoke(null, v, 0.95), 1e-9);
        assertEquals(0.0, (double) m.invoke(null, new double[0], 0.95), 1e-9);
    }
}
