-- Counts one request of a limit (GCRA, a token bucket). The key has the moment at which all requests of the limit are
-- there again, by the clock of Redis, so that the clocks of the instances do not matter. All numbers are microseconds.
--
-- KEYS[1]  whose limit it is
-- ARGV[1]  how long the window is
-- ARGV[2]  the share of the window that one request takes
-- returns  how long until all of them are there again, and how long this one has to wait: 0 when it gets through
local time = redis.call('TIME')
local now = time[1] * 1000000 + time[2]
local window = tonumber(ARGV[1])
local share = tonumber(ARGV[2])

local start = math.max(tonumber(redis.call('GET', KEYS[1]) or 0), now)
local wait = start + share - now - window
if wait > 0 then
    return { start - now, wait }
end

local full = start + share
redis.call('SET', KEYS[1], string.format('%.0f', full), 'PX', math.ceil((full - now) / 1000))
return { full - now, 0 }
