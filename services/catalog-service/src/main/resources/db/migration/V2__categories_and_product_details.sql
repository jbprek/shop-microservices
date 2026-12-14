-- Category hierarchy (top-level category -> subcategory) and descriptive product attributes.
-- Name uniqueness per level (case-insensitive) is checked by the application: an expression index would not run on
-- the H2 database used by the tests.

create table catalog_categories (
    id uuid not null,
    name varchar(100) not null,
    parent_id uuid,
    version bigint not null,
    primary key (id),
    constraint fk_catalog_categories_parent foreign key (parent_id) references catalog_categories (id)
);

create index idx_catalog_categories_parent on catalog_categories (parent_id);

alter table catalog_products add column category_id uuid;
alter table catalog_products add column subcategory_id uuid;
alter table catalog_products add column image_url varchar(2048);
alter table catalog_products add column description varchar(4000);

alter table catalog_products
    add constraint fk_catalog_products_category foreign key (category_id) references catalog_categories (id);
alter table catalog_products
    add constraint fk_catalog_products_subcategory foreign key (subcategory_id) references catalog_categories (id);

create index idx_catalog_products_category on catalog_products (category_id);
create index idx_catalog_products_subcategory on catalog_products (subcategory_id);
