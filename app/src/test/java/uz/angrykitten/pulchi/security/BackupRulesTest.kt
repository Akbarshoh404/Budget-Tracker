package uz.angrykitten.pulchi.security

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import uz.angrykitten.pulchi.R

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupRulesTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `android backup is disabled`() {
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    private fun tags(xmlRes: Int): List<String> {
        val parser = context.resources.getXml(xmlRes)
        val out = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                out += parser.name + (parser.getAttributeValue(null, "domain")?.let { ":$it" } ?: "")
            }
        }
        return out
    }

    @Test
    fun `backup rules include nothing and exclude database, prefs and files`() {
        for (res in listOf(R.xml.backup_rules, R.xml.data_extraction_rules)) {
            val t = tags(res)
            assertTrue("no include in $t", t.none { it.startsWith("include") })
            assertTrue("database excluded in $t", t.contains("exclude:database"))
            assertTrue("prefs/datastore excluded in $t", t.contains("exclude:sharedpref") && t.contains("exclude:file"))
        }
        val extraction = tags(R.xml.data_extraction_rules)
        assertTrue(extraction.contains("cloud-backup") && extraction.contains("device-transfer"))
    }
}
