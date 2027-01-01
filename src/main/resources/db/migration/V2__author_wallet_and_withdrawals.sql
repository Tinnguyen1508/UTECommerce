CREATE TABLE withdrawal_requests (
    id BIGSERIAL PRIMARY KEY,
    author_id BIGINT NOT NULL REFERENCES users(id),
    amount_vnd BIGINT NOT NULL CHECK (amount_vnd > 0),
    bank_name VARCHAR(120) NOT NULL,
    account_holder VARCHAR(150) NOT NULL,
    account_number_encrypted TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PAID', 'REJECTED')),
    admin_id BIGINT REFERENCES users(id),
    admin_note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    settled_at TIMESTAMPTZ
);

CREATE TABLE wallet_ledger (
    id BIGSERIAL PRIMARY KEY,
    author_id BIGINT NOT NULL REFERENCES users(id),
    entry_type VARCHAR(30) NOT NULL CHECK (entry_type IN ('SALE_EARNING', 'WITHDRAWAL_RESERVED', 'WITHDRAWAL_RELEASED')),
    amount_vnd BIGINT NOT NULL CHECK (amount_vnd <> 0),
    source_commission_id BIGINT UNIQUE REFERENCES commissions(id),
    withdrawal_id BIGINT REFERENCES withdrawal_requests(id),
    description VARCHAR(300) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK ((entry_type = 'SALE_EARNING' AND amount_vnd > 0 AND source_commission_id IS NOT NULL AND withdrawal_id IS NULL)
        OR (entry_type = 'WITHDRAWAL_RESERVED' AND amount_vnd < 0 AND source_commission_id IS NULL AND withdrawal_id IS NOT NULL)
        OR (entry_type = 'WITHDRAWAL_RELEASED' AND amount_vnd > 0 AND source_commission_id IS NULL AND withdrawal_id IS NOT NULL))
);
CREATE UNIQUE INDEX uq_wallet_withdrawal_entry ON wallet_ledger(withdrawal_id, entry_type) WHERE withdrawal_id IS NOT NULL;
CREATE INDEX ix_wallet_ledger_author_created ON wallet_ledger(author_id, created_at DESC);

INSERT INTO wallet_ledger(author_id, entry_type, amount_vnd, source_commission_id, description, created_at)
SELECT c.author_id, 'SALE_EARNING', c.author_vnd, c.id,
       'Thu nhập từ đơn ' || o.order_no, coalesce(o.paid_at, c.created_at)
FROM commissions c
JOIN order_items oi ON oi.id = c.order_item_id
JOIN orders o ON o.id = oi.order_id
WHERE o.status = 'PAID' AND c.author_vnd > 0 AND o.data_origin = 'LIVE'
ON CONFLICT (source_commission_id) DO NOTHING;
