package uz.angrykitten.pulchi.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.angrykitten.pulchi.worker.PulchiNotifications

class LaunchRequestLoansTest {

    @Test
    fun `LOANS target opens the loans tab`() {
        assertEquals(LaunchRequest.Loans, LaunchRequest.parse("LOANS", null))
        assertEquals(LaunchRequest.Loans, LaunchRequest.parse(" loans ", null))
    }

    @Test
    fun `every notification target parses to a launch request`() {
        PulchiNotifications.Target.entries.forEach { t ->
            assertEquals(true, LaunchRequest.parse(t.name, null) != null)
        }
    }

    @Test
    fun `notification ids per kind never collide`() {
        val ids = listOf(
            PulchiNotifications.billNotificationId(7),
            PulchiNotifications.billSoonNotificationId(7),
            PulchiNotifications.loanNotificationId(7),
            PulchiNotifications.budgetNotificationId(7),
            PulchiNotifications.ID_BUDGET_OVERALL,
            PulchiNotifications.ID_DAILY_REMINDER
        )
        assertEquals(ids.size, ids.toSet().size)
    }
}
