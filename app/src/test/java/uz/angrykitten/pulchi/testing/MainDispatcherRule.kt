package uz.angrykitten.pulchi.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Swaps `Dispatchers.Main` (and therefore every `viewModelScope`) for a [StandardTestDispatcher]
 * for the duration of a test. `runTest { }` picks up the same scheduler automatically, so work a
 * ViewModel launches only runs when the test yields (await / advanceUntilIdle) — no real Looper.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        current = this
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
        current = null
    }

    /**
     * Runs whatever is still queued on [dispatcher] after a test body ended. Needed because
     * DataStore runs an `edit` transform in the CALLER's context: a ViewModel write still in flight
     * when the test ends would sit forever on this (no longer driven) dispatcher and wedge the
     * process-wide DataStore for every later test. Bounded; only used during teardown.
     */
    fun drain(rounds: Int = 15) {
        repeat(rounds) {
            dispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(10) // let work on other threads dispatch back here
        }
        dispatcher.scheduler.advanceUntilIdle()
    }

    companion object {
        /** The rule of the running test (null outside a test). */
        @Volatile
        var current: MainDispatcherRule? = null
            private set
    }
}
