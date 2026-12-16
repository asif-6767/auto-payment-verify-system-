package com.example.domain.parser

import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class PaymentDirection {
    INCOMING,
    OUTGOING,
    UNKNOWN
}

data class ParsedPayment(
    val trxId: String,
    val amountMinorUnits: Long,
    val currency: String,
    val senderReference: String?,
    val direction: PaymentDirection,
    val receivedTimestampMs: Long,
    val paymentMethod: String,
    val formatId: String
)

sealed interface ParseOutcome {
    data class Matched(val payment: ParsedPayment) : ParseOutcome
    data class Ignored(val reason: String) : ParseOutcome
}

interface SmsFormatRule {
    val formatId: String
    val displayName: String
    val paymentMethod: String
    val examplePattern: String
    fun tryParse(
        messageBody: String,
        smsSender: String?,
        fallbackTimestampMs: Long
    ): ParsedPayment?
}

internal object ParserUtils {
    private val dateTimeFormatters = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.US),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.US),
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm", Locale.US),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US),
        DateTimeFormatter.ofPattern("dd/MM/yy HH:mm", Locale.US)
    )

    fun parseMinorUnits(amountRaw: String): Long? {
        val cleaned = amountRaw.replace(",", "").trim()
        val decimal = cleaned.toBigDecimalOrNull() ?: return null
        if (decimal <= BigDecimal.ZERO) return null
        return runCatching {
            decimal.movePointRight(2).longValueExact()
        }.getOrNull() ?: runCatching {
            decimal.movePointRight(2).toLong()
        }.getOrNull()
    }

    fun parseDateTimeMs(dateTimeRaw: String?, fallbackMs: Long): Long {
        if (dateTimeRaw.isNullOrBlank()) return fallbackMs
        val normalized = dateTimeRaw.trim().replace(Regex("\\s+"), " ")
        for (formatter in dateTimeFormatters) {
            val parsed = runCatching {
                LocalDateTime.parse(normalized, formatter)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return fallbackMs
    }

    fun normalizeCurrency(raw: String?): String {
        return when (raw?.trim()?.uppercase(Locale.US)) {
            null, "", "TK", "TK.", "BDT", "৳" -> "Tk"
            else -> raw.trim()
        }
    }

    fun sanitizeTrxId(raw: String): String = raw.trim().uppercase(Locale.US)
}
