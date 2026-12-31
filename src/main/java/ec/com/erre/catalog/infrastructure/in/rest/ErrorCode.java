package ec.com.erre.catalog.infrastructure.in.rest;

/**
 * Stable error identifiers for clients (contract: {@code Problem.code}). Titles and details are in
 * {@code messages.properties}, under {@code problem.<CODE>.title} and {@code
 * problem.<CODE>.detail}.
 */
enum ErrorCode {
    VALIDATION_FAILED,
    DISH_NOT_FOUND,
    EXTRA_NOT_FOUND,
    FORBIDDEN,
    UNSUPPORTED_MEDIA_TYPE
}
