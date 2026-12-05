package uz.angrykitten.pulchi.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Realistic (hand-written) notification samples in RU / UZ / EN for every supported format. */
class CaptureParsersTest {

    private val payme = CaptureSources.find("uz.dida.payme")!!
    private val click = CaptureSources.find("air.com.ssdsoftwaregroup.clickuz")!!
    private val uzum = CaptureSources.find("uz.uzum.bank")!!
    private val kapital = CaptureSources.find("uz.kapitalbank.android")!!
    private val bank = CaptureSources.find("uz.nbu.mobile")!!
    private val sms = CaptureSources.find("com.google.android.apps.messaging")!!
    private val custom = CaptureSource("uz.mybank.app", "uz.mybank.app", SourceKind.CUSTOM)

    private fun check(
        p: ParsedPayment?,
        minor: Long,
        currency: String,
        merchant: String?,
        dir: CaptureDirection = CaptureDirection.DEBIT,
        card: String? = null
    ) {
        assertNotNull("expected a payment", p)
        p!!
        assertEquals("amount", minor, p.amountMinor)
        assertEquals("currency", currency, p.currency)
        if (merchant != null) assertEquals("merchant", merchant, p.merchant)
        assertEquals("direction", dir, p.direction)
        assertEquals("card", card, p.cardLast4)
    }

    // ───────────── Payme ─────────────

    @Test fun `payme RU payment with merchant after colon`() = check(
        CaptureParsers.parse(payme, "Payme", "Оплата прошла успешно. Korzinka: 45 000 сум"),
        4_500_000, "UZS", "Korzinka"
    )

    @Test fun `payme RU write-off with card mask`() = check(
        CaptureParsers.parse(payme, "Списание", "Списание 120 500,00 сум с карты *4417. Получатель: Beeline"),
        12_050_000, "UZS", "Beeline", card = "4417"
    )

    @Test fun `payme UZ payment`() = check(
        CaptureParsers.parse(payme, "To‘lov amalga oshirildi", "Uzmobile — 30 000 so‘m"),
        3_000_000, "UZS", "Uzmobile"
    )

    @Test fun `payme top-up of phone is a payment not income`() = check(
        CaptureParsers.parse(payme, "Payme", "Пополнение баланса телефона Ucell на 15 000 сум"),
        1_500_000, "UZS", null
    )

    @Test fun `payme incoming transfer is income`() = check(
        CaptureParsers.parse(payme, "Payme", "Поступление 250 000 сум на карту •• 8812 от Aziz T."),
        25_000_000, "UZS", null, CaptureDirection.CREDIT, card = "8812"
    )

    // ───────────── Click ─────────────

    @Test fun `click RU payment with merchant in text`() = check(
        CaptureParsers.parse(click, "CLICK", "Оплата 45 000 сум Korzinka.uz прошла успешно"),
        4_500_000, "UZS", "Korzinka.uz"
    )

    @Test fun `click UZ payment`() = check(
        CaptureParsers.parse(click, "Click", "To'lov: Yandex Go, 23 400 so'm. Karta: *1290"),
        2_340_000, "UZS", "Yandex Go", card = "1290"
    )

    @Test fun `click EN payment`() = check(
        CaptureParsers.parse(click, "Click", "Payment successful: Evos, 67,000 UZS"),
        6_700_000, "UZS", "Evos"
    )

    @Test fun `click merchant in title`() = check(
        CaptureParsers.parse(click, "Makro", "Оплата: 189 900 сум"),
        18_990_000, "UZS", "Makro"
    )

    // ───────────── Uzum Bank ─────────────

    @Test fun `uzum RU purchase with balance`() = check(
        CaptureParsers.parse(uzum, "Uzum Bank", "Покупка 89 000 сум в Uzum Market. Карта *3021. Баланс: 1 204 500,15 сум"),
        8_900_000, "UZS", "Uzum Market", card = "3021"
    )

    @Test fun `uzum UZ purchase`() = check(
        CaptureParsers.parse(uzum, "Xarid", "Xarid: SAFIA BAKERY, 38 000 so'm. Karta ***5512. Qoldiq: 2 300 000 so'm"),
        3_800_000, "UZS", "SAFIA BAKERY", card = "5512"
    )

    @Test fun `kapitalbank variant credit with plus sign`() = check(
        CaptureParsers.parse(kapital, "Kapitalbank", "+1 500 000,00 UZS Зачисление зарплаты. Карта 8600****7788"),
        150_000_000, "UZS", null, CaptureDirection.CREDIT, card = "7788"
    )

    @Test fun `uzum dollar visa payment`() = check(
        CaptureParsers.parse(uzum, "Uzum Bank", "Payment \$12.50 at NETFLIX.COM, card *9034"),
        1_250, "$", "NETFLIX.COM", card = "9034"
    )

    // ───────────── Bank apps / SMS (Humo / Uzcard) ─────────────

    @Test fun `uzcard SMS pokupka`() = check(
        CaptureParsers.parse(sms, "UZCARD", "Pokupka: KORZINKA SUPERMARKET, 45000.00 UZS, karta: 8600****1234, 05.12.26 14:33. Balans: 1234567.89 UZS"),
        4_500_000, "UZS", "KORZINKA SUPERMARKET", card = "1234"
    )

    @Test fun `humo SMS oplata with city`() = check(
        CaptureParsers.parse(sms, "HUMO", "HUMO: Oplata 45 000,00 UZS KORZINKA SUPERMARKET>TASHKENT UZ 05.12.26 14:33 karta *4521 dostupno 1 234 567,89 UZS"),
        4_500_000, "UZS", "KORZINKA SUPERMARKET", card = "4521"
    )

    @Test fun `humo SMS popolnenie is income`() = check(
        CaptureParsers.parse(sms, "HUMO", "HUMO: Popolnenie 300 000,00 UZS P2P HUMO2HUMO 05.12.26 09:10 karta *4521 dostupno 1 534 567,89 UZS"),
        30_000_000, "UZS", null, CaptureDirection.CREDIT, card = "4521"
    )

    @Test fun `RU bank SMS spisanie`() = check(
        CaptureParsers.parse(sms, "NBU", "Списание: 75 000,00 UZS. Карта UZCARD *0098. Место: OQTEPA LAVASH. Остаток: 980 000,00 UZS"),
        7_500_000, "UZS", "OQTEPA LAVASH", card = "0098"
    )

    @Test fun `UZ bank SMS to'lov with so'm and comma grouping`() = check(
        CaptureParsers.parse(sms, "Agrobank", "Karta *3344: To‘lov 45,000 so‘m. Do‘kon: Havas. Balans: 512,300 so‘m"),
        4_500_000, "UZS", "Havas", card = "3344"
    )

    @Test fun `UZ bank SMS income kelib tushdi`() = check(
        CaptureParsers.parse(sms, "Hamkorbank", "Kartangizga *7001 1 000 000 so'm kelib tushdi. Qoldiq: 3 450 000 so'm"),
        100_000_000, "UZS", null, CaptureDirection.CREDIT, card = "7001"
    )

    @Test fun `bank app EN purchase in euro`() = check(
        CaptureParsers.parse(bank, "NBU Milliy", "Purchase 24,99 EUR at ZARA, card *5566. Available: 310,00 EUR"),
        2_499, "€", "ZARA", card = "5566"
    )

    @Test fun `bank app RU refund is income`() = check(
        CaptureParsers.parse(bank, "TBC", "Возврат 59 000 сум от Uzum Market на карту *2211"),
        5_900_000, "UZS", null, CaptureDirection.CREDIT, card = "2211"
    )

    @Test fun `bank app rubles`() = check(
        CaptureParsers.parse(bank, "Anorbank", "Оплата 1 250,50 руб. Магазин: Ozon. Карта *8080"),
        125_050, "₽", "Ozon", card = "8080"
    )

    @Test fun `USD written as currency code first`() = check(
        CaptureParsers.parse(bank, "Bank", "Списание USD 35.00, Apple.com/bill, карта *1111"),
        3_500, "$", "Apple.com/bill", card = "1111"
    )

    @Test fun `custom package uses strict generic parser`() = check(
        CaptureParsers.parse(custom, "MyBank", "Oplata 15 000 UZS, KAFE BON, karta *1212"),
        1_500_000, "UZS", "KAFE BON", card = "1212"
    )

    @Test fun `generic fallback for minus amount`() = check(
        CaptureParsers.parseGeneric("Ipak Yo'li", "Karta *6060: -27 500 UZS FIX PRICE"),
        2_750_000, "UZS", "FIX PRICE", card = "6060"
    )

    // ───────────── Not payments ─────────────

    @Test fun `OTP code is ignored`() = assertNull(
        CaptureParsers.parse(sms, "HUMO", "Kod: 482913. Oplata 45 000 UZS KORZINKA. Nikomu ne soobshayte")
    )

    @Test fun `declined payment is ignored`() = assertNull(
        CaptureParsers.parse(payme, "Payme", "Оплата 45 000 сум отклонена: недостаточно средств")
    )

    @Test fun `promo is ignored`() = assertNull(
        CaptureParsers.parse(click, "Click", "Акция! Кэшбэк до 50 000 сум за оплату коммунальных услуг")
    )

    @Test fun `balance only message is ignored`() = assertNull(
        CaptureParsers.parse(bank, "NBU", "Баланс: 1 204 500 сум")
    )

    @Test fun `chat SMS with money talk is ignored`() = assertNull(
        CaptureParsers.parse(sms, "Aziz", "Men senga 50 000 so'm berdim, ertaga qaytar")
    )

    @Test fun `no amount is ignored`() = assertNull(
        CaptureParsers.parse(payme, "Payme", "Обновите приложение до последней версии")
    )

    // ───────────── Helpers ─────────────

    @Test fun `number formats`() {
        assertEquals(4_500_000L, CaptureParsers.parseNumber("45 000,00"))
        assertEquals(4_500_000L, CaptureParsers.parseNumber("45,000"))
        assertEquals(4_500_050L, CaptureParsers.parseNumber("45.000,50"))
        assertEquals(1_250L, CaptureParsers.parseNumber("12.50"))
        assertEquals(125_000_000L, CaptureParsers.parseNumber("1 250 000"))
        assertEquals(150_000L, CaptureParsers.parseNumber("1.500"))
    }

    @Test fun `currency tokens`() {
        assertEquals("UZS", CaptureParsers.currencyOf("so‘m"))
        assertEquals("UZS", CaptureParsers.currencyOf("сум"))
        assertEquals("$", CaptureParsers.currencyOf("USD"))
        assertEquals("€", CaptureParsers.currencyOf("€"))
        assertEquals("₽", CaptureParsers.currencyOf("руб."))
    }
}
