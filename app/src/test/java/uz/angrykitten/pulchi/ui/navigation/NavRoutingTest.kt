package uz.angrykitten.pulchi.ui.navigation

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.net.URLEncoder

class NavRoutingTest {

    // ── Launch intent parsing ──

    @Test
    fun `notification targets map to destinations`() {
        assertEquals(LaunchRequest.Home, LaunchRequest.parse("HOME", null))
        assertEquals(LaunchRequest.Budgets, LaunchRequest.parse("BUDGETS", null))
        assertEquals(LaunchRequest.Budgets, LaunchRequest.parse(" budgets ", null))
        assertEquals(LaunchRequest.QuickAdd(TransactionType.EXPENSE), LaunchRequest.parse("QUICK_ADD", null))
    }

    @Test
    fun `quick add type wins over a target and unknown types open the default tab`() {
        assertEquals(LaunchRequest.QuickAdd(TransactionType.INCOME), LaunchRequest.parse("HOME", "INCOME"))
        assertEquals(LaunchRequest.QuickAdd(TransactionType.EXPENSE), LaunchRequest.parse(null, "EXPENSE"))
        assertEquals(LaunchRequest.QuickAdd(null), LaunchRequest.parse(null, "LOAN"))
    }

    @Test
    fun `nothing or garbage routes nowhere`() {
        assertNull(LaunchRequest.parse(null, null))
        assertNull(LaunchRequest.parse("SETTINGS_NOPE", null))
        assertNull(LaunchRequest.parse("", null))
    }

    // ── Search drill-down route ──

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    @Test
    fun `plain search has no query`() {
        assertEquals("search", searchRoute(null, null, null, null, ::enc))
        assertEquals("search", searchRoute(-1L, "  ", -1L, -1L, ::enc))
    }

    @Test
    fun `category drill-down carries id and period`() {
        assertEquals(
            "search?categoryId=7&from=1000&to=2000",
            searchRoute(7L, null, 1000L, 2000L, ::enc)
        )
    }

    @Test
    fun `payee is url encoded`() {
        val route = searchRoute(null, "Korzinka & Co", 0L, 99L, ::enc)
        assertEquals("search?payee=Korzinka%20%26%20Co&from=0&to=99", route)
        assertTrue(Screen.Search.route.startsWith("search?categoryId={categoryId}"))
    }

    // ── Tab bar fitting ──

    @Test
    fun `360dp phone leaves room for a label in compact mode`() {
        // 360dp screen minus 12dp side margins on both sides.
        val room = TabBarMetrics.labelRoom(336.dp, tabCount = 4, metrics = TabBarMetrics.Compact)
        assertTrue("room was $room", room >= 56.dp)
        val regular = TabBarMetrics.labelRoom(336.dp, tabCount = 4, metrics = TabBarMetrics.Regular)
        assertTrue(regular < room)
    }

    @Test
    fun `open tab with a label filling the room exactly fits the bar`() {
        for (metrics in listOf(TabBarMetrics.Compact, TabBarMetrics.Regular)) {
            val bar = 344.dp
            val room = TabBarMetrics.labelRoom(bar, tabCount = 4, metrics = metrics)
            val used = TabBarMetrics.BarPadding * 2 + TabBarMetrics.Spacing * 4 +
                metrics.orbSize + metrics.orbPadding * 2 +
                metrics.tabWidth * 3 + TabBarMetrics.openWidth(room, metrics)
            assertTrue("used $used > $bar", used <= bar + 0.01.dp)
        }
    }

    @Test
    fun `open tab is never narrower than a closed one`() {
        for (metrics in listOf(TabBarMetrics.Compact, TabBarMetrics.Regular)) {
            assertTrue(TabBarMetrics.openWidth(0.dp, metrics) >= metrics.tabWidth)
        }
    }

    @Test
    fun `label room never goes negative`() {
        assertEquals(0.dp, TabBarMetrics.labelRoom(120.dp, tabCount = 4, metrics = TabBarMetrics.Regular))
    }
}
