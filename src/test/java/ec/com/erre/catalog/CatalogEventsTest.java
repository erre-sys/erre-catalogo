package ec.com.erre.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import ec.com.erre.catalog.application.Copies.RecipeChanged;
import ec.com.erre.catalog.application.Copies.RecipeChanged.MealTimeData;
import ec.com.erre.catalog.application.Copies.RecipeChanged.Portion;
import ec.com.erre.catalog.application.Copies.StockChanged;
import ec.com.erre.catalog.application.DishService;
import ec.com.erre.catalog.application.NewDish;
import ec.com.erre.catalog.domain.DishDetails;
import ec.com.erre.catalog.domain.Price;
import ec.com.erre.catalog.domain.VatRate;
import ec.com.erre.catalog.domain.port.RecipeCopyRepository;
import ec.com.erre.catalog.infrastructure.messaging.EventEnvelope;
import ec.com.erre.catalog.infrastructure.messaging.EventMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The copies of recipes and stock fed by real events (ADR 0031), with PostgreSQL and RabbitMQ, and
 * the dish announced again when what it depends on changes.
 */
@Import(EventsTestConfiguration.class)
@SpringBootTest(
        properties = {
            "erre.events.enabled=true",
            "erre.events.queue=" + EventsTestConfiguration.QUEUE,
            "erre.events.retry-backoff=50ms,50ms,50ms",
            "erre.events.relay-interval-ms=100"
        })
class CatalogEventsTest {

    private static final Duration WAIT = Duration.ofSeconds(15);
    private static final long RECEIVE_TIMEOUT_MILLIS = 15_000;

    @Autowired RabbitTemplate rabbit;
    @Autowired EventMapper mapper;
    @Autowired RecipeCopyRepository recipes;
    @Autowired DishService dishes;
    @Autowired JdbcClient jdbc;

    private void send(UUID id, String type, Instant occurredAt, Object data) {
        var event =
                new EventEnvelope(
                        id, type, 1, occurredAt, "erre-dev", mapper.json().valueToTree(data));
        rabbit.send(
                "erre.eventos",
                type,
                MessageBuilder.withBody(mapper.json().writeValueAsBytes(event))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setMessageId(id.toString())
                        .build());
    }

    private static RecipeChanged recipe(UUID id, String name, UUID item) {
        return new RecipeChanged(
                id,
                name,
                "BATCH",
                item,
                new Portion("250.000000", "g"),
                List.of(new MealTimeData(UUID.randomUUID(), "Almuerzo")),
                "1.800000",
                "3.20",
                true,
                true);
    }

    @Test
    void aRecipeArrivesInTheCopyAndAnOlderStateIsIgnored() {
        var id = UUID.randomUUID();
        var now = Instant.now();

        send(
                UUID.randomUUID(),
                "recipes.recipe.changed",
                now,
                recipe(id, "Albóndigas", UUID.randomUUID()));
        send(
                UUID.randomUUID(),
                "recipes.recipe.changed",
                now.minusSeconds(60),
                recipe(id, "Albóndigas viejas", UUID.randomUUID()));
        var marker = UUID.randomUUID();
        send(
                UUID.randomUUID(),
                "recipes.recipe.changed",
                now,
                recipe(marker, "Marca", UUID.randomUUID()));

        await().atMost(WAIT).until(() -> recipes.findById(marker).isPresent());
        var copied = recipes.findById(id).orElseThrow();
        assertThat(copied.name()).isEqualTo("Albóndigas");
        assertThat(copied.portionQuantity()).isEqualByComparingTo("250");
        assertThat(copied.mealTimes())
                .extracting(mealTime -> mealTime.name())
                .containsExactly("Almuerzo");
        assertThat(copied.minimumPrice()).isEqualByComparingTo("3.20");
    }

    @Test
    void whenTheStockOfItsRecipeArrivesTheDishIsAnnouncedAsAvailable() {
        var recipeId = UUID.randomUUID();
        var item = UUID.randomUUID();
        send(
                UUID.randomUUID(),
                "recipes.recipe.changed",
                Instant.now(),
                recipe(recipeId, "Albóndigas", item));
        await().atMost(WAIT).until(() -> recipes.findById(recipeId).isPresent());
        var dish =
                dishes.create(
                        new NewDish(
                                recipeId,
                                new DishDetails(
                                        "Sanduche de albóndigas",
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        List.of(),
                                        false,
                                        true,
                                        true,
                                        false),
                                new Price(new BigDecimal("4.50"), VatRate.STANDARD)));
        assertThat(dish.available()).isFalse();

        send(
                UUID.randomUUID(),
                "inventory.stock.changed",
                Instant.now(),
                new StockChanged(item, "500.000000", "g"));

        await().atMost(WAIT).until(() -> dishes.get(dish.dish().id()).available());
        var announced = announcedAvailability(dish.dish().id());
        assertThat(announced).containsExactly(false, true);
    }

    /** What erre-ventas receives about the dish, in order. */
    private List<Boolean> announcedAvailability(UUID dishId) {
        var seen = new ArrayList<Boolean>();
        await().atMost(WAIT)
                .until(() -> {
                    var message = rabbit.receive(EventsTestConfiguration.SALES, 500);
                    if (message != null) {
                        var event = mapper.json().readValue(message.getBody(), EventEnvelope.class);
                        if (event.data().get("dishId").asString().equals(dishId.toString())) {
                            seen.add(event.data().get("available").asBoolean());
                        }
                    }
                    return seen.size() >= 2;
                });
        return seen;
    }
}
