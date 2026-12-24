-- Which instance runs each scheduled job. ShedLock used to create the table itself when the application started
CREATE TABLE IF NOT EXISTS shedlock (
    name VARCHAR(255) PRIMARY KEY,
    lock_until TIMESTAMP(3),
    locked_at TIMESTAMP(3),
    locked_by VARCHAR(255)
);
