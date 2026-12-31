-- V1__init_schema.sql: 26 bang PostgreSQL cho UTECommerce

-- 1. Tai khoan, phan quyen va san pham
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    phone VARCHAR(50),
    locale VARCHAR(10) NOT NULL DEFAULT 'vi',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'LOCKED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE roles (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE CHECK (code IN ('CUSTOMER', 'AUTHOR', 'AFFILIATE', 'ADMIN'))
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE role_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    role_id BIGINT NOT NULL REFERENCES roles(id),
    reviewer_id BIGINT REFERENCES users(id),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    reason TEXT,
    decided_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE UNIQUE INDEX uq_role_requests_pending ON role_requests (user_id, role_id) WHERE status = 'PENDING';

CREATE TABLE categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    slug VARCHAR(150) NOT NULL UNIQUE,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    author_id BIGINT NOT NULL REFERENCES users(id),
    category_id BIGINT NOT NULL REFERENCES categories(id),
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    price_vnd BIGINT NOT NULL CHECK (price_vnd >= 0),
    demo_url TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'PENDING', 'APPROVED', 'REJECTED', 'ARCHIVED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE product_images (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    url TEXT NOT NULL,
    public_id VARCHAR(255),
    position INT NOT NULL CHECK (position BETWEEN 1 AND 5),
    UNIQUE (product_id, position)
);

CREATE TABLE product_versions (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    version VARCHAR(50) NOT NULL,
    storage_key TEXT NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL CHECK (size_bytes >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (product_id, version)
);

CREATE TABLE product_reviews (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    reviewer_id BIGINT NOT NULL REFERENCES users(id),
    decision VARCHAR(20) NOT NULL CHECK (decision IN ('APPROVED', 'REJECTED')),
    reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE wishlists (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, product_id)
);

-- 2. Du lieu hanh vi (tao traffic_sessions truoc de orders tham chieu)
CREATE TABLE traffic_sessions (
    id UUID PRIMARY KEY,
    visitor_hash VARCHAR(128) NOT NULL,
    user_id BIGINT REFERENCES users(id),
    utm_source VARCHAR(100),
    utm_medium VARCHAR(100),
    utm_campaign VARCHAR(150),
    utm_content VARCHAR(150),
    utm_term VARCHAR(150),
    device_type VARCHAR(50),
    referrer_host VARCHAR(255),
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);

-- 3. Affiliate, lead va thong bao
CREATE TABLE affiliate_links (
    id BIGSERIAL PRIMARY KEY,
    affiliate_id BIGINT NOT NULL REFERENCES users(id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    code VARCHAR(64) NOT NULL UNIQUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (affiliate_id, product_id)
);

CREATE TABLE affiliate_clicks (
    id BIGSERIAL PRIMARY KEY,
    link_id BIGINT NOT NULL REFERENCES affiliate_links(id),
    visitor_hash VARCHAR(128) NOT NULL,
    suspected BOOLEAN NOT NULL DEFAULT FALSE,
    clicked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);

-- 4. Giao dich va ban quyen
CREATE TABLE cart_items (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, product_id)
);

CREATE TABLE orders (
    id BIGSERIAL PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    email_snapshot VARCHAR(255) NOT NULL,
    session_id UUID REFERENCES traffic_sessions(id),
    total_vnd BIGINT NOT NULL CHECK (total_vnd >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'EXPIRED', 'CANCELLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ,
    paid_at TIMESTAMPTZ,
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);

CREATE TABLE order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders(id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    version_id BIGINT NOT NULL REFERENCES product_versions(id),
    author_id BIGINT NOT NULL REFERENCES users(id),
    name_snapshot VARCHAR(255) NOT NULL,
    price_vnd BIGINT NOT NULL CHECK (price_vnd >= 0),
    affiliate_link_id BIGINT REFERENCES affiliate_links(id),
    UNIQUE (order_id, product_id)
);

CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders(id),
    provider VARCHAR(30) NOT NULL,
    txn_ref VARCHAR(100) NOT NULL UNIQUE,
    provider_txn_no VARCHAR(100) UNIQUE,
    amount_vnd BIGINT NOT NULL CHECK (amount_vnd >= 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    paid_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);

CREATE TABLE licenses (
    id BIGSERIAL PRIMARY KEY,
    order_item_id BIGINT NOT NULL UNIQUE REFERENCES order_items(id),
    key_hash VARCHAR(128) NOT NULL UNIQUE,
    signed_payload TEXT NOT NULL,
    signature TEXT NOT NULL,
    key_id VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'REVOKED')),
    max_devices INT NOT NULL DEFAULT 2 CHECK (max_devices > 0),
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    revoked_at TIMESTAMPTZ
);

CREATE TABLE license_activations (
    id BIGSERIAL PRIMARY KEY,
    license_id BIGINT NOT NULL REFERENCES licenses(id),
    device_hash VARCHAR(128) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DEACTIVATED')),
    activated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deactivated_at TIMESTAMPTZ,
    UNIQUE (license_id, device_hash)
);

CREATE TABLE license_activation_events (
    id BIGSERIAL PRIMARY KEY,
    license_id BIGINT NOT NULL REFERENCES licenses(id),
    activation_id BIGINT REFERENCES license_activations(id),
    action VARCHAR(20) NOT NULL CHECK (action IN ('ACTIVATE', 'DEACTIVATE', 'VERIFY')),
    result VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);

CREATE TABLE commissions (
    id BIGSERIAL PRIMARY KEY,
    order_item_id BIGINT NOT NULL UNIQUE REFERENCES order_items(id),
    author_id BIGINT NOT NULL REFERENCES users(id),
    affiliate_id BIGINT REFERENCES users(id),
    author_vnd BIGINT NOT NULL CHECK (author_vnd >= 0),
    affiliate_vnd BIGINT NOT NULL CHECK (affiliate_vnd >= 0),
    platform_vnd BIGINT NOT NULL CHECK (platform_vnd >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE free_claims (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    version_id BIGINT NOT NULL REFERENCES product_versions(id),
    user_id BIGINT REFERENCES users(id),
    email VARCHAR(255) NOT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    claimed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    downloaded_at TIMESTAMPTZ,
    marketing_opt_in BOOLEAN NOT NULL DEFAULT FALSE,
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);

CREATE TABLE download_logs (
    id BIGSERIAL PRIMARY KEY,
    license_id BIGINT REFERENCES licenses(id),
    free_claim_id BIGINT REFERENCES free_claims(id),
    version_id BIGINT NOT NULL REFERENCES product_versions(id),
    result VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC')),
    CHECK (
        (license_id IS NOT NULL AND free_claim_id IS NULL) OR
        (license_id IS NULL AND free_claim_id IS NOT NULL)
    )
);

CREATE TABLE notifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    body TEXT NOT NULL,
    target_url TEXT,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE tracking_events (
    id BIGSERIAL PRIMARY KEY,
    event_uuid UUID NOT NULL UNIQUE,
    session_id UUID NOT NULL REFERENCES traffic_sessions(id),
    user_id BIGINT REFERENCES users(id),
    product_id BIGINT REFERENCES products(id),
    order_id BIGINT REFERENCES orders(id),
    event_type VARCHAR(50) NOT NULL,
    page_path TEXT,
    properties JSONB,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);
CREATE UNIQUE INDEX uq_tracking_purchase_order ON tracking_events (order_id) WHERE event_type = 'purchase' AND order_id IS NOT NULL;

CREATE TABLE security_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id),
    session_id UUID REFERENCES traffic_sessions(id),
    event_type VARCHAR(50) NOT NULL,
    result VARCHAR(20) NOT NULL,
    target_type VARCHAR(50),
    target_id VARCHAR(100),
    actor_hash VARCHAR(128),
    reason_code VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE' CHECK (data_origin IN ('LIVE', 'SYNTHETIC'))
);

-- Seed 4 role co ban
INSERT INTO roles (code) VALUES ('CUSTOMER'), ('AUTHOR'), ('AFFILIATE'), ('ADMIN');