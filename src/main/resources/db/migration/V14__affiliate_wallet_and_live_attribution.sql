-- Keep affiliate earnings separate from the author's share while reusing the reviewed withdrawal workflow.
CREATE TABLE affiliate_wallet_ledger (
    id BIGSERIAL PRIMARY KEY,
    affiliate_id BIGINT NOT NULL REFERENCES users(id),
    entry_type VARCHAR(35) NOT NULL CHECK (entry_type IN ('AFFILIATE_EARNING', 'WITHDRAWAL_RESERVED', 'WITHDRAWAL_RELEASED')),
    amount_vnd BIGINT NOT NULL CHECK (amount_vnd <> 0),
    source_commission_id BIGINT UNIQUE REFERENCES commissions(id),
    withdrawal_id BIGINT REFERENCES withdrawal_requests(id),
    description VARCHAR(300) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK ((entry_type = 'AFFILIATE_EARNING' AND amount_vnd > 0 AND source_commission_id IS NOT NULL AND withdrawal_id IS NULL)
        OR (entry_type = 'WITHDRAWAL_RESERVED' AND amount_vnd < 0 AND source_commission_id IS NULL AND withdrawal_id IS NOT NULL)
        OR (entry_type = 'WITHDRAWAL_RELEASED' AND amount_vnd > 0 AND source_commission_id IS NULL AND withdrawal_id IS NOT NULL))
);
CREATE UNIQUE INDEX uq_affiliate_wallet_withdrawal_entry
    ON affiliate_wallet_ledger(withdrawal_id, entry_type) WHERE withdrawal_id IS NOT NULL;
CREATE INDEX ix_affiliate_wallet_ledger_owner_created
    ON affiliate_wallet_ledger(affiliate_id, created_at DESC);

INSERT INTO affiliate_wallet_ledger(affiliate_id, entry_type, amount_vnd, source_commission_id, description, created_at)
SELECT c.affiliate_id, 'AFFILIATE_EARNING', c.affiliate_vnd, c.id,
       'Hoa hồng affiliate từ đơn ' || o.order_no, coalesce(o.paid_at, c.created_at)
FROM commissions c
JOIN order_items oi ON oi.id = c.order_item_id
JOIN orders o ON o.id = oi.order_id
WHERE c.affiliate_id IS NOT NULL AND c.affiliate_vnd > 0
  AND o.status = 'PAID' AND o.data_origin = 'LIVE'
  AND EXISTS (SELECT 1 FROM payments pay WHERE pay.order_id = o.id
              AND pay.status = 'SUCCESS' AND pay.provider IN ('SEPAY', 'VNPAY'))
ON CONFLICT (source_commission_id) DO NOTHING;
