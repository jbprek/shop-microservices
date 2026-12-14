-- Baseline schema of the catalog service, as of the introduction of Flyway.
-- Generated from the JPA mappings for PostgreSQL, then edited by hand: event_publication.serialized_event is text,
-- because Spring Modulith stores each whole event there as JSON and Hibernate's default varchar(255) is too short.

-- Category tree of any depth (adjacency list), e.g. Hardware -> Peripherals -> Input devices -> Mouse.
-- Name uniqueness among siblings (case-insensitive) is checked by the application: an expression index would not
-- run on the H2 database used by the tests.
create table catalog_categories (
    id uuid not null,
    name varchar(100) not null,
    parent_id uuid,
    version bigint not null,
    primary key (id),
    constraint fk_catalog_categories_parent foreign key (parent_id) references catalog_categories (id)
);

create index idx_catalog_categories_parent on catalog_categories (parent_id);

create table catalog_products (
    currency varchar(3) not null,
    price numeric(19,4) not null,
    version bigint not null,
    id uuid not null,
    status varchar(20) not null,
    sku varchar(32) not null unique,
    name varchar(200) not null,
    category_id uuid not null,           -- a leaf category only; ancestors follow from parent_id
    image_url varchar(2048),
    description varchar(4000),
    primary key (id),
    constraint fk_catalog_products_category foreign key (category_id) references catalog_categories (id)
);

create index idx_catalog_products_category on catalog_products (category_id);
create index idx_catalog_products_name on catalog_products (name, id); -- product listings are ordered by name, id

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
