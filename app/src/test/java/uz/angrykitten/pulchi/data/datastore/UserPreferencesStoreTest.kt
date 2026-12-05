package uz.angrykitten.pulchi.data.datastore

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.testing.IsolatedPreferences

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class UserPreferencesStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `production store uses the exact file of the old flo_prefs delegate`() {
        val expected = context.preferencesDataStoreFile("flo_prefs")
        assertEquals(expected.absolutePath, UserPreferences.productionFile(context).absolutePath)
        assertTrue(expected.path.replace(java.io.File.separatorChar, '/').endsWith("/datastore/flo_prefs.preferences_pb"))
    }

    @Test
    fun `isolated stores never share state and persist to their own file`(): Unit = runBlocking {
        IsolatedPreferences(context).use { a ->
            IsolatedPreferences(context).use { b ->
                a.prefs.setCurrencySymbol("UZS")
                b.prefs.setCurrencySymbol("€")
                assertEquals("UZS", a.prefs.currencySymbol.first())
                assertEquals("€", b.prefs.currencySymbol.first())
                assertTrue(a.file.exists() && b.file.exists() && a.file != b.file)
            }
        }
    }
}
