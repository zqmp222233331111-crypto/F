package com.example.data

/**
 * Keeps local memory storage free of passwords, OTPs, PINs, or payment card numbers.
 */
object SensitiveDataFilter {

    private val sensitiveKeywords = listOf(
        "password", "passwd", "passcode", "pin", "otp", "cvv", "cvc",
        "card number", "credit card", "debit card", "secret", "mpin",
        "পাসওয়ার্ড", "পিন", "ওটিপি", "কার্ড নম্বর", "গোপন কোড"
    )

    private val cardNumberRegex = Regex("""\b(?:\d[ -]*?){13,19}\b""")
    private val otpOrPinCodeRegex = Regex("""\b\d{4,8}\b""")

    fun isSensitiveMemoryAttempt(key: String, value: String): Boolean {
        val combined = "$key $value".lowercase()
        if (sensitiveKeywords.any { combined.contains(it) }) return true
        if (cardNumberRegex.containsMatchIn(value)) return true
        if ((combined.contains("code") || combined.contains("কোড")) &&
            otpOrPinCodeRegex.containsMatchIn(value)
        ) {
            return true
        }
        return false
    }
}
