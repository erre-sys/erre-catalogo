package ec.com.erre.catalog.infrastructure.in.rest;

import ec.com.erre.catalog.application.DishService;
import ec.com.erre.catalog.infrastructure.in.rest.DishResponses.PublicDishResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * What al-vacio-web reads without a token: the published dishes and whether they are available.
 * Never costs nor minimum prices.
 */
@RestController
@RequestMapping("/public")
public class PublicController {

    /** The availability may be up to a minute old: the page asks often. */
    private static final CacheControl AVAILABILITY_CACHE =
            CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic();

    private final DishService dishes;

    public PublicController(DishService dishes) {
        this.dishes = dishes;
    }

    @GetMapping("/dishes")
    public List<PublicDishResponse> dishes() {
        return dishes.menu().stream().map(PublicDishResponse::from).toList();
    }

    @GetMapping("/availability")
    public ResponseEntity<Map<String, Boolean>> availability() {
        Map<String, Boolean> bySlug = new LinkedHashMap<>();
        dishes.menu().forEach(view -> bySlug.put(view.dish().slug(), view.available()));
        return ResponseEntity.ok().cacheControl(AVAILABILITY_CACHE).body(bySlug);
    }
}
