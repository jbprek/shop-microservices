-- Inventory keeps the SKU from ProductRegistered, so stock can be imported by SKU (docs/adr/0019).
-- Nullable: items tracked before this migration have none.
alter table inventory_stock_items add column sku varchar(32);

alter table inventory_stock_items add constraint uk_inventory_stock_items_sku unique (sku);
