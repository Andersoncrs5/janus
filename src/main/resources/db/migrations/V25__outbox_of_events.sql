-- Nothing ever used the first version of the table
DROP TABLE outbox;
DROP TYPE outbox_status_enum;

-- What other systems still have to know. An event is written in the transaction of the change that it tells about, and
-- goes away once the broker has it
CREATE TABLE outbox (
    position BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id UUID NOT NULL,
    type VARCHAR(150) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    data JSONB NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    traceparent VARCHAR(55),

    CONSTRAINT uk_outbox_id UNIQUE (id)
);
