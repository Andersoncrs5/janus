-- The request that an e-mail or a notice comes from, as in the W3C trace context.
ALTER TABLE emails ADD COLUMN traceparent TEXT;
ALTER TABLE oauth_logout_notices ADD COLUMN traceparent TEXT;
