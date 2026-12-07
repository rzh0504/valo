package com.rzh.valo.data

import kotlin.test.Test
import kotlin.test.assertEquals

class FormatFixedTest {

    @Test
    fun `常规正负数与零补齐小数位`() {
        assertEquals("0.00", 0.0.formatFixed(2))
        assertEquals("0.29", 0.29.formatFixed(2))
        assertEquals("1.50", 1.5.formatFixed(2))
        assertEquals("-0.01", (-0.006).formatFixed(2))
        assertEquals("0.00", (-0.001).formatFixed(2))
        assertEquals("12", 12.4.formatFixed(0))
    }

    @Test
    fun `极小值不输出科学计数法`() {
        assertEquals("0.0001", 0.0001.formatFixed(4))
        assertEquals("0.00", 0.0001.formatFixed(2))
    }

    @Test
    fun `非有限值不抛异常`() {
        assertEquals("NaN", Double.NaN.formatFixed(2))
        assertEquals("NaN", Double.NaN.formatFixed(0))
        assertEquals("Infinity", Double.POSITIVE_INFINITY.formatFixed(2))
        assertEquals("-Infinity", Double.NEGATIVE_INFINITY.formatFixed(2))
    }
}
