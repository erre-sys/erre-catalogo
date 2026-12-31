package ec.com.erre.catalog.infrastructure.in.rest;

import ec.com.erre.catalog.application.DishService;
import ec.com.erre.catalog.domain.port.DishSearch;
import ec.com.erre.catalog.infrastructure.in.rest.DishRequests.DishCreateRequest;
import ec.com.erre.catalog.infrastructure.in.rest.DishRequests.DishUpdateRequest;
import ec.com.erre.catalog.infrastructure.in.rest.DishRequests.ExtraRequest;
import ec.com.erre.catalog.infrastructure.in.rest.DishRequests.PriceChangeRequest;
import ec.com.erre.catalog.infrastructure.in.rest.DishResponses.DishResponse;
import ec.com.erre.catalog.infrastructure.in.rest.DishResponses.DishSummaryResponse;
import ec.com.erre.catalog.infrastructure.in.rest.DishResponses.PricePointResponse;
import ec.com.erre.catalog.infrastructure.security.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Dishes for the ERP: {@code /dishes}, public as {@code /api/v1/catalogo/dishes} (the Ingress
 * strips the prefix). Everyone who sells reads them; only the admin changes them.
 */
@RestController
@RequestMapping("/dishes")
public class DishController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.CATALOG_READ + "')";
    private static final String CAN_WRITE = "hasAuthority('" + Permissions.CATALOG_WRITE + "')";

    private final DishService dishes;

    public DishController(DishService dishes) {
        this.dishes = dishes;
    }

    @GetMapping
    @PreAuthorize(CAN_READ)
    public PageResponse<DishSummaryResponse> list(
            @RequestParam(name = "q", required = false) @Size(max = 80, message = "{q.invalid}")
                    String q,
            @RequestParam(name = "published", required = false) Boolean published,
            @RequestParam(name = "active", required = false) Boolean active,
            @RequestParam(name = "available", required = false) Boolean available,
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + ApiPatterns.PAGE_SIZE_DEFAULT)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = ApiPatterns.PAGE_SIZE_MAX, message = "{size.invalid}")
                    int size) {
        return PageResponse.of(
                dishes.list(new DishSearch(q, published, active, available), page, size),
                DishSummaryResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize(CAN_READ)
    public DishResponse get(@PathVariable("id") UUID id) {
        return DishResponse.from(dishes.get(id));
    }

    @PostMapping
    @PreAuthorize(CAN_WRITE)
    public ResponseEntity<DishResponse> create(@Valid @RequestBody DishCreateRequest request) {
        var created = dishes.create(request.toNewDish());
        var location =
                ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(created.dish().id())
                        .toUri();
        return ResponseEntity.created(location).body(DishResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize(CAN_WRITE)
    public DishResponse update(
            @PathVariable("id") UUID id, @Valid @RequestBody DishUpdateRequest request) {
        return DishResponse.from(dishes.update(id, request.toDetails()));
    }

    @PutMapping("/{id}/price")
    @PreAuthorize(CAN_WRITE)
    public DishResponse changePrice(
            @PathVariable("id") UUID id, @Valid @RequestBody PriceChangeRequest request) {
        return DishResponse.from(dishes.changePrice(id, request.toPrice()));
    }

    @GetMapping("/{id}/prices")
    @PreAuthorize(CAN_READ)
    public List<PricePointResponse> prices(@PathVariable("id") UUID id) {
        return dishes.prices(id).stream().map(PricePointResponse::from).toList();
    }

    @PostMapping("/{id}/extras")
    @PreAuthorize(CAN_WRITE)
    public ResponseEntity<DishResponse> addExtra(
            @PathVariable("id") UUID id, @Valid @RequestBody ExtraRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(DishResponse.from(dishes.addExtra(id, request.toInput())));
    }

    @PutMapping("/{id}/extras/{extraId}")
    @PreAuthorize(CAN_WRITE)
    public DishResponse updateExtra(
            @PathVariable("id") UUID id,
            @PathVariable("extraId") UUID extraId,
            @Valid @RequestBody ExtraRequest request) {
        return DishResponse.from(dishes.updateExtra(id, extraId, request.toInput()));
    }
}
