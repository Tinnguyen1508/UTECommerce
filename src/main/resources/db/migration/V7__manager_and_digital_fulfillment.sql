ALTER TABLE roles DROP CONSTRAINT roles_code_check;
ALTER TABLE roles ADD CONSTRAINT roles_code_check
    CHECK (code IN ('CUSTOMER', 'AUTHOR', 'AFFILIATE', 'MANAGER', 'SHIPPER', 'ADMIN'));

INSERT INTO roles(code) VALUES ('MANAGER'), ('SHIPPER') ON CONFLICT (code) DO NOTHING;

CREATE TABLE digital_fulfillments (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL UNIQUE REFERENCES orders(id) ON DELETE CASCADE,
    shipper_id BIGINT REFERENCES users(id),
    assigned_by BIGINT REFERENCES users(id),
    status VARCHAR(20) NOT NULL DEFAULT 'READY' CHECK (status IN ('READY', 'ASSIGNED', 'COMPLETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    assigned_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ
);
CREATE INDEX idx_digital_fulfillments_shipper ON digital_fulfillments(shipper_id, status);

CREATE TABLE platform_settings (
    setting_key VARCHAR(64) PRIMARY KEY,
    setting_value INTEGER NOT NULL,
    updated_by BIGINT REFERENCES users(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
INSERT INTO platform_settings(setting_key, setting_value)
VALUES ('author_share_percent', 70), ('affiliate_share_percent', 10);
