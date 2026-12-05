package uz.angrykitten.pulchi.data.fx

/**
 * How many [to] units one [from] unit buys (currency symbols as stored on wallets / prefs), or
 * null when unknown. Production binding (di/AppModule) reads [ExchangeRateRepository.rate];
 * tests pass a lambda.
 */
fun interface FxRateSource {
    fun rate(fromSymbol: String, toSymbol: String): Double?
}
