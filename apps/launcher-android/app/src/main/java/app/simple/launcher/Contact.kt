package app.simple.launcher

/** A starred phone contact shown as a photo card. */
data class Contact(
    val id: Long,
    val name: String,
    /** The number to call. */
    val number: String,
    val photoUri: String?,
    /** Another number, to write to: set when [number] is a landline and the person also has a mobile. */
    val mobile: String? = null,
) {
    val textNumber: String get() = mobile ?: number

    /** Keeps name and number out of logs. */
    override fun toString() = "Contact(id=$id)"

    /** First letter, shown when the contact has no photo. */
    val initial: String get() = name.trim().take(1).uppercase()

    /** The operator's own numbers copied from the SIM card (".Horoscope", ".Météo"): listed after the people, who would be pushed down. */
    val isService: Boolean get() = name.trimStart().startsWith('.') && number.count { it.isDigit() } <= 6 // ".Maman" is a person
}

private fun dialable(number: String) =
    number.filterIndexed { i, c -> c.isDigit() || (c == '+' && i == number.indexOfFirst { !it.isWhitespace() }) }

/** Builds a `tel:` URI string keeping only digits and a leading `+`. */
fun telUri(number: String): String = "tel:${dialable(number)}"

/** Same cleaning for an `smsto:` URI (opens the messaging app with a draft). */
fun smsUri(number: String): String = "smsto:${dialable(number)}"

/**
 * A number worth dialing or texting: only digits and the usual separators (never `,` `;` `*` `#` or letters, which could
 * chain several recipients or dial a code), with at least 3 digits.
 */
fun isDialable(number: String): Boolean = plainNumber(number, atLeast = 3)

/** The same, to call: the French emergency numbers 15, 17 and 18 have two digits. */
fun isCallable(number: String): Boolean = plainNumber(number, atLeast = 2)

private fun plainNumber(number: String, atLeast: Int) = number.count { it.isDigit() } >= atLeast && number.all { it.isDigit() || it in "+ ()-." }
