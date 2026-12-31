package ec.com.erre.catalog.infrastructure.in.rest;

/** Limits from the contract, shared by the request validations. */
final class ApiPatterns {

    /** {@code Size}: default and maximum page size. */
    static final int PAGE_SIZE_DEFAULT = 20;

    static final int PAGE_SIZE_MAX = 100;

    /** Something other than spaces. */
    static final String NOT_BLANK = ".*\\S.*";

    /** {@code MoneyInput}: dollars with up to two decimals; the range is checked on its own. */
    static final String MONEY = "\\d{1,4}(\\.\\d{1,2})?";

    private ApiPatterns() {}
}
