-- Banco e usuário da aplicação (sem privilégios administrativos). As tabelas são criadas pelo Flyway na 1ª subida.
CREATE DATABASE IF NOT EXISTS vivaleve CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'vivaleve_app'@'localhost' IDENTIFIED BY '__DB_PASSWORD__';
CREATE USER IF NOT EXISTS 'vivaleve_app'@'127.0.0.1' IDENTIFIED BY '__DB_PASSWORD__';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES, CREATE VIEW, CREATE TEMPORARY TABLES
  ON vivaleve.* TO 'vivaleve_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES, CREATE VIEW, CREATE TEMPORARY TABLES
  ON vivaleve.* TO 'vivaleve_app'@'127.0.0.1';
FLUSH PRIVILEGES;
