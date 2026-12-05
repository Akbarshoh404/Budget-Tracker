package uz.angrykitten.pulchi.testing

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import java.io.File
import java.util.UUID

/**
 * A [UserPreferences] over its OWN DataStore file and scope, so tests never share the
 * process-wide production store (whose file lives in the first Robolectric test's temp dir and
 * breaks later tests on Windows with AccessDeniedException on `*.preferences_pb.tmp`).
 * [close] stops the store and deletes its file.
 */
class IsolatedPreferences(context: Context = ApplicationProvider.getApplicationContext()) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val file: File = File(context.filesDir, "datastore/test_prefs_${UUID.randomUUID()}.preferences_pb")
    val prefs: UserPreferences = UserPreferences.forTest(file, scope)

    override fun close() {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        file.delete()
    }
}
