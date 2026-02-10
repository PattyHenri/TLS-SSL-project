INSERT INTO users(email, last_seen, ip, port)
VALUES ('client@example.com', NULL, NULL, NULL)
ON CONFLICT (email) DO NOTHING;
