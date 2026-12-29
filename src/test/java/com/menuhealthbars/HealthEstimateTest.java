package com.menuhealthbars;

import org.junit.Test;
import static org.junit.Assert.*;

public class HealthEstimateTest
{
    @Test
    public void estimateIsInsideTheObservedHealthBucket()
    {
        for (int scale : new int[]{1, 10, 30, 60, 100, 120})
        {
            for (int max = 1; max <= 250; max++)
            {
                for (int hp = 1; hp <= max; hp++)
                {
                    int ratio = 1 + (scale - 1) * hp / max;
                    int estimate = BarImage.estimate(ratio, scale, max);
                    assertTrue(estimate >= 1 && estimate <= max);
                    assertEquals("max=" + max + ", scale=" + scale + ", hp=" + hp,
                        ratio, 1 + (scale - 1) * estimate / max);
                }
            }
        }
    }
}
