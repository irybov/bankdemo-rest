TRUNCATE TABLE bankdemo.operations;
--CREATE EXTENSION IF NOT EXISTS "pgcrypto";
UPDATE bankdemo.accounts 
SET password = crypt('superadmin', pgcrypto.gen_salt('bf', 4))  
WHERE phone='0000000000';