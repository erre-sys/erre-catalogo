package ec.com.erre.catalog.domain;

import java.time.Instant;

/** One price a dish had, from when, and who set it. */
public record PricePoint(Price price, Instant validFrom, String createdBy) {}
