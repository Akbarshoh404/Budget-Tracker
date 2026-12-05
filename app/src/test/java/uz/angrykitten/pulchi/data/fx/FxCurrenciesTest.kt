package uz.angrykitten.pulchi.data.fx

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FxCurrenciesTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `registry order, codes and decimals`() {
        assertEquals(listOf("UZS", "$", "€", "₽", "₸", "£", "₺", "₹", "₩", "¥"), FxCurrencies.supportedSymbols)
        assertEquals("USD", FxCurrencies.isoFor("$"))
        assertEquals("USD", FxCurrencies.isoFor("usd"))
        assertEquals("CHF", FxCurrencies.isoFor("chf"))
        assertNull(FxCurrencies.isoFor("dollars"))
        assertEquals("$", FxCurrencies.symbolForIso("usd"))
        assertEquals(0, FxCurrencies.decimals("UZS"))
        assertEquals(0, FxCurrencies.decimals("¥"))
        assertEquals(0, FxCurrencies.decimals("KRW"))
        assertEquals(2, FxCurrencies.decimals("€"))
        assertEquals(listOf("UZS", "$", "¥", "CHF"), FxCurrencies.sortSymbols(listOf("CHF", "¥", "$", "UZS", "$")))
        FxCurrencies.all.forEach { assertTrue(it.iso, FxCurrencies.bundledUsdRates.containsKey(it.iso)) }
    }

    @Test
    fun `english names and short labels`() {
        assertEquals("Uzbek som", FxCurrencies.displayName(ctx, "UZS"))
        assertEquals("so'm", FxCurrencies.shortLabel(ctx, "UZS"))
        assertEquals("$", FxCurrencies.shortLabel(ctx, "USD"))
        assertEquals("CHF", FxCurrencies.displayName(ctx, "CHF"))
    }

    @Test
    @Config(qualifiers = "ru")
    fun `russian names`() {
        assertEquals("Узбекский сум", FxCurrencies.displayName(ctx, "UZS"))
        assertEquals("сум", FxCurrencies.shortLabel(ctx, "UZS"))
    }

    @Test
    @Config(qualifiers = "uz")
    fun `uzbek names`() {
        assertEquals("O'zbek so'mi", FxCurrencies.displayName(ctx, "UZS"))
        assertEquals("so'm", FxCurrencies.shortLabel(ctx, "UZS"))
    }
}
