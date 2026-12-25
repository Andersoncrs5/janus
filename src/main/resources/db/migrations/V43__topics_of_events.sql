-- Each kind of event has a topic. The events that wait now go to the one that there was before
ALTER TABLE outbox ADD COLUMN topic VARCHAR(249) NOT NULL DEFAULT 'janus.events';
ALTER TABLE outbox ALTER COLUMN topic DROP DEFAULT;
