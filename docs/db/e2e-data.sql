-- Deterministic account used only by the Playwright E2E profile.
-- This file is mounted only by compose.e2e.yaml.
INSERT INTO users
(username, bio, profile_picture_link, provider, provider_user_id, is_admin, email)
VALUES
    ('E2E User', 'Seeded Playwright account', NULL, 'github',
     'e2e-github-user', FALSE, 'e2e-user@example.test'),

    ('E2E Admin', 'Seeded Playwright administrator', NULL, 'github',
     'e2e-admin-user', TRUE, 'e2e-admin@example.test');