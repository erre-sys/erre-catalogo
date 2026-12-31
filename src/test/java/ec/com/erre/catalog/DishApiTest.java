package ec.com.erre.catalog;

import static ec.com.erre.catalog.ApiTokens.admin;
import static ec.com.erre.catalog.ApiTokens.seller;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import ec.com.erre.catalog.domain.MealTime;
import ec.com.erre.catalog.domain.RecipeCopy;
import ec.com.erre.catalog.domain.RecipeMode;
import ec.com.erre.catalog.domain.StockCopy;
import ec.com.erre.catalog.domain.port.RecipeCopyRepository;
import ec.com.erre.catalog.domain.port.StockCopyRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.ForwardedHeaderFilter;

/**
 * The dishes end to end (security, validation, use cases, PostgreSQL), each response checked
 * against the contract. The copies of recipes and stock are filled directly, as their events would.
 * Every test rolls back.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class DishApiTest {

    private static final UUID LUNCH = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Autowired WebApplicationContext context;
    @Autowired RecipeCopyRepository recipes;
    @Autowired StockCopyRepository stocks;
    @Autowired JdbcClient jdbc;

    private MockMvc mvc;
    private UUID meatballs;
    private UUID meatballsItem;
    private UUID cheese;

    @BeforeEach
    void setUp() {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .addFilters(new ForwardedHeaderFilter())
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
        meatballsItem = UUID.randomUUID();
        meatballs = recipe("Albóndigas en salsa", RecipeMode.BATCH, meatballsItem, "3.20", true);
        cheese = recipe("Queso fundido", RecipeMode.TO_ORDER, null, null, true);
    }

    private UUID recipe(
            String name, RecipeMode mode, UUID item, String minimumPrice, boolean active) {
        var id = UUID.randomUUID();
        recipes.save(
                new RecipeCopy(
                        id,
                        name,
                        mode,
                        item,
                        new BigDecimal("250"),
                        "g",
                        List.of(new MealTime(LUNCH, "Almuerzo")),
                        new BigDecimal("1.8"),
                        minimumPrice == null ? null : new BigDecimal(minimumPrice),
                        true,
                        active,
                        Instant.now()));
        return id;
    }

    private static String dish(String name, UUID recipeId, String price, boolean published) {
        return """
        {"name": "  %s ", "description": "En pan de la casa.", "recipeId": "%s",
         "price": "%s", "vatRate": 15, "heatingMinutes": 3,
         "heating": {"microwave": "3 minutos a potencia alta.", "stove": null},
         "storage": "Congelado, 90 días.", "allergens": ["Gluten", " Huevo "],
         "published": %s}
        """
                .formatted(name, recipeId, price, published);
    }

    private static String update(String name, boolean soldOut) {
        return """
        {"name": "%s", "allergens": [], "featured": true, "published": true,
         "active": true, "soldOut": %s}
        """
                .formatted(name, soldOut);
    }

    private static MockHttpServletRequestBuilder send(
            MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body).with(csrf());
    }

    private String create(String name, UUID recipeId, String price, boolean published)
            throws Exception {
        var body =
                mvc.perform(
                                send(post("/dishes"), dish(name, recipeId, price, published))
                                        .with(admin()))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    // --- Create -----------------------------------------------------------------------------

    @Test
    void theAdminCreatesADishWithItsRecipeAndItsPrice() throws Exception {
        mvc.perform(
                        send(
                                        post("/dishes"),
                                        dish("Sanduche de Albóndigas", meatballs, "4.5", false))
                                .with(admin()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("http://localhost/dishes/")))
                .andExpect(jsonPath("$.slug").value("sanduche-de-albondigas"))
                .andExpect(jsonPath("$.name").value("Sanduche de Albóndigas"))
                .andExpect(jsonPath("$.price.price").value("4.50"))
                .andExpect(jsonPath("$.price.vatRate").value(15))
                .andExpect(jsonPath("$.price.base").value("3.91"))
                .andExpect(jsonPath("$.price.vat").value("0.59"))
                .andExpect(jsonPath("$.recipe.name").value("Albóndigas en salsa"))
                .andExpect(jsonPath("$.recipe.mode").value("BATCH"))
                .andExpect(jsonPath("$.recipe.minimumPrice").value("3.2"))
                .andExpect(jsonPath("$.recipe.portionsInStock").value(0))
                .andExpect(jsonPath("$.mealTimes[0].name").value("Almuerzo"))
                .andExpect(jsonPath("$.portionGrams").value(250))
                .andExpect(jsonPath("$.allergens", hasSize(2)))
                .andExpect(jsonPath("$.allergens[1]").value("Huevo"))
                .andExpect(jsonPath("$.heating.stove").value(nullValue()))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.soldOut").value(false))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.belowMinimumPrice").value(false))
                .andExpect(jsonPath("$.createdBy").value("eromero"))
                .andExpect(ApiContract.matches("Dish"));
    }

    @Test
    void theSecondDishWithTheSameNameGetsANumberedSlug() throws Exception {
        create("Lasaña", cheese, "6", false);
        var second = create("Lasaña", cheese, "6", false);

        mvc.perform(get("/dishes/" + second).with(admin()))
                .andExpect(jsonPath("$.slug").value("lasana-2"));
    }

    @Test
    void aRecipeThatIsNotInTheCopyOrNotActiveIsRejected() throws Exception {
        var inactive = recipe("Vieja", RecipeMode.TO_ORDER, null, null, false);

        for (var recipeId : List.of(UUID.randomUUID(), inactive)) {
            mvc.perform(send(post("/dishes"), dish("Plato", recipeId, "4", false)).with(admin()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[0].field").value("recipeId"))
                    .andExpect(
                            jsonPath("$.errors[0].message")
                                    .value("La receta no existe o no está activa."))
                    .andExpect(ApiContract.matches("Problem"));
        }
    }

    @Test
    void aPriceOutOfRangeOrAnUnknownVatRateIsRejected() throws Exception {
        mvc.perform(send(post("/dishes"), dish("Plato", cheese, "0", false)).with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("price"));
        mvc.perform(send(post("/dishes"), dish("Plato", cheese, "4.555", false)).with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("price"));
        mvc.perform(
                        send(
                                        post("/dishes"),
                                        dish("Plato", cheese, "4", false)
                                                .replace("\"vatRate\": 15", "\"vatRate\": 12"))
                                .with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("vatRate"))
                .andExpect(jsonPath("$.errors[0].message").value("Debe ser 0 o 15."));
    }

    @Test
    void repeatedAllergensAreRejected() throws Exception {
        mvc.perform(
                        send(
                                        post("/dishes"),
                                        dish("Plato", cheese, "4", false)
                                                .replace(" Huevo ", "gluten"))
                                .with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("allergens"))
                .andExpect(jsonPath("$.errors[0].message").value("Hay alérgenos repetidos."));
    }

    // --- Who can do what -----------------------------------------------------------------------

    @Test
    void aSellerReadsTheDishesButCannotChangeThem() throws Exception {
        var id = create("Lasaña", cheese, "6", false);

        mvc.perform(get("/dishes").with(seller())).andExpect(status().isOk());
        mvc.perform(get("/dishes/" + id).with(seller())).andExpect(status().isOk());
        mvc.perform(send(post("/dishes"), dish("Otro", cheese, "4", false)).with(seller()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(
                        send(put("/dishes/" + id + "/price"), "{\"price\": \"1\", \"vatRate\": 0}")
                                .with(seller()))
                .andExpect(status().isForbidden());
    }

    @Test
    void anUnknownDishIsNotFound() throws Exception {
        mvc.perform(get("/dishes/" + UUID.randomUUID()).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DISH_NOT_FOUND"))
                .andExpect(ApiContract.matches("Problem"));
    }

    // --- Availability ----------------------------------------------------------------------------

    @Test
    void aBatchDishIsAvailableWhileThereIsAPortionInStockAndItIsNotSoldOut() throws Exception {
        var id = create("Sanduche de albóndigas", meatballs, "4.50", true);
        stocks.save(new StockCopy(meatballsItem, new BigDecimal("600"), "g", Instant.now()));

        mvc.perform(get("/dishes/" + id).with(admin()))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.recipe.portionsInStock").value(2));

        mvc.perform(
                        send(put("/dishes/" + id), update("Sanduche de albóndigas", true))
                                .with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.soldOut").value(true))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(ApiContract.matches("Dish"));
    }

    @Test
    void aDishMadeToOrderIsAvailableWithoutStock() throws Exception {
        var id = create("Queso fundido", cheese, "3", true);

        mvc.perform(get("/dishes/" + id).with(admin()))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.recipe.portionsInStock").value(nullValue()));
    }

    // --- Change --------------------------------------------------------------------------------

    @Test
    void anUpdateReplacesWhatTheDishShowsButKeepsItsSlug() throws Exception {
        var id = create("Lasaña", cheese, "6", false);

        mvc.perform(send(put("/dishes/" + id), update("Lasaña de carne", false)).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lasaña de carne"))
                .andExpect(jsonPath("$.slug").value("lasana"))
                .andExpect(jsonPath("$.description").value(nullValue()))
                .andExpect(jsonPath("$.allergens", hasSize(0)))
                .andExpect(jsonPath("$.featured").value(true))
                .andExpect(jsonPath("$.updatedBy").value("eromero"));
    }

    @Test
    void aNewPriceIsKeptInTheHistoryAndAPriceBelowTheMinimumIsShown() throws Exception {
        var id = create("Sanduche de albóndigas", meatballs, "4.50", false);

        mvc.perform(
                        send(put("/dishes/" + id + "/price"), "{\"price\": \"3\", \"vatRate\": 0}")
                                .with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price.price").value("3.00"))
                .andExpect(jsonPath("$.price.base").value("3.00"))
                .andExpect(jsonPath("$.price.vat").value("0.00"))
                .andExpect(jsonPath("$.belowMinimumPrice").value(true));

        mvc.perform(get("/dishes/" + id + "/prices").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].price").value("3.00"))
                .andExpect(jsonPath("$[0].vatRate").value(0))
                .andExpect(jsonPath("$[1].price").value("4.50"))
                .andExpect(jsonPath("$[1].createdBy").value("eromero"))
                .andExpect(ApiContract.matches("PriceHistory"));
    }

    @Test
    void extrasAreAddedAndChanged() throws Exception {
        var id = create("Sanduche de albóndigas", meatballs, "4.50", false);

        var body =
                mvc.perform(
                                send(
                                                post("/dishes/" + id + "/extras"),
                                                """
                                                {"name": "Doble queso", "price": "0.75",
                                                 "recipeId": "%s", "active": true}
                                                """
                                                        .formatted(cheese))
                                        .with(admin()))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.extras[0].name").value("Doble queso"))
                        .andExpect(jsonPath("$.extras[0].price").value("0.75"))
                        .andExpect(jsonPath("$.extras[0].recipeName").value("Queso fundido"))
                        .andExpect(ApiContract.matches("Dish"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String extraId = JsonPath.read(body, "$.extras[0].id");

        mvc.perform(
                        send(
                                        put("/dishes/" + id + "/extras/" + extraId),
                                        """
                                        {"name": "Doble queso", "price": "0.80", "active": false}
                                        """)
                                .with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extras", hasSize(1)))
                .andExpect(jsonPath("$.extras[0].price").value("0.80"))
                .andExpect(jsonPath("$.extras[0].recipeId").value(nullValue()))
                .andExpect(jsonPath("$.extras[0].active").value(false));

        mvc.perform(
                        send(
                                        put("/dishes/" + id + "/extras/" + UUID.randomUUID()),
                                        """
                                        {"name": "Otro", "price": "1", "active": true}
                                        """)
                                .with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EXTRA_NOT_FOUND"));
    }

    // --- Lists ---------------------------------------------------------------------------------

    @Test
    void theListFiltersByNameAndByAvailability() throws Exception {
        create("Sanduche de albóndigas", meatballs, "4.50", false);
        create("Queso fundido", cheese, "3", false);

        mvc.perform(get("/dishes").param("q", "ALBONDIGAS").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].slug").value("sanduche-de-albondigas"))
                .andExpect(ApiContract.matches("DishPage"));
        mvc.perform(get("/dishes").param("available", "true").with(admin()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Queso fundido"));
        mvc.perform(get("/dishes").param("available", "false").with(admin()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].mode").value("BATCH"));
    }

    @Test
    void theRecipesOfTheCopyAreListedToChooseOne() throws Exception {
        mvc.perform(get("/recipes").with(seller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Albóndigas en salsa')].mode").value("BATCH"))
                .andExpect(ApiContract.matches("RecipeCopyList"));
    }

    // --- The web ---------------------------------------------------------------------------------

    @Test
    void theWebReadsOnlyThePublishedDishesWithoutATokenAndWithoutCosts() throws Exception {
        create("Sanduche de albóndigas", meatballs, "4.50", true);
        create("Borrador", cheese, "3", false);

        mvc.perform(get("/public/dishes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].slug").value("sanduche-de-albondigas"))
                .andExpect(jsonPath("$[0].price").value("4.50"))
                .andExpect(jsonPath("$[0].mealTimes[0]").value("Almuerzo"))
                .andExpect(jsonPath("$[0].recipe").doesNotExist())
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(ApiContract.matches("PublicDishList"));
        mvc.perform(get("/public/availability"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=60, public"))
                .andExpect(jsonPath("$['sanduche-de-albondigas']").value(false))
                .andExpect(jsonPath("$.borrador").doesNotExist())
                .andExpect(ApiContract.matches("PublicAvailability"));
    }

    // --- Events --------------------------------------------------------------------------------

    @Test
    void everyChangeOfADishIsAnnouncedWithTheDishAsItIsNow() throws Exception {
        var id = create("Sanduche de albóndigas", meatballs, "4.50", false);
        mvc.perform(
                        send(put("/dishes/" + id + "/price"), "{\"price\": \"5\", \"vatRate\": 15}")
                                .with(admin()))
                .andExpect(status().isOk());

        var prices =
                jdbc.sql(
                                """
                                SELECT payload -> 'data' ->> 'price' FROM outbox
                                WHERE type = 'catalog.dish.changed'
                                  AND payload -> 'data' ->> 'dishId' = :id
                                ORDER BY position
                                """)
                        .param("id", id)
                        .query(String.class)
                        .list();
        assertThat(prices).containsExactly("4.50", "5.00");
    }
}
