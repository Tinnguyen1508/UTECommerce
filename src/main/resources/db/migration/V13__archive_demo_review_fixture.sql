-- Keep the site's seeded administrator available for project administration.
UPDATE users
SET status = 'ACTIVE'
WHERE lower(email) = 'admin@utecommerce.local';
-- Archive the explicit demo-review fixture while preserving its order and license history.
UPDATE products p
SET status = 'ARCHIVED', updated_at = NOW()
FROM users u
WHERE u.id = p.author_id
  AND lower(u.email) = 'author@utecommerce.local'
  AND lower(p.name) = 'ute demo review product';
