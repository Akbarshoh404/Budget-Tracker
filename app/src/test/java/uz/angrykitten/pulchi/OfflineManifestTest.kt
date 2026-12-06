package uz.angrykitten.pulchi

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Pulchi is offline-first: everything works without a connection, and the only thing it ever
 * downloads is the public exchange-rate table (data/fx). These tests keep it that way.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineManifestTest {

    private val allowedPermissions = setOf(
        "android.permission.INTERNET", // exchange rates only, see networking test below
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.VIBRATE",
        "android.permission.POST_NOTIFICATIONS",
        "android.permission.USE_BIOMETRIC",
        "android.permission.USE_FINGERPRINT",
        "android.permission.WAKE_LOCK",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.SCHEDULE_EXACT_ALARM", // daily reminder on time; no data access
        "android.permission.FOREGROUND_SERVICE",
        "uz.angrykitten.pulchi.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
    )

    @Test
    fun `merged manifest requests only allow-listed permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val requested = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.toSet().orEmpty()
        val unexpected = requested - allowedPermissions
        assertTrue("Unexpected permissions (no location, contacts, storage, accounts…): $unexpected", unexpected.isEmpty())
    }

    @Test
    fun `only the exchange-rate code opens network connections`() {
        val src = File("src/main/java/uz/angrykitten/pulchi")
        assertTrue("source root not found from ${File(".").absolutePath}", src.isDirectory)
        val network = Regex("""openConnection\(|HttpURLConnection|OkHttp|Retrofit|java\.net\.Socket""")
        val offenders = src.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filterNot { it.invariantSeparatorsPath.contains("/data/fx/") }
            .filter { network.containsMatchIn(it.readText()) }
            .map { it.name }
            .toList()
        assertTrue("Network code outside data/fx: $offenders", offenders.isEmpty())
    }
}
