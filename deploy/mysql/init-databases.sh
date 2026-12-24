#!/bin/bash
# Runs once, when the MySQL volume is empty: one database and one limited account per service. The passwords are made
# by init-env.sh (letters and digits only, so they need no quoting here).
set -euo pipefail
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot <<SQL
CREATE DATABASE IF NOT EXISTS identity_service CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS log_service CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'identity_app'@'%' IDENTIFIED BY '${IDENTITY_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'log_app'@'%' IDENTIFIED BY '${LOG_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON identity_service.* TO 'identity_app'@'%';
GRANT ALL PRIVILEGES ON log_service.* TO 'log_app'@'%';
SQL
