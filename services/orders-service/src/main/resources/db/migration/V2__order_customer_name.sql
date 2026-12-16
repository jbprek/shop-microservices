-- The customer's name at placement, for managers browsing orders (docs/adr/0024). Older orders have none.
alter table orders add column customer_name varchar(255);

-- Order search lists newest first
create index ix_orders_placed_at on orders (placed_at desc);
