package com.example

import com.example.core.BiasharaFormatters
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun vatInclusive_calculation_isExact() {
    val (tax, total) = BiasharaFormatters.calculateTaxPortion(
      netAfterDiscount = 1160.0,
      taxRatePercent = 16.0,
      taxInclusive = true
    )
    assertEquals(160.0, tax, 0.01)
    assertEquals(1160.0, total, 0.01)
  }

  @Test
  fun vatExclusive_calculation_addsTax() {
    val (tax, total) = BiasharaFormatters.calculateTaxPortion(
      netAfterDiscount = 1000.0,
      taxRatePercent = 16.0,
      taxInclusive = false
    )
    assertEquals(160.0, tax, 0.01)
    assertEquals(1160.0, total, 0.01)
  }
}
