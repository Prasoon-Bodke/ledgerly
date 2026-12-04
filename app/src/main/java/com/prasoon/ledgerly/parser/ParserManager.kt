package com.prasoon.ledgerly.parser

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ParserManager @Inject constructor(
    private val hdfcParser: HdfcParser,
    private val iciciParser: IciciParser,
    private val sbiParser: SbiParser,
    private val axisParser: AxisParser,
    private val kotakParser: KotakParser,
    private val googlePayParser: GooglePayParser,
    private val phonePeParser: PhonePeParser,
    private val paytmParser: PaytmParser,
    private val genericParser: GenericUpiParser
) {
    private val parsers = listOf(
        hdfcParser,
        iciciParser,
        sbiParser,
        axisParser,
        kotakParser,
        googlePayParser,
        phonePeParser,
        paytmParser,
        genericParser // Generic parser should be last as fallback
    )

    fun parse(sender: String, body: String): ParsedTransaction? {
        for (parser in parsers) {
            if (parser.canParse(sender, body)) {
                val result = parser.parse(sender, body)
                if (result != null) {
                    return result
                }
            }
        }
        return null
    }
}