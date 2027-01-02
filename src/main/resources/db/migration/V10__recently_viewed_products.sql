CREATE TABLE product_views (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    viewed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    view_count BIGINT NOT NULL DEFAULT 1 CHECK (view_count > 0),
    PRIMARY KEY (user_id, product_id)
);
CREATE INDEX idx_product_views_recent ON product_views(user_id, viewed_at DESC);
