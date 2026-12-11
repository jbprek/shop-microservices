-- Baseline schema of the inventory service, as of the introduction of Flyway.
-- Generated from the JPA mappings for PostgreSQL, then edited by hand: event_publication.serialized_event is text,
-- because Spring Modulith stores each whole event there as JSON and Hibernate's default varchar(255) is too short.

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

create table inbox_processed_events (
    processed_at timestamp(6) with time zone not null,
    event_id uuid not null,
    event_type varchar(100) not null,
    primary key (event_id)
);

create table inventory_reservations (
    quantity integer not null,
    order_id uuid not null,
    product_id uuid not null,
    primary key (order_id, product_id)
);

create table inventory_stock_items (
    on_hand integer not null,
    version bigint not null,
    product_id uuid not null,
    primary key (product_id)
);

alter table inventory_reservations
    add constraint fk_inventory_reservations_inventory_stock_items foreign key (product_id) references inventory_stock_items;
