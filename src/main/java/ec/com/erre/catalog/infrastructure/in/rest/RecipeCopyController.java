package ec.com.erre.catalog.infrastructure.in.rest;

import ec.com.erre.catalog.application.DishService;
import ec.com.erre.catalog.infrastructure.in.rest.DishResponses.RecipeCopyResponse;
import ec.com.erre.catalog.infrastructure.security.Permissions;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The recipes copied from erre-recetas, to choose one for a dish or an extra. Read only. */
@RestController
@RequestMapping("/recipes")
public class RecipeCopyController {

    private final DishService dishes;

    public RecipeCopyController(DishService dishes) {
        this.dishes = dishes;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('" + Permissions.CATALOG_READ + "')")
    public List<RecipeCopyResponse> list() {
        return dishes.recipes().stream().map(RecipeCopyResponse::from).toList();
    }
}
