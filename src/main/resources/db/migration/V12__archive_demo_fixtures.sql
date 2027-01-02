-- Preserve purchase and license history while removing demo fixtures from the live catalog.
UPDATE products
SET status = 'ARCHIVED', updated_at = NOW()
WHERE slug IN ('starter-dashboard-kit', 'free-icon-starter-pack')
   OR slug LIKE 'synthetic-product-%';

-- Prevent known demo and synthetic accounts from logging in; retain their referenced history.
UPDATE users
SET status = 'LOCKED'
WHERE lower(email) IN (
    'buyer@utecommerce.local',
    'author@utecommerce.local',
    'affiliate@utecommerce.local',
    'admin@utecommerce.local'
)
   OR lower(email) LIKE 'synthetic.user.%@utecommerce.local';
