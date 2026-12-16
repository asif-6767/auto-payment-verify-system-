package com.example

import com.example.domain.parser.ParseOutcome
import com.example.domain.parser.PaymentDirection
import com.example.domain.parser.PaymentSmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentSmsParserTest {

    private val parser = PaymentSmsParser()

    @Test
    fun `parses exact prompt incoming payment format`() {
        val sms = "You have received Tk 120.00 from 01773108169. Fee Tk 0.00. Balance Tk 120.00. TrxID DLF2V3B4AI at 15/12/2026 16:58"
        val outcome = parser.parse(sms, smsSender = "bKash")
        assertTrue(outcome is ParseOutcome.Matched)
        val payment = (outcome as ParseOutcome.Matched).payment
        assertEquals("DLF2V3B4AI", payment.trxId)
        assertEquals(12000L, payment.amountMinorUnits)
        assertEquals("Tk", payment.currency)
        assertEquals("01773108169", payment.senderReference)
        assertEquals(PaymentDirection.INCOMING, payment.direction)
        assertEquals("bKash", payment.paymentMethod)
        assertEquals("MFS_RECEIVE_TK_V1", payment.formatId)
    }

    @Test
    fun `parses nagad incoming money received format`() {
        val sms = "Money Received. Amount: Tk 2,500.50 Sender: 01700001111 Ref: N/A TxnID: 72AB9C10 Date & Time: 15/12/2026 17:15"
        val outcome = parser.parse(sms, smsSender = "NAGAD")
        assertTrue(outcome is ParseOutcome.Matched)
        val payment = (outcome as ParseOutcome.Matched).payment
        assertEquals("72AB9C10", payment.trxId)
        assertEquals(250050L, payment.amountMinorUnits)
        assertEquals("01700001111", payment.senderReference)
        assertEquals("Nagad", payment.paymentMethod)
    }

    @Test
    fun `ignores outgoing send money and cash out messages`() {
        val sentSms = "You have sent Tk 500.00 to 01773108169. Fee Tk 5.00. TrxID OUT123456 at 15/12/2026 17:00"
        val cashOutSms = "Cash Out Tk 1000.00 to 01811112222 successful. TrxID CO998877 at 15/12/2026 17:05"
        assertTrue(parser.parse(sentSms) is ParseOutcome.Ignored)
        assertTrue(parser.parse(cashOutSms) is ParseOutcome.Ignored)
    }

    @Test
    fun `ignores otp and verification messages even if trxid appears`() {
        val otpSms = "Your verification code OTP is 482910. Do not share with anyone. TrxID FAKE12345"
        assertTrue(parser.parse(otpSms) is ParseOutcome.Ignored)
    }

    @Test
    fun `ignores failed or reversed messages`() {
        val failedSms = "You have received Tk 120.00 from 01773108169 failed and reversed. TrxID FAIL12345 at 15/12/2026 16:58"
        assertTrue(parser.parse(failedSms) is ParseOutcome.Ignored)
    }

    @Test
    fun `does not treat arbitrary message with TrxID as payment`() {
        val randomSms = "Your courier package TrxID AB123456 is out for delivery today."
        assertTrue(parser.parse(randomSms) is ParseOutcome.Ignored)
    }
}
