-- Run with psql against maintenance database postgres, with CREATEDB privilege.
\set ON_ERROR_STOP on
SELECT 'CREATE DATABASE forest_agent WITH ENCODING ''UTF8'' TEMPLATE template0'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'forest_agent') \gexec
-- If the database already existed, STOP and verify ownership/purpose before continuing.
-- Run the following separately only after verifying the dedicated database:
-- ALTER DATABASE forest_agent SET timezone TO 'Asia/Seoul';
