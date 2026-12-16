package com.purchasevault.app;

import static org.junit.Assert.assertEquals;

import com.purchasevault.app.utils.PriceFormatUtils;

import org.junit.Test;

public class PriceFormatUtilsTest {

    @Test
    public void formatInr_formatsIndianPlaceValuesCorrectly() {
        assertEquals("", PriceFormatUtils.formatInr(null));
        assertEquals("", PriceFormatUtils.formatInr(""));
        assertEquals("", PriceFormatUtils.formatInr("   "));
        assertEquals("\u20B9500", PriceFormatUtils.formatInr("500"));
        assertEquals("\u20B94,999", PriceFormatUtils.formatInr("4999"));
        assertEquals("\u20B923,000", PriceFormatUtils.formatInr("23000"));
        assertEquals("\u20B91,09,990", PriceFormatUtils.formatInr("109990"));
        assertEquals("\u20B910,00,000", PriceFormatUtils.formatInr("1000000"));
        assertEquals("\u20B91,23,45,678.50", PriceFormatUtils.formatInr("12345678.50"));
    }

    @Test
    public void formatInr_normalizesExistingSymbolsAndCommas() {
        assertEquals("\u20B923,000", PriceFormatUtils.formatInr("\u20B923000"));
        assertEquals("\u20B91,09,990", PriceFormatUtils.formatInr("\u20B91,09,990"));
        assertEquals("\u20B929,999.99", PriceFormatUtils.formatInr("Rs. 29999.99"));
    }
}
