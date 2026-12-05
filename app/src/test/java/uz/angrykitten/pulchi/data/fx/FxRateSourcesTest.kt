package uz.angrykitten.pulchi.data.fx

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FxRateSourcesTest {

    private val day = 24L * 60 * 60 * 1000
    private val cbuJson = """
        [{"id":69,"Code":"840","Ccy":"USD","CcyNm_EN":"US Dollar","Nominal":"1","Rate":"12750.45","Diff":"-3.1","Date":"05.12.2026"},
         {"id":21,"Code":"978","Ccy":"EUR","Nominal":"1","Rate":"13900.00","Date":"05.12.2026"},
         {"id":57,"Code":"392","Ccy":"JPY","Nominal":"10","Rate":"850.00","Date":"05.12.2026"},
         {"id":1,"Ccy":"XXX","Nominal":"1","Rate":"oops","Date":"05.12.2026"}]
    """.trimIndent()

    @Test
    fun `cbu rates become a usd based table`() {
        val r = FxRateSources.parseCbu(cbuJson)!!
        assertEquals(FxSource.CBU, r.source)
        assertEquals("05.12.2026", r.sourceDate)
        assertEquals(12750.45, r.usdRates.getValue("UZS"), 1e-9)
        assertEquals(1.0, r.usdRates.getValue("USD"), 1e-12)
        assertEquals(12750.45 / 13900.0, r.usdRates.getValue("EUR"), 1e-9)
        assertEquals(12750.45 / 85.0, r.usdRates.getValue("JPY"), 1e-9) // nominal 10
        assertFalse(r.usdRates.containsKey("XXX"))
        assertNull(FxRateSources.parseCbu("""[{"Ccy":"EUR","Rate":"13900","Nominal":"1"}]"""))
        assertNull(FxRateSources.parseCbu("<html>"))
    }

    @Test
    fun `er api parse`() {
        val r = FxRateSources.parseErApi("""{"result":"success","time_last_update_unix":1796256000,"rates":{"USD":1,"UZS":12800.5,"EUR":0.93}}""")!!
        assertEquals(12800.5, r.usdRates.getValue("UZS"), 1e-9)
        assertEquals(FxSource.OPEN_ER_API, r.source)
        assertTrue(r.sourceDate!!.matches(Regex("""\d\d\.\d\d\.\d{4}""")))
        assertNull(FxRateSources.parseErApi("""{"result":"error"}"""))
    }

    @Test
    fun `merge prefers cbu for uzs and labels the source`() {
        val cbu = FxRateSources.parseCbu(cbuJson)!!
        val er = FetchedRates(mapOf("USD" to 1.0, "UZS" to 12_800.0, "EUR" to 0.93, "GBP" to 0.8), FxSource.OPEN_ER_API, "05.12.2026")
        val merged = FxRateSources.merge(er, cbu, RateTable.Bundled)!!
        assertEquals(12750.45, merged.usdRates.getValue("UZS"), 1e-9)
        assertEquals(0.93, merged.usdRates.getValue("EUR"), 1e-9) // non-UZS from the global API
        assertEquals(FxSource.CBU, merged.source)
        assertEquals("CBU · 05.12.2026", FxStatus(source = merged.source, sourceDate = merged.sourceDate).sourceLabel)

        val onlyEr = FxRateSources.merge(er, null, RateTable.Bundled)!!
        assertEquals(12_800.0, onlyEr.usdRates.getValue("UZS"), 1e-9)
        assertEquals(FxSource.OPEN_ER_API, onlyEr.source)

        val onlyCbu = FxRateSources.merge(null, cbu, RateTable.Bundled)!!
        assertEquals(12750.45 / 13900.0, onlyCbu.usdRates.getValue("EUR"), 1e-9)
        assertTrue(onlyCbu.usdRates.keys.containsAll(FxCurrencies.bundledUsdRates.keys))

        assertNull(FxRateSources.merge(null, null, RateTable.Bundled))
    }

    @Test
    fun `sanity check rejects wild rates against a recent cache`() {
        val now = 1_800_000_000_000L
        val cached = RateTable(mapOf("USD" to 1.0, "UZS" to 12_700.0, "EUR" to 0.92), fetchedAtMs = now - day)
        val fresh = FetchedRates(mapOf("USD" to 1.0, "UZS" to 127.0, "EUR" to 0.95, "GEL" to 2.7), FxSource.OPEN_ER_API, null)
        val kept = FxRateSources.sanitize(fresh, cached, now).usdRates
        assertFalse("UZS off by 100x must be rejected", kept.containsKey("UZS"))
        assertEquals(0.95, kept.getValue("EUR"), 1e-9)
        assertEquals(2.7, kept.getValue("GEL"), 1e-9) // no reference -> accepted
        // The rejected value falls back to the cached one after merging.
        val merged = FxRateSources.merge(FxRateSources.sanitize(fresh, cached, now), null, cached)!!
        assertEquals(12_700.0, merged.usdRates.getValue("UZS"), 1e-9)
        // A 60% move against a fresh cache is rejected.
        val jump = fresh.copy(usdRates = mapOf("UZS" to 20_400.0))
        assertFalse(FxRateSources.sanitize(jump, cached, now).usdRates.containsKey("UZS"))
    }

    @Test
    fun `old bundled reference accepts big but not absurd moves`() {
        val longAfterBuild = FxCurrencies.BUNDLED_AT_MS + 90 * day
        val devalued = FetchedRates(mapOf("UZS" to 30_000.0, "RUB" to 1_000.0), FxSource.OPEN_ER_API, null)
        val kept = FxRateSources.sanitize(devalued, RateTable.Bundled, longAfterBuild).usdRates
        assertEquals(30_000.0, kept.getValue("UZS"), 1e-9) // 2.4x accepted
        assertFalse(kept.containsKey("RUB")) // >5x rejected
        // Shortly after the build the bundled table is trusted to +-50%.
        val early = FxRateSources.sanitize(devalued, RateTable.Bundled, FxCurrencies.BUNDLED_AT_MS + day).usdRates
        assertFalse(early.containsKey("UZS"))
    }

    @Test
    fun `body is capped`() {
        val small = ByteArray(1000) { 'a'.code.toByte() }
        assertEquals(1000, FxRateSources.readCapped(ByteArrayInputStream(small), FxRateSources.MAX_BODY_BYTES)!!.length)
        val big = ByteArray(FxRateSources.MAX_BODY_BYTES + 1) { 'a'.code.toByte() }
        assertNull(FxRateSources.readCapped(ByteArrayInputStream(big), FxRateSources.MAX_BODY_BYTES))
    }

    @Test
    fun `plain http is refused`() {
        assertNull(FxRateSources.httpsGet("http://cbu.uz/uz/arkhiv-kursov-valyut/json/"))
    }

    @Test
    @Config(qualifiers = "ru")
    fun `localized source label`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val label = FxFormat.sourceLabel(ctx, FxStatus(source = FxSource.CBU, sourceDate = "05.12.2026"))
        assertEquals("ЦБ Узбекистана · 05.12.2026", label)
    }
}
