CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    last_seen BIGINT,
    ip VARCHAR(64),
    port INT
);
