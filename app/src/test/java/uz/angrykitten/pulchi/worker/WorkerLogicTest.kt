package uz.angrykitten.pulchi.worker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class WorkerLogicTest {

    @Test
    fun `budget alert threshold returns null below 80 percent`() {
        assertNull(BudgetAlertEvaluator.evaluate(spent = 79.9, limit = 100.0))
        assertNull(BudgetAlertEvaluator.evaluate(spent = 50.0, limit = 0.0))
    }

    @Test
    fun `budget alert threshold returns WARNING_80 between 80 and 99 percent`() {
        assertEquals(
            BudgetAlertLevel.WARNING_80,
            BudgetAlertEvaluator.evaluate(spent = 80.01, limit = 100.0)
        )
        assertEquals(
            BudgetAlertLevel.WARNING_80,
            BudgetAlertEvaluator.evaluate(spent = 99.99, limit = 100.0)
        )
    }

    @Test
    fun `budget alert threshold returns EXCEEDED_100 at or above 100 percent`() {
        assertEquals(
            BudgetAlertLevel.EXCEEDED_100,
            BudgetAlertEvaluator.evaluate(spent = 100.0, limit = 100.0)
        )
        assertEquals(
            BudgetAlertLevel.EXCEEDED_100,
            BudgetAlertEvaluator.evaluate(spent = 145.0, limit = 100.0)
        )
    }

    @Test
    fun `initial delay computes positive milliseconds to next target hour and minute`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 18, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val delaySameDay = WorkScheduler.computeInitialDelayMillis(targetHour = 20, targetMinute = 0, now = now)
        assertEquals(2 * 60 * 60 * 1000L, delaySameDay)

        val delayNextDay = WorkScheduler.computeInitialDelayMillis(targetHour = 9, targetMinute = 0, now = now)
        assertEquals(15 * 60 * 60 * 1000L, delayNextDay)
    }
}
