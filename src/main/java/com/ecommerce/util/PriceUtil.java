package com.ecommerce.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;

public final class PriceUtil {
	private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,##0.00");

	private PriceUtil() {}

	public static String formatBDT(BigDecimal amount) {
		if (amount == null) return "Tk 0.00";
		return "Tk " + DECIMAL_FORMAT.format(amount);
	}
} 