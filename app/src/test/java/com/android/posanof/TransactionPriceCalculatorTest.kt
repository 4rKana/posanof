package com.android.posanof

import com.android.posanof.data.local.SettingsManager
import com.android.posanof.ui.transaction.TransactionPriceCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionPriceCalculatorTest {

    @Test
    fun `default PPN 11 percent disabled and no discount returns subtotal`() {
        val summary = TransactionPriceCalculator.calculate(
            subtotal = 50_000.0,
            discountPercent = 0,
            taxEnabled = false,
            taxPercent = SettingsManager.DEFAULT_TAX_PERCENT
        )

        assertEquals(50_000.0, summary.subtotal, 0.001)
        assertEquals(0.0, summary.discountAmount, 0.001)
        assertEquals(0.0, summary.taxAmount, 0.001)
        assertEquals(50_000.0, summary.totalAmount, 0.001)
    }

    @Test
    fun `default PPN 11 percent enabled applies tax correctly`() {
        val summary = TransactionPriceCalculator.calculate(
            subtotal = 100_000.0,
            discountPercent = 0,
            taxEnabled = true,
            taxPercent = SettingsManager.DEFAULT_TAX_PERCENT
        )

        assertEquals(0.0, summary.discountAmount, 0.001)
        assertEquals(11_000.0, summary.taxAmount, 0.001)
        assertEquals(111_000.0, summary.totalAmount, 0.001)
    }

    @Test
    fun `custom PPN percent such as 12 percent and decimal percent applies accurately`() {
        val summary12 = TransactionPriceCalculator.calculate(
            subtotal = 100_000.0,
            discountPercent = 0,
            taxEnabled = true,
            taxPercent = 12.0
        )
        assertEquals(12_000.0, summary12.taxAmount, 0.001)
        assertEquals(112_000.0, summary12.totalAmount, 0.001)

        val summaryDecimal = TransactionPriceCalculator.calculate(
            subtotal = 200_000.0,
            discountPercent = 0,
            taxEnabled = true,
            taxPercent = 10.5
        )
        assertEquals(21_000.0, summaryDecimal.taxAmount, 0.001)
        assertEquals(221_000.0, summaryDecimal.totalAmount, 0.001)
    }

    @Test
    fun `discount is applied before PPN`() {
        val summary = TransactionPriceCalculator.calculate(
            subtotal = 100_000.0,
            discountPercent = 10,
            taxEnabled = true,
            taxPercent = 11.0
        )

        // Subtotal 100.000 - Diskon 10% (10.000) = 90.000; PPN 11% x 90.000 = 9.900; Total = 99.900
        assertEquals(10_000.0, summary.discountAmount, 0.001)
        assertEquals(9_900.0, summary.taxAmount, 0.001)
        assertEquals(99_900.0, summary.totalAmount, 0.001)
    }

    @Test
    fun `out of range values are safely clamped`() {
        val summaryHigh = TransactionPriceCalculator.calculate(
            subtotal = 50_000.0,
            discountPercent = 150,
            taxEnabled = true,
            taxPercent = 200.0
        )
        assertEquals(100, summaryHigh.discountPercent)
        assertEquals(50_000.0, summaryHigh.discountAmount, 0.001)
        assertEquals(0.0, summaryHigh.taxAmount, 0.001)
        assertEquals(0.0, summaryHigh.totalAmount, 0.001)

        val summaryNegative = TransactionPriceCalculator.calculate(
            subtotal = -10_000.0,
            discountPercent = -5,
            taxEnabled = true,
            taxPercent = -10.0
        )
        assertEquals(0.0, summaryNegative.subtotal, 0.001)
        assertEquals(0, summaryNegative.discountPercent)
        assertEquals(0.0, summaryNegative.taxPercent, 0.001)
        assertEquals(0.0, summaryNegative.totalAmount, 0.001)
    }

    @Test
    fun `formatPercent formats integers and decimals cleanly`() {
        assertEquals("11%", SettingsManager.formatPercent(11.0))
        assertEquals("12%", SettingsManager.formatPercent(12.0))
        assertEquals("10.5%", SettingsManager.formatPercent(10.5))
        assertEquals("0%", SettingsManager.formatPercent(0.0))
    }
}
