package com.tuxy.airo.core

import com.tuxy.airo.core.model.CabinClass
import com.tuxy.airo.core.model.CarbonEstimator
import com.tuxy.airo.core.model.CarbonImpact
import com.tuxy.airo.core.model.JetLagPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarbonJetLagTest {

    @Test
    fun `economy estimate scales with distance`() {
        assertEquals(0.0, CarbonEstimator.estimateKg(0.0), 0.001)
        val longHaul = CarbonEstimator.estimateKg(10_000.0, CabinClass.Economy)
        assertEquals(1058.0, longHaul, 0.5)
        val business = CarbonEstimator.estimateKg(10_000.0, CabinClass.Business)
        assertTrue(business > longHaul)
        assertTrue(CarbonEstimator.estimateKg(500.0) > 0)
    }

    @Test
    fun `short haul carries an uplift factor`() {
        val short = CarbonEstimator.estimateKg(1_000.0)
        val medium = CarbonEstimator.estimateKg(2_000.0)
        assertTrue(short / 1_000.0 > medium / 2_000.0)
    }

    @Test
    fun `impact bands are simple and monotonic`() {
        assertEquals(CarbonImpact.Low, CarbonEstimator.impact(120.0))
        assertEquals(CarbonImpact.Medium, CarbonEstimator.impact(400.0))
        assertEquals(CarbonImpact.High, CarbonEstimator.impact(1151.9))
    }

    @Test
    fun `eastbound and westbound shifts are normalised`() {
        val westbound = JetLagPlanner.plan(-8 * 3600, 8 * 3600)
        assertTrue(westbound.significant)
        assertFalse(westbound.eastbound)
        assertEquals(-8.0, westbound.shiftHours, 0.01)
        assertEquals(5, westbound.nights)
        assertEquals(90, westbound.nightlyMinutes)

        val eastbound = JetLagPlanner.plan(0, 8 * 3600)
        assertTrue(eastbound.eastbound)
        assertEquals(8.0, eastbound.shiftHours, 0.01)
    }

    @Test
    fun `small shifts do not need a plan`() {
        val plan = JetLagPlanner.plan(0, 3600)
        assertFalse(plan.significant)
        assertEquals(0, plan.nights)
    }
}
