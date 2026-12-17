-- Link Google identities to AMAL accounts after backend ID-token verification.
alter table app_users add column if not exists google_subject varchar(255);
create unique index if not exists app_users_google_subject_uidx
  on app_users(google_subject) where google_subject is not null;
grant update (google_subject,email_verified_at,updated_at) on app_users to amal_app;
