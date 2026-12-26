-- Who reads the metrics of PostgreSQL. This user sees how the database is, and nothing of what is in its tables.
-- It may run as often as you like:
--
--   psql -v password="$PASSWORD" -f monitor.sql
--
-- pg_stat_statements says which statements take the time, without their values. PostgreSQL has to load it when it starts:
-- shared_preload_libraries = 'pg_stat_statements'. Set pg_stat_statements.track_utility = off, too: a statement that gives
-- a user a password is the only kind that would show it.

SET pg_stat_statements.track_utility = off;

SELECT 'CREATE ROLE janus_monitor LOGIN'
 WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'janus_monitor') \gexec

ALTER ROLE janus_monitor PASSWORD :'password' CONNECTION LIMIT 5;
GRANT pg_monitor TO janus_monitor;

CREATE EXTENSION IF NOT EXISTS pg_stat_statements;
