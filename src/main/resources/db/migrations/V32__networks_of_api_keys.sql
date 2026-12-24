ALTER TABLE api_keys ADD COLUMN networks TEXT[] NOT NULL DEFAULT '{}';

COMMENT ON COLUMN api_keys.networks IS 'Addresses and networks in CIDR notation from which the key works. Everywhere when there are none';
