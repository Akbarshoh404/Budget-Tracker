package uz.angrykitten.pulchi.ui.screens.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendSplitMathTest {

    @Test
    fun `equal split of 100 dollars between 3 leaves the extra cent with you`() {
        val r = FriendSplitMath.equal(100_00, listOf("Aziz", "Bek"), decimals = 2)
        assertEquals(listOf(33_33L, 33_33L), r.friends.map { it.minor })
        assertEquals(33_34L, r.myShareMinor)
        assertEquals(100_00L, r.myShareMinor + r.friendsMinor)
        assertTrue(r.isValid)
    }

    @Test
    fun `UZS shares are whole sums and the remainder stays with you`() {
        // 100,000 so'm between 3: friends 33,333 each, you 33,334 (no fractional so'm).
        val r = FriendSplitMath.equal(100_000_00, listOf("Aziz", "Bek"), decimals = 0)
        assertEquals(listOf(33_333_00L, 33_333_00L), r.friends.map { it.minor })
        assertEquals(33_334_00L, r.myShareMinor)
        assertTrue(r.friends.all { it.minor % 100L == 0L })
    }

    @Test
    fun `even split has no remainder`() {
        val r = FriendSplitMath.equal(90_00, listOf("A", "B"), decimals = 2)
        assertEquals(30_00L, r.myShareMinor)
        assertEquals(listOf(30_00L, 30_00L), r.friends.map { it.minor })
    }

    @Test
    fun `tiny bill still gives you the whole remainder`() {
        val r = FriendSplitMath.equal(2, listOf("A", "B"), decimals = 2)
        assertEquals(listOf(0L, 0L), r.friends.map { it.minor })
        assertEquals(2L, r.myShareMinor)
        assertFalse("zero shares can't become loans", r.isValid)
    }

    @Test
    fun `custom shares leave you the rest`() {
        val r = FriendSplitMath.custom(150_00, listOf(FriendShare("Aziz", 50_00), FriendShare("Bek", 25_50)))
        assertEquals(74_50L, r.myShareMinor)
        assertTrue(r.isValid)
    }

    @Test
    fun `custom shares exceeding the bill or taking all of it are invalid`() {
        assertFalse(FriendSplitMath.custom(100_00, listOf(FriendShare("A", 120_00))).isValid)
        assertFalse(FriendSplitMath.custom(100_00, listOf(FriendShare("A", 100_00))).isValid)
        assertFalse(FriendSplitMath.custom(100_00, listOf(FriendShare("A", 0))).isValid)
    }

    @Test
    fun `the same friend twice is invalid and the draft ignores duplicates`() {
        assertFalse(FriendSplitMath.custom(100_00, listOf(FriendShare("Aziz", 10_00), FriendShare(" aziz", 10_00))).isValid)
        val d = FriendSplitDraft().withFriend("aziz").withFriend("Aziz ").withFriend("bek")
        assertEquals(listOf("Aziz", "Bek"), d.friends.map { it.name })
        assertTrue(d.enabled)
    }

    @Test
    fun `switching to custom pre-fills equal shares, typing switches to custom`() {
        val d = FriendSplitDraft().withFriend("Aziz").withFriend("Bek")
            .withMode(FriendSplitMode.CUSTOM, 100_00, decimals = 2)
        assertEquals(listOf("33.33", "33.33"), d.friends.map { it.amountExpr })
        assertEquals(33_34L, d.result(100_00, 2).myShareMinor)

        val typed = FriendSplitDraft().withFriend("Aziz").withAmount(0, "40")
        assertEquals(FriendSplitMode.CUSTOM, typed.mode)
        assertEquals(60_00L, typed.result(100_00, 2).myShareMinor)
    }

    @Test
    fun `removing a friend recomputes the split`() {
        val d = FriendSplitDraft().withFriend("A").withFriend("B").withoutFriend(0)
        val r = d.result(100_00, 2)
        assertEquals(listOf("B"), r.friends.map { it.name })
        assertEquals(50_00L, r.myShareMinor)
    }
}
