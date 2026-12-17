-- Run as the database/schema owner after creating the restricted runtime role.
-- Example role creation (choose a strong password outside source control):
-- CREATE ROLE amal_app LOGIN PASSWORD '<set-a-strong-secret-outside-git>';
-- Do not grant BYPASSRLS and do not make amal_app a table owner.
GRANT USAGE ON SCHEMA public TO amal_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON app_users TO amal_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON auth_sessions TO amal_app;
GRANT SELECT, INSERT, UPDATE ON businesses TO amal_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON business_memberships TO amal_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON menu_categories TO amal_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON menu_products TO amal_app;
