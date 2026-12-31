-- The catalog: the dishes that are sold, and the copies of recipes and inventory they depend on.

-- The copy of the recipes of erre-recetas (event recipes.recipe.changed). "as_of" is when recipes
-- published that state: an older event never replaces a newer copy.
CREATE TABLE recipe_copy (
    id               UUID          PRIMARY KEY,
    name             VARCHAR(80)   NOT NULL,
    search_name      VARCHAR(80)   NOT NULL,
    mode             VARCHAR(10)   NOT NULL CHECK (mode IN ('BATCH', 'TO_ORDER')),
    produced_item_id UUID,
    portion_quantity NUMERIC(19,6) NOT NULL CHECK (portion_quantity > 0),
    portion_unit     VARCHAR(10)   NOT NULL,
    cost_per_portion NUMERIC(19,6),
    minimum_price    NUMERIC(19,6),
    cost_complete    BOOLEAN       NOT NULL,
    active           BOOLEAN       NOT NULL,
    as_of            TIMESTAMPTZ   NOT NULL,
    CHECK ((mode = 'BATCH') = (produced_item_id IS NOT NULL))
);

CREATE INDEX recipe_copy_name_idx ON recipe_copy (search_name, id) WHERE active;
CREATE INDEX recipe_copy_item_idx ON recipe_copy (produced_item_id) WHERE produced_item_id IS NOT NULL;

-- "Aplica para" of each recipe, in its order.
CREATE TABLE recipe_copy_meal_time (
    recipe_id    UUID        NOT NULL REFERENCES recipe_copy (id) ON DELETE CASCADE,
    position     SMALLINT    NOT NULL,
    meal_time_id UUID        NOT NULL,
    name         VARCHAR(80) NOT NULL,
    PRIMARY KEY (recipe_id, position)
);

-- The copy of the stock of inventory (event inventory.stock.changed), in the base unit of the item.
CREATE TABLE stock_copy (
    item_id  UUID          PRIMARY KEY,
    quantity NUMERIC(19,6) NOT NULL,
    unit     VARCHAR(10)   NOT NULL,
    as_of    TIMESTAMPTZ   NOT NULL
);

-- The dishes. The price includes VAT; its history is in dish_price.
CREATE TABLE dish (
    id                UUID          PRIMARY KEY,
    slug              VARCHAR(60)   NOT NULL UNIQUE,
    name              VARCHAR(80)   NOT NULL CHECK (length(trim(name)) > 0),
    search_name       VARCHAR(80)   NOT NULL,
    description       VARCHAR(500)  CHECK (description IS NULL OR length(trim(description)) > 0),
    recipe_id         UUID          NOT NULL REFERENCES recipe_copy (id),
    portion_grams     INTEGER       CHECK (portion_grams BETWEEN 1 AND 5000),
    heating_minutes   INTEGER       CHECK (heating_minutes BETWEEN 0 AND 120),
    heating_microwave VARCHAR(300),
    heating_stove     VARCHAR(300),
    storage           VARCHAR(300),
    featured          BOOLEAN       NOT NULL,
    published         BOOLEAN       NOT NULL,
    active            BOOLEAN       NOT NULL,
    sold_out          BOOLEAN       NOT NULL,
    price             NUMERIC(6,2)  NOT NULL CHECK (price > 0 AND price <= 1000),
    vat_rate          SMALLINT      NOT NULL CHECK (vat_rate IN (0, 15)),
    created_by        VARCHAR(100)  NOT NULL,
    created_at        TIMESTAMPTZ   NOT NULL,
    updated_by        VARCHAR(100),
    updated_at        TIMESTAMPTZ
);

CREATE INDEX dish_name_idx ON dish (search_name, id);
CREATE INDEX dish_recipe_idx ON dish (recipe_id);

CREATE TABLE dish_allergen (
    dish_id  UUID        NOT NULL REFERENCES dish (id) ON DELETE CASCADE,
    position SMALLINT    NOT NULL,
    name     VARCHAR(60) NOT NULL CHECK (length(trim(name)) > 0),
    PRIMARY KEY (dish_id, position)
);

-- Every price a dish had: the first one when it was created, and each change.
CREATE TABLE dish_price (
    id         BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dish_id    UUID          NOT NULL REFERENCES dish (id) ON DELETE CASCADE,
    price      NUMERIC(6,2)  NOT NULL CHECK (price > 0 AND price <= 1000),
    vat_rate   SMALLINT      NOT NULL CHECK (vat_rate IN (0, 15)),
    valid_from TIMESTAMPTZ   NOT NULL,
    created_by VARCHAR(100)  NOT NULL
);

CREATE INDEX dish_price_dish_idx ON dish_price (dish_id, valid_from DESC, id DESC);

-- Extras of each dish, in the order they were added. Their price includes VAT, at the rate of
-- the dish. With a recipe, selling one uses its ingredients.
CREATE TABLE dish_extra (
    id        UUID         PRIMARY KEY,
    dish_id   UUID         NOT NULL REFERENCES dish (id) ON DELETE CASCADE,
    position  SMALLINT     NOT NULL,
    name      VARCHAR(60)  NOT NULL CHECK (length(trim(name)) > 0),
    price     NUMERIC(6,2) NOT NULL CHECK (price > 0 AND price <= 1000),
    recipe_id UUID         REFERENCES recipe_copy (id),
    active    BOOLEAN      NOT NULL,
    UNIQUE (dish_id, position)
);

CREATE INDEX dish_extra_recipe_idx ON dish_extra (recipe_id) WHERE recipe_id IS NOT NULL;
