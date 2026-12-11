-- Baseline schema of the orders service, as of the introduction of Flyway.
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

create table order_lines (
    currency varchar(3) not null,
    quantity integer not null,
    unit_price numeric(19,4) not null,
    id uuid not null,
    order_id uuid not null,
    product_id uuid not null,
    product_name varchar(200) not null,
    primary key (id)
);

create table orders (
    closed_at timestamp(6) with time zone,
    placed_at timestamp(6) with time zone not null,
    version bigint not null,
    id uuid not null,
    status varchar(20) not null,
    customer_id varchar(64) not null,
    closing_reason varchar(500),
    primary key (id)
);

create table product_replicas (
    currency varchar(3) not null,
    orderable boolean not null,
    price numeric(19,4) not null,
    version bigint not null,
    product_id uuid not null,
    name varchar(200) not null,
    primary key (product_id)
);

alter table order_lines
    add constraint fk_order_lines_orders foreign key (order_id) references orders;
