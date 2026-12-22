CREATE TABLE products (
    id          VARCHAR(32)  PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    name_key    VARCHAR(200) NOT NULL,  -- lower-cased name, used for literal prefix matching
    category    VARCHAR(20)  NOT NULL,
    price_cents BIGINT       NOT NULL,
    active      BOOLEAN      NOT NULL
);

-- Match the two query shapes: (active, name_key prefix) and (active, category, name_key prefix),
-- both ordered by name_key, id. The trailing id makes the sort order fully covered by the index.
CREATE INDEX idx_products_active_name     ON products (active, name_key, id);
CREATE INDEX idx_products_active_cat_name ON products (active, category, name_key, id);
