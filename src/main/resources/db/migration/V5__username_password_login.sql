-- Login with a username and a password replaces the API keys of V3.
-- The username is users.user_id, so it must be unique across firms: it is what finds the firm.
ALTER TABLE users ADD CONSTRAINT users_user_id_unique UNIQUE (user_id);
ALTER TABLE users ADD COLUMN password_hash TEXT;

-- Demo passwords, public on purpose (see README): "demo-" followed by the username.
-- Only BCrypt hashes are stored. BCrypt puts a random salt inside each hash and is deliberately slow.
UPDATE users SET password_hash = '$2a$10$Ab6Yn6qIQf/Jr1bdl1hv0epclI6vJUU95/AHBbxmRQTwk7YvQHoJy' WHERE user_id = 'a-manager';
UPDATE users SET password_hash = '$2a$10$KMvDtzwRL.3xYpsu/l4I..X73bYlMC5iVXLUHh9Ai35zFnWT3lrM2' WHERE user_id = 'a-officer';
UPDATE users SET password_hash = '$2a$10$pLSBxNU0rLU5CLxcPvxWbeB6y3KJu0QtVL1ivT/Bs54Pk1IT6Boje' WHERE user_id = 'a-auditor';
UPDATE users SET password_hash = '$2a$10$5P8iH55vrljzKpnAGIBUnOafDE8pp28Lm1RfJ3fqLLc.O1FlrUazq' WHERE user_id = 'b-manager';
UPDATE users SET password_hash = '$2a$10$aRXPvfPCNjTwc3fVEKVjmesV9dM/dWmwjWVptkKb7TRfEqaJ9HK2m' WHERE user_id = 'b-officer';
UPDATE users SET password_hash = '$2a$10$sjblLiw0i0Cli1MpiAQVAuL9Y9keduZF4HmfUdogILCrNRDS9Shum' WHERE user_id = 'b-auditor';

ALTER TABLE users ALTER COLUMN password_hash SET NOT NULL;
ALTER TABLE users DROP COLUMN api_key_hash;
