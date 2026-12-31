package ec.com.erre.catalog.infrastructure.security;

import java.util.Map;
import java.util.Set;

/**
 * Permissions checked by the API, and the realm roles (Keycloak, realm erre) that grant them. The
 * mapping lives in the service, so changing what a role can do is a reviewed code change.
 */
public final class Permissions {

    /** See the dishes, their cost and their prices: everyone who sells needs the menu. */
    public static final String CATALOG_READ = "catalog:read";

    /** Create and change dishes, their prices and their extras. */
    public static final String CATALOG_WRITE = "catalog:write";

    private static final Map<String, Set<String>> BY_ROLE =
            Map.of(
                    "ADMIN", Set.of(CATALOG_READ, CATALOG_WRITE),
                    "CAJERO", Set.of(CATALOG_READ),
                    "VENDEDOR", Set.of(CATALOG_READ));

    private Permissions() {}

    /** Permissions granted by a realm role; none for an unknown role. Role names are exact. */
    public static Set<String> grantedBy(String role) {
        return BY_ROLE.getOrDefault(role, Set.of());
    }
}
