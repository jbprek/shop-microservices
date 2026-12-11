-- Baseline schema of the catalog service, as of the introduction of Flyway.
-- Generated from the JPA mappings for PostgreSQL, then edited by hand: event_publication.serialized_event is text,
-- because Spring Modulith stores each whole event there as JSON and Hibernate's default varchar(255) is too short.

create table catalog_products (
    currency varchar(3) not null,
    price numeric(19,4) not null,
    version bigint not null,
    id uuid not null,
    status varchar(20) not null,
    sku varchar(32) not null unique,
    name varchar(200) not null,
    primary key (id)
);

create table event_publication (
    completion_attempts integer not null,
    completion_date timestamp(6) with time zone,
    last_resubmission_date timestamp(6) with time zone,
    publication_date timestamp(6) with time zone not null,
    id uuid not null,
    event_type varchar(255) not null,
    listener_id varchar(255) not null,
    serialized_event text not null,
    status varchar(255) check ((status in ('PUBLISHED','PROCESSING','COMPLETED','FAILED','RESUBMITTED'))),
    primary key (id)
);
