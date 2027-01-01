ALTER TABLE email_verification_tokens
    ALTER COLUMN token_hash TYPE VARCHAR(100),
    ADD COLUMN failed_attempts INTEGER NOT NULL DEFAULT 0 CHECK (failed_attempts BETWEEN 0 AND 5);
