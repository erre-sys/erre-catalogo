package ec.com.erre.catalog.domain;

/** The VAT rates a dish can have, in percent. */
public enum VatRate {
    ZERO(0),
    STANDARD(15);

    private final int percent;

    VatRate(int percent) {
        this.percent = percent;
    }

    public int percent() {
        return percent;
    }

    /** The rate of that percent; fails for any other number. */
    public static VatRate of(int percent) {
        for (var rate : values()) {
            if (rate.percent == percent) {
                return rate;
            }
        }
        throw new IllegalArgumentException("Unknown VAT rate: " + percent);
    }
}
