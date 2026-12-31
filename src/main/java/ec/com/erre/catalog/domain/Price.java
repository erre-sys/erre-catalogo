package ec.com.erre.catalog.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * What the customer pays for a dish, VAT included, and its VAT rate. The base and the VAT are
 * worked out from it, to the cent.
 *
 * @param amount more than 0 and up to {@link #MAX}, with up to two decimals
 */
public record Price(BigDecimal amount, VatRate vatRate) {

    public static final BigDecimal MAX = new BigDecimal("1000.00");

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public Price {
        amount = checked(amount);
        if (vatRate == null) {
            throw new IllegalArgumentException("Price VAT rate is required");
        }
    }

    /** The amount with two decimals, if it is a valid price; fails otherwise. */
    public static BigDecimal checked(BigDecimal amount) {
        if (!isValid(amount)) {
            throw new IllegalArgumentException(
                    "A price is more than 0 and up to " + MAX + ", with up to two decimals");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static boolean isValid(BigDecimal amount) {
        return amount != null
                && amount.signum() > 0
                && amount.compareTo(MAX) <= 0
                && amount.stripTrailingZeros().scale() <= 2;
    }

    /** Without VAT, rounded to the cent. */
    public BigDecimal base() {
        var divisor = BigDecimal.ONE.add(BigDecimal.valueOf(vatRate.percent()).divide(HUNDRED));
        return amount.divide(divisor, 2, RoundingMode.HALF_UP);
    }

    /** The VAT inside the price: what is left after the base, so both add up to the price. */
    public BigDecimal vat() {
        return amount.subtract(base());
    }
}
