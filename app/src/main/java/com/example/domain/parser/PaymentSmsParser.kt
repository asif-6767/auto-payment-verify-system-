package com.example.domain.parser

import java.util.Locale

class PaymentSmsParser(
    private val rules: List<SmsFormatRule> = defaultRules()
) {
    fun supportedFormats(): List<SmsFormatRule> = rules

    fun parse(
        messageBody: String,
        smsSender: String? = null,
        fallbackTimestampMs: Long = System.currentTimeMillis()
    ): ParseOutcome {
        val body = messageBody.trim()
        if (body.isEmpty()) {
            return ParseOutcome.Ignored("Empty message")
        }

        val lower = body.lowercase(Locale.US)

        if (SENSITIVE_OR_NON_PAYMENT_KEYWORDS.any { lower.contains(it) }) {
            return ParseOutcome.Ignored("Ignored OTP/security/non-payment message")
        }

        if (FAILURE_OR_REVERSAL_KEYWORDS.any { lower.contains(it) }) {
            return ParseOutcome.Ignored("Ignored failed, pending, or reversed transaction")
        }

        if (OUTGOING_KEYWORDS.any { lower.contains(it) }) {
            return ParseOutcome.Ignored("Ignored outgoing transfer or payment")
        }

        for (rule in rules) {
            val parsed = rule.tryParse(body, smsSender, fallbackTimestampMs)
            if (parsed != null && parsed.direction == PaymentDirection.INCOMING && parsed.amountMinorUnits > 0L) {
                return ParseOutcome.Matched(parsed)
            }
        }

        return ParseOutcome.Ignored("Message does not match any supported incoming payment format")
    }

    companion object {
        private val SENSITIVE_OR_NON_PAYMENT_KEYWORDS = listOf(
            "otp",
            "one time",
            "verification code",
            "pin",
            "password",
            "do not share",
            "secret code",
            "login code"
        )

        private val FAILURE_OR_REVERSAL_KEYWORDS = listOf(
            "failed",
            "unsuccessful",
            "cancelled",
            "canceled",
            "declined",
            "rejected",
            "reversed",
            "pending",
            "expired"
        )

        private val OUTGOING_KEYWORDS = listOf(
            "you have sent",
            "send money",
            "cash out",
            "cash-out",
            "debited",
            "withdrawn",
            "deducted",
            "mobile recharge",
            "recharge of",
            "transferred to",
            "paid tk",
            "you have paid"
        )

        fun defaultRules(): List<SmsFormatRule> = listOf(
            StandardMfsReceiveRule(),
            CashInReceiveRule(),
            MerchantPaymentReceivedRule(),
            NagadReceiveRule(),
            RocketReceiveRule(),
            UpayReceiveRule()
        )
    }
}

/**
 * Matches standard MFS incoming transfer messages such as:
 * "You have received Tk 120.00 from 01773108169. Fee Tk 0.00. Balance Tk 120.00. TrxID DLF2V3B4AI at 15/12/2026 16:58"
 */
class StandardMfsReceiveRule : SmsFormatRule {
    override val formatId: String = "MFS_RECEIVE_TK_V1"
    override val displayName: String = "Standard Incoming Transfer (bKash / MFS)"
    override val paymentMethod: String = "bKash"
    override val examplePattern: String =
        "You have received Tk 120.00 from 01773108169. Fee Tk 0.00. Balance Tk 120.00. TrxID DLF2V3B4AI at 15/12/2026 16:58"

    private val pattern = Regex(
        pattern = """(?is)\byou\s+have\s+received\s+(Tk|BDT|৳)\s*([0-9,]+(?:\.[0-9]{1,2})?)\s+from\s+([A-Za-z0-9+\-_]+).*?\bTrxID\s*[:#]?\s*([A-Za-z0-9]{6,24})(?:\s+at\s+([0-9]{2}[/-][0-9]{2}[/-][0-9]{2,4}\s+[0-9]{2}:[0-9]{2}(?::[0-9]{2})?))?"""
    )

    override fun tryParse(
        messageBody: String,
        smsSender: String?,
        fallbackTimestampMs: Long
    ): ParsedPayment? {
        val match = pattern.find(messageBody) ?: return null
        val currency = ParserUtils.normalizeCurrency(match.groupValues[1])
        val amountMinor = ParserUtils.parseMinorUnits(match.groupValues[2]) ?: return null
        val senderRef = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
        val trxId = ParserUtils.sanitizeTrxId(match.groupValues[4])
        val timestampMs = ParserUtils.parseDateTimeMs(
            match.groupValues.getOrNull(5),
            fallbackTimestampMs
        )
        val method = detectMethodFromSender(smsSender, defaultMethod = paymentMethod)

        return ParsedPayment(
            trxId = trxId,
            amountMinorUnits = amountMinor,
            currency = currency,
            senderReference = senderRef,
            direction = PaymentDirection.INCOMING,
            receivedTimestampMs = timestampMs,
            paymentMethod = method,
            formatId = formatId
        )
    }
}

class CashInReceiveRule : SmsFormatRule {
    override val formatId: String = "MFS_CASH_IN_V1"
    override val displayName: String = "Cash In Confirmation"
    override val paymentMethod: String = "bKash Cash In"
    override val examplePattern: String =
        "Cash In Tk 500.00 from 01812345678 successful. Fee Tk 0.00. Balance Tk 620.00. TrxID ABC987XYZ1 at 15/12/2026 18:10"

    private val pattern = Regex(
        pattern = """(?is)\bcash\s+in\s+(Tk|BDT|৳)\s*([0-9,]+(?:\.[0-9]{1,2})?)\s+from\s+([A-Za-z0-9+\-_]+)\s+successful.*?\bTrxID\s*[:#]?\s*([A-Za-z0-9]{6,24})(?:\s+at\s+([0-9]{2}[/-][0-9]{2}[/-][0-9]{2,4}\s+[0-9]{2}:[0-9]{2}(?::[0-9]{2})?))?"""
    )

    override fun tryParse(
        messageBody: String,
        smsSender: String?,
        fallbackTimestampMs: Long
    ): ParsedPayment? {
        val match = pattern.find(messageBody) ?: return null
        val currency = ParserUtils.normalizeCurrency(match.groupValues[1])
        val amountMinor = ParserUtils.parseMinorUnits(match.groupValues[2]) ?: return null
        val senderRef = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
        val trxId = ParserUtils.sanitizeTrxId(match.groupValues[4])
        val timestampMs = ParserUtils.parseDateTimeMs(
            match.groupValues.getOrNull(5),
            fallbackTimestampMs
        )

        return ParsedPayment(
            trxId = trxId,
            amountMinorUnits = amountMinor,
            currency = currency,
            senderReference = senderRef,
            direction = PaymentDirection.INCOMING,
            receivedTimestampMs = timestampMs,
            paymentMethod = detectMethodFromSender(smsSender, paymentMethod),
            formatId = formatId
        )
    }
}

class MerchantPaymentReceivedRule : SmsFormatRule {
    override val formatId: String = "MFS_MERCHANT_PAYMENT_V1"
    override val displayName: String = "Incoming Merchant / Wallet Payment"
    override val paymentMethod: String = "Merchant Payment"
    override val examplePattern: String =
        "You have received payment Tk 350.00 from 01911223344. Reference: INV-42. TrxID MP9912AB at 15/12/2026 19:05"

    private val pattern = Regex(
        pattern = """(?is)\b(?:you\s+have\s+received\s+payment|payment\s+received(?:\s+of)?)\s+(Tk|BDT|৳)\s*([0-9,]+(?:\.[0-9]{1,2})?)\s+from\s+([A-Za-z0-9+\-_]+).*?\bTrxID\s*[:#]?\s*([A-Za-z0-9]{6,24})(?:\s+at\s+([0-9]{2}[/-][0-9]{2}[/-][0-9]{2,4}\s+[0-9]{2}:[0-9]{2}(?::[0-9]{2})?))?"""
    )

    override fun tryParse(
        messageBody: String,
        smsSender: String?,
        fallbackTimestampMs: Long
    ): ParsedPayment? {
        val match = pattern.find(messageBody) ?: return null
        val currency = ParserUtils.normalizeCurrency(match.groupValues[1])
        val amountMinor = ParserUtils.parseMinorUnits(match.groupValues[2]) ?: return null
        val senderRef = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
        val trxId = ParserUtils.sanitizeTrxId(match.groupValues[4])
        val timestampMs = ParserUtils.parseDateTimeMs(
            match.groupValues.getOrNull(5),
            fallbackTimestampMs
        )

        return ParsedPayment(
            trxId = trxId,
            amountMinorUnits = amountMinor,
            currency = currency,
            senderReference = senderRef,
            direction = PaymentDirection.INCOMING,
            receivedTimestampMs = timestampMs,
            paymentMethod = detectMethodFromSender(smsSender, paymentMethod),
            formatId = formatId
        )
    }
}

class NagadReceiveRule : SmsFormatRule {
    override val formatId: String = "NAGAD_MONEY_RECEIVED_V1"
    override val displayName: String = "Nagad Money Received"
    override val paymentMethod: String = "Nagad"
    override val examplePattern: String =
        "Money Received. Amount: Tk 250.00 Sender: 01700001111 Ref: N/A TxnID: 72AB9C10 Date & Time: 15/12/2026 17:15"

    private val pattern = Regex(
        pattern = """(?is)\bmoney\s+received\.?\s*amount:\s*(Tk|BDT|৳)\s*([0-9,]+(?:\.[0-9]{1,2})?)\s*(?:sender|from):\s*([A-Za-z0-9+\-_]+).*?\bTxnID:\s*([A-Za-z0-9]{6,24})(?:.*?\bDate\s*&?\s*Time:\s*([0-9]{2}[/-][0-9]{2}[/-][0-9]{2,4}\s+[0-9]{2}:[0-9]{2}(?::[0-9]{2})?))?"""
    )

    override fun tryParse(
        messageBody: String,
        smsSender: String?,
        fallbackTimestampMs: Long
    ): ParsedPayment? {
        val match = pattern.find(messageBody) ?: return null
        val currency = ParserUtils.normalizeCurrency(match.groupValues[1])
        val amountMinor = ParserUtils.parseMinorUnits(match.groupValues[2]) ?: return null
        val senderRef = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
        val trxId = ParserUtils.sanitizeTrxId(match.groupValues[4])
        val timestampMs = ParserUtils.parseDateTimeMs(
            match.groupValues.getOrNull(5),
            fallbackTimestampMs
        )

        return ParsedPayment(
            trxId = trxId,
            amountMinorUnits = amountMinor,
            currency = currency,
            senderReference = senderRef,
            direction = PaymentDirection.INCOMING,
            receivedTimestampMs = timestampMs,
            paymentMethod = paymentMethod,
            formatId = formatId
        )
    }
}

class RocketReceiveRule : SmsFormatRule {
    override val formatId: String = "ROCKET_CREDIT_V1"
    override val displayName: String = "Rocket / DBBL Incoming Credit"
    override val paymentMethod: String = "Rocket"
    override val examplePattern: String =
        "Your A/C credited Tk 1000.00 from 01899887766. TxnId: RKT882211 at 15/12/2026 14:20"

    private val pattern = Regex(
        pattern = """(?is)\b(?:credited|received)\s+(Tk|BDT|৳)\s*([0-9,]+(?:\.[0-9]{1,2})?)(?:\s+from\s+([A-Za-z0-9+\-_]+))?.*?\bTxnId\s*[:#]?\s*([A-Za-z0-9]{6,24})(?:\s+at\s+([0-9]{2}[/-][0-9]{2}[/-][0-9]{2,4}\s+[0-9]{2}:[0-9]{2}(?::[0-9]{2})?))?"""
    )

    override fun tryParse(
        messageBody: String,
        smsSender: String?,
        fallbackTimestampMs: Long
    ): ParsedPayment? {
        val match = pattern.find(messageBody) ?: return null
        val currency = ParserUtils.normalizeCurrency(match.groupValues[1])
        val amountMinor = ParserUtils.parseMinorUnits(match.groupValues[2]) ?: return null
        val senderRef = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
        val trxId = ParserUtils.sanitizeTrxId(match.groupValues[4])
        val timestampMs = ParserUtils.parseDateTimeMs(
            match.groupValues.getOrNull(5),
            fallbackTimestampMs
        )

        return ParsedPayment(
            trxId = trxId,
            amountMinorUnits = amountMinor,
            currency = currency,
            senderReference = senderRef,
            direction = PaymentDirection.INCOMING,
            receivedTimestampMs = timestampMs,
            paymentMethod = detectMethodFromSender(smsSender, paymentMethod),
            formatId = formatId
        )
    }
}

class UpayReceiveRule : SmsFormatRule {
    override val formatId: String = "UPAY_RECEIVE_V1"
    override val displayName: String = "Upay Money Received"
    override val paymentMethod: String = "Upay"
    override val examplePattern: String =
        "Upay: You have received Tk 200.00 from 01611223344. TrxID UPAY12345 at 15/12/2026 12:30"

    private val pattern = Regex(
        pattern = """(?is)\bupay\b.*?\breceived\s+(Tk|BDT|৳)\s*([0-9,]+(?:\.[0-9]{1,2})?)\s+from\s+([A-Za-z0-9+\-_]+).*?\bTrxID\s*[:#]?\s*([A-Za-z0-9]{6,24})(?:\s+at\s+([0-9]{2}[/-][0-9]{2}[/-][0-9]{2,4}\s+[0-9]{2}:[0-9]{2}(?::[0-9]{2})?))?"""
    )

    override fun tryParse(
        messageBody: String,
        smsSender: String?,
        fallbackTimestampMs: Long
    ): ParsedPayment? {
        val match = pattern.find(messageBody) ?: return null
        val currency = ParserUtils.normalizeCurrency(match.groupValues[1])
        val amountMinor = ParserUtils.parseMinorUnits(match.groupValues[2]) ?: return null
        val senderRef = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
        val trxId = ParserUtils.sanitizeTrxId(match.groupValues[4])
        val timestampMs = ParserUtils.parseDateTimeMs(
            match.groupValues.getOrNull(5),
            fallbackTimestampMs
        )

        return ParsedPayment(
            trxId = trxId,
            amountMinorUnits = amountMinor,
            currency = currency,
            senderReference = senderRef,
            direction = PaymentDirection.INCOMING,
            receivedTimestampMs = timestampMs,
            paymentMethod = paymentMethod,
            formatId = formatId
        )
    }
}

private fun detectMethodFromSender(smsSender: String?, defaultMethod: String): String {
    val normalized = smsSender?.trim()?.lowercase(Locale.US).orEmpty()
    return when {
        normalized.contains("bkash") -> "bKash"
        normalized.contains("nagad") -> "Nagad"
        normalized.contains("rocket") || normalized.contains("16216") -> "Rocket"
        normalized.contains("upay") -> "Upay"
        else -> defaultMethod
    }
}
