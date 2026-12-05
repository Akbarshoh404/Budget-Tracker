package uz.angrykitten.pulchi.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import uz.angrykitten.pulchi.ui.util.currentCycleYearMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar

/**
 * Waits for the first value matching [predicate] — event-driven, no sleeps. Room delivers on its
 * own threads, so the wait runs against a WALL-CLOCK timeout (on Dispatchers.Default) instead of
 * runTest's virtual clock, which would otherwise skip straight to the timeout while idle.
 * The failure message shows the last value seen.
 */
suspend fun <T> Flow<T>.await(
    what: String = "a matching value",
    timeoutMs: Long = 10_000L,
    predicate: (T) -> Boolean
): T {
    var last: Any? = "<nothing emitted>"
    return try {
        withContext(Dispatchers.Default) {
            withTimeout(timeoutMs) { first { last = it; predicate(it) } }
        }
    } catch (e: TimeoutCancellationException) {
        throw AssertionError("Timed out waiting for $what; last value: $last")
    }
}

/** Runs [start] with a callback and waits (wall clock) until the callback fires. */
suspend fun <T> awaitCallback(what: String = "callback", timeoutMs: Long = 10_000L, start: ((T) -> Unit) -> Unit): T {
    val done = CompletableDeferred<T>()
    start { done.complete(it) }
    return try {
        withContext(Dispatchers.Default) { withTimeout(timeoutMs) { done.await() } }
    } catch (e: TimeoutCancellationException) {
        throw AssertionError("Timed out waiting for $what")
    }
}

/** Budget-cycle bounds for "now", computed with the app's own date helpers. */
data class Cycle(val year: Int, val month: Int, val start: Long, val end: Long) {
    companion object {
        fun current(startDay: Int): Cycle {
            val (y, m) = currentCycleYearMonth(startDay)
            val (s, e) = getMonthRange(y, m, startDay)
            return Cycle(y, m, s, e)
        }

        fun previous(startDay: Int): Cycle {
            val c = current(startDay)
            val cal = Calendar.getInstance().apply { clear(); set(c.year, c.month - 1, 1); add(Calendar.MONTH, -1) }
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val (s, e) = getMonthRange(y, m, startDay)
            return Cycle(y, m, s, e)
        }
    }
}

const val DAY_MS = 24L * 60 * 60 * 1000

/**
 * `runTest` for ViewModel tests. Robolectric tests elsewhere in the suite run the real Hilt
 * application, whose background work can throw after its test ended; kotlinx-coroutines-test then
 * blames the NEXT runTest with UncaughtExceptionsBeforeTest before its body even starts. That is
 * not this test's failure, so it is logged and the (not yet started) test is run once more.
 */
fun runVmTest(body: suspend TestScope.() -> Unit): TestResult = try {
    runTest(timeout = 60.seconds, testBody = body)
} catch (e: IllegalStateException) {
    // kotlinx.coroutines.test.UncaughtExceptionsBeforeTest is internal: match it by name.
    if (e.javaClass.simpleName != "UncaughtExceptionsBeforeTest") throw e
    System.err.println("Ignoring exceptions leaked by an earlier test: " + e.suppressed.joinToString { it.toString() })
    runTest(timeout = 60.seconds, testBody = body)
}
