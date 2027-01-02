-- Older databases may already have recorded V1 before affiliate click tracking
-- gained its active, suspected, and data-origin fields.
ALTER TABLE affiliate_links
    ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE affiliate_clicks
    ADD COLUMN IF NOT EXISTS suspected BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE affiliate_clicks
    ADD COLUMN IF NOT EXISTS data_origin VARCHAR(20) NOT NULL DEFAULT 'LIVE'
        CHECK (data_origin IN ('LIVE', 'SYNTHETIC'));

CREATE INDEX IF NOT EXISTS ix_affiliate_clicks_link_visitor_time
    ON affiliate_clicks(link_id, visitor_hash, clicked_at DESC);
