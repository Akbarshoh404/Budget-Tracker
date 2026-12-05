package uz.angrykitten.pulchi.ui.screens.split

import androidx.compose.runtime.Immutable
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.util.plainAmount

enum class FriendSplitMode { EQUAL, CUSTOM }

/** One friend's part of a bill, in the bill's (wallet's) currency. */
@Immutable
data class FriendShare(val name: String, val minor: Long)

/** How a bill is shared: your part stays an expense, each friend's part becomes a loan to them. */
@Immutable
data class FriendSplitResult(val totalMinor: Long, val myShareMinor: Long, val friends: List<FriendShare>) {
    val friendsMinor: Long get() = friends.sumOf { it.minor }

    /** Saveable: someone to split with, every part positive, your part positive, parts add up. */
    val isValid: Boolean
        get() = totalMinor > 0L && friends.isNotEmpty() && friends.all { it.minor > 0L && it.name.isNotBlank() } &&
            friends.map { loanPersonKey(it.name) }.distinct().size == friends.size &&
            myShareMinor > 0L && myShareMinor + friendsMinor == totalMinor
}

/** Pure money maths for "Split with friends" (unit-tested). */
object FriendSplitMath {
    /** Smallest amount a share can be in minor units: whole units for 0-decimal currencies (UZS). */
    fun unitFor(decimals: Int): Long = if (decimals <= 0) 100L else 1L

    /**
     * Equal shares between you and [friends]. Each friend gets the total divided by everyone,
     * rounded DOWN to the currency's unit; the remainder (rounding) stays with you.
     */
    fun equal(totalMinor: Long, friends: List<String>, decimals: Int): FriendSplitResult {
        if (friends.isEmpty() || totalMinor <= 0L) return FriendSplitResult(totalMinor, totalMinor.coerceAtLeast(0L), emptyList())
        val unit = unitFor(decimals)
        val people = friends.size + 1
        val each = (totalMinor / people / unit) * unit
        val shares = friends.map { FriendShare(it.trim(), each) }
        return FriendSplitResult(totalMinor, totalMinor - each * friends.size, shares)
    }

    /** Custom amounts per friend; you keep what is left (negative = friends' parts exceed the bill). */
    fun custom(totalMinor: Long, shares: List<FriendShare>): FriendSplitResult =
        FriendSplitResult(totalMinor, totalMinor - shares.sumOf { it.minor }, shares.map { it.copy(name = it.name.trim()) })
}

/** A friend picked in the editor; [amountExpr] is the typed custom amount (CUSTOM mode). */
@Immutable
data class FriendDraft(val name: String, val amountExpr: String = "")

/** Editor state for "Split with friends" (add sheet and transaction detail). */
@Immutable
data class FriendSplitDraft(
    val enabled: Boolean = false,
    val mode: FriendSplitMode = FriendSplitMode.EQUAL,
    val friends: List<FriendDraft> = emptyList()
) {
    val active: Boolean get() = enabled && friends.isNotEmpty()

    fun result(totalMinor: Long, decimals: Int): FriendSplitResult = when (mode) {
        FriendSplitMode.EQUAL -> FriendSplitMath.equal(totalMinor, friends.map { it.name }, decimals)
        FriendSplitMode.CUSTOM -> FriendSplitMath.custom(totalMinor, friends.map { FriendShare(it.name, parseAmountMinor(it.amountExpr)) })
    }

    fun withEnabled(on: Boolean): FriendSplitDraft = copy(enabled = on)

    /** Adds a friend (same person twice is ignored, names are trimmed and capitalised). */
    fun withFriend(name: String): FriendSplitDraft {
        val clean = name.trim().replaceFirstChar { it.uppercaseChar() }
        if (clean.isEmpty() || friends.any { loanPersonKey(it.name) == loanPersonKey(clean) }) return this
        return copy(friends = friends + FriendDraft(clean), enabled = true)
    }

    fun withoutFriend(index: Int): FriendSplitDraft =
        if (index !in friends.indices) this else copy(friends = friends.toMutableList().also { it.removeAt(index) })

    fun withAmount(index: Int, expr: String): FriendSplitDraft =
        if (index !in friends.indices) this
        else copy(friends = friends.toMutableList().also { it[index] = it[index].copy(amountExpr = expr) }, mode = FriendSplitMode.CUSTOM)

    /** Switching to CUSTOM pre-fills each friend with their equal share so the user only adjusts. */
    fun withMode(next: FriendSplitMode, totalMinor: Long, decimals: Int): FriendSplitDraft {
        if (next == mode) return this
        if (next == FriendSplitMode.EQUAL) return copy(mode = next)
        val eq = FriendSplitMath.equal(totalMinor, friends.map { it.name }, decimals)
        return copy(
            mode = next,
            friends = friends.mapIndexed { i, f ->
                f.copy(amountExpr = f.amountExpr.ifBlank { eq.friends.getOrNull(i)?.minor?.let(::plainAmount).orEmpty() })
            }
        )
    }
}
