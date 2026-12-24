#!/bin/bash
# Runs once, when the MySQL volume is empty: a database and a limited account for each service that has data. The passwords are made
# by init-env.sh (letters and digits only, so they need no quoting here).
set -euo pipefail
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot <<SQL
CREATE DATABASE IF NOT EXISTS identity_service CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'identity_app'@'%' IDENTIFIED BY '${IDENTITY_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON identity_service.* TO 'identity_app'@'%';
CREATE DATABASE IF NOT EXISTS finance_service CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'finance_app'@'%' IDENTIFIED BY '${FINANCE_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON finance_service.* TO 'finance_app'@'%';
-- The Admin's backups (made by the identity service) hold both databases: reading only.
GRANT SELECT, SHOW VIEW, TRIGGER, LOCK TABLES ON finance_service.* TO 'identity_app'@'%';
SQL
