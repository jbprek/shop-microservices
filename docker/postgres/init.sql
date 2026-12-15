-- Runs once, when the Postgres volume is created (docker-entrypoint-initdb.d), as the superuser in database "shop".
-- One login role and one schema per service (ADR-0018). The role owns its schema and has no grants on the others,
-- so a service cannot read another service's tables. Postgres' default search_path ("$user", public) makes the
-- schema named after the role the default, so Flyway and Hibernate need no schema settings.

revoke all on database shop from public;

create role catalog login password 'catalog';
create schema catalog authorization catalog;

create role orders login password 'orders';
create schema orders authorization orders;

create role inventory login password 'inventory';
create schema inventory authorization inventory;

grant connect, temporary on database shop to catalog, orders, inventory;
