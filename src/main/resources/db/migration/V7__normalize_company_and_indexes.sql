-- Normaliza compañía, versiones e índices de bases adoptadas.

DO $$
DECLARE
    fallback bigint;
    t text;
BEGIN
    SELECT company_id INTO fallback FROM default_company_snapshot WHERE id = 1;
    IF fallback IS NULL THEN
        SELECT company_id INTO fallback FROM warehouses WHERE company_id IS NOT NULL ORDER BY company_id LIMIT 1;
    END IF;
    IF fallback IS NULL THEN
        fallback := ${default_company_id};
    END IF;
    FOREACH t IN ARRAY ARRAY[
        'products',
        'warehouses',
        'inventory_items',
        'alerts',
        'audit_history',
        'branches',
        'brands',
        'business_units',
        'categories',
        'collaboration_attachment_contents',
        'collaboration_attachments',
        'collaboration_comments',
        'cycle_counts',
        'cycle_count_lines',
        'document_stock_reservations',
        'idempotency_records',
        'inbox_events',
        'internal_locations',
        'inventory_movements',
        'landed_costs',
        'landed_cost_allocations',
        'landed_cost_charges',
        'mrp_bills_of_materials',
        'mrp_bom_lines',
        'mrp_manufacturing_orders',
        'mrp_mo_component_lines',
        'mrp_mo_material_entries',
        'notification_episodes',
        'outbox_messages',
        'pickings',
        'picking_lines',
        'price_list_items',
        'price_lists',
        'price_rules',
        'product_attachments',
        'product_attribute_values',
        'product_attributes',
        'product_images',
        'product_price_history',
        'product_suppliers',
        'product_variants',
        'product_variant_attributes',
        'purchase_approval_decisions',
        'purchase_approval_levels',
        'purchase_framework_agreements',
        'purchase_framework_agreement_lines',
        'suppliers',
        'purchase_order',
        'purchase_order_detail',
        'purchase_payment_terms',
        'purchase_receipt_conditions',
        'purchase_requirements',
        'purchase_requirement_lines',
        'purchase_requirement_orders',
        'purchase_voucher_types',
        'quotations',
        'quotation_details',
        'reorder_rules',
        'stock_lots',
        'stock_serials',
        'supplier_accounts',
        'supplier_files',
        'unit_of_measures',
        'uom_conversions',
        'vendor_bills',
        'vendor_bill_lines',
        'vendor_returns',
        'vendor_return_lines',
        'warehouse_transfers',
        'warehouse_transfer_lines'
    ] LOOP
        IF EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = current_schema() AND table_name = t AND column_name = 'legal_entity_id') THEN
            EXECUTE format('UPDATE %I SET company_id = legal_entity_id WHERE company_id IS NULL AND legal_entity_id IS NOT NULL', t);
        END IF;
        EXECUTE format('UPDATE %I SET company_id = $1 WHERE company_id IS NULL', t) USING fallback;
    END LOOP;
END $$;

UPDATE purchase_order SET version = 0 WHERE version IS NULL;
ALTER TABLE purchase_order ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE purchase_order ALTER COLUMN version SET NOT NULL;
UPDATE inventory_items SET version = 0 WHERE version IS NULL;
ALTER TABLE inventory_items ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE inventory_items ALTER COLUMN version SET NOT NULL;
UPDATE stock_lots SET version = 0 WHERE version IS NULL;
ALTER TABLE stock_lots ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE stock_lots ALTER COLUMN version SET NOT NULL;
UPDATE stock_serials SET version = 0 WHERE version IS NULL;
ALTER TABLE stock_serials ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE stock_serials ALTER COLUMN version SET NOT NULL;
UPDATE landed_costs SET version = 0 WHERE version IS NULL;
ALTER TABLE landed_costs ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE landed_costs ALTER COLUMN version SET NOT NULL;
UPDATE document_stock_reservations SET version = 0 WHERE version IS NULL;
ALTER TABLE document_stock_reservations ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE document_stock_reservations ALTER COLUMN version SET NOT NULL;
UPDATE outbox_messages SET version = 0 WHERE version IS NULL;
ALTER TABLE outbox_messages ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE outbox_messages ALTER COLUMN version SET NOT NULL;

-- Retira restricciones únicas globales heredadas.
DO $$
DECLARE
    r record;
BEGIN
    FOR r IN
        SELECT t.relname AS tbl, c.conname
        FROM pg_constraint c
        JOIN pg_class t ON t.oid = c.conrelid
        JOIN pg_namespace n ON n.oid = t.relnamespace
        JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = c.conkey[1]
        WHERE n.nspname = current_schema() AND c.contype = 'u' AND array_length(c.conkey, 1) = 1
          AND (t.relname, a.attname) IN (('suppliers', 'tax_id'), ('product_attributes', 'name'),
              ('supplier_accounts', 'user_id'), ('supplier_accounts', 'username'), ('warehouse_transfers', 'code'))
    LOOP
        EXECUTE format('ALTER TABLE %I DROP CONSTRAINT IF EXISTS %I', r.tbl, r.conname);
    END LOOP;
END $$;
ALTER TABLE internal_locations DROP CONSTRAINT IF EXISTS uk_internal_location_wh_code;
ALTER TABLE reorder_rules DROP CONSTRAINT IF EXISTS uk_reorder_product_warehouse;

DROP INDEX IF EXISTS uq_products_sku_active;
DROP INDEX IF EXISTS uq_product_variants_sku_active;
DROP INDEX IF EXISTS uq_uom_abbreviation_active;
DROP INDEX IF EXISTS uq_brands_code_active;
DROP INDEX IF EXISTS uq_categories_name_active;
DROP INDEX IF EXISTS uq_price_lists_code_active;
DROP INDEX IF EXISTS uq_suppliers_tax_id_active;
DROP INDEX IF EXISTS uq_product_attributes_name_active;
DROP INDEX IF EXISTS uq_supplier_accounts_user_active;
DROP INDEX IF EXISTS uq_supplier_accounts_username_active;
DROP INDEX IF EXISTS uq_purchase_approval_levels_threshold_active;

CREATE INDEX IF NOT EXISTS ix_products_company ON products (company_id);
CREATE INDEX IF NOT EXISTS ix_warehouses_company ON warehouses (company_id);
CREATE INDEX IF NOT EXISTS ix_inventory_items_company ON inventory_items (company_id);
CREATE INDEX IF NOT EXISTS ix_alerts_company ON alerts (company_id);
CREATE INDEX IF NOT EXISTS ix_audit_history_entity ON audit_history (entity_type, entity_id, occurred_at);
CREATE INDEX IF NOT EXISTS ix_audit_history_company ON audit_history (company_id);
CREATE INDEX IF NOT EXISTS ix_branches_company ON branches (company_id);
CREATE INDEX IF NOT EXISTS ix_brands_company ON brands (company_id);
CREATE INDEX IF NOT EXISTS ix_business_units_company ON business_units (company_id);
CREATE INDEX IF NOT EXISTS ix_categories_company ON categories (company_id);
CREATE INDEX IF NOT EXISTS ix_collaboration_attachment_contents_company ON collaboration_attachment_contents (company_id);
CREATE INDEX IF NOT EXISTS ix_collaboration_attachments_target ON collaboration_attachments (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS ix_collaboration_attachments_company ON collaboration_attachments (company_id);
CREATE INDEX IF NOT EXISTS ix_collaboration_comments_target ON collaboration_comments (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS ix_collaboration_comments_company ON collaboration_comments (company_id);
CREATE INDEX IF NOT EXISTS ix_cycle_counts_company ON cycle_counts (company_id);
CREATE INDEX IF NOT EXISTS ix_cycle_count_lines_company ON cycle_count_lines (company_id);
CREATE INDEX IF NOT EXISTS document_stock_reservations_expiry_idx ON document_stock_reservations (status, expires_at);
CREATE INDEX IF NOT EXISTS ix_document_stock_reservations_company ON document_stock_reservations (company_id);
CREATE INDEX IF NOT EXISTS document_stock_reservation_lines_idx ON document_stock_reservation_lines (reservation_id);
CREATE INDEX IF NOT EXISTS ix_idempotency_expires ON idempotency_records (expires_at);
CREATE INDEX IF NOT EXISTS ix_idempotency_records_company ON idempotency_records (company_id);
CREATE INDEX IF NOT EXISTS ix_internal_locations_company ON internal_locations (company_id);
CREATE INDEX IF NOT EXISTS ix_inventory_movements_company ON inventory_movements (company_id);
CREATE INDEX IF NOT EXISTS ix_landed_costs_order ON landed_costs (purchase_order_id);
CREATE INDEX IF NOT EXISTS ix_landed_costs_company ON landed_costs (company_id);
CREATE INDEX IF NOT EXISTS ix_landed_cost_allocations_company ON landed_cost_allocations (company_id);
CREATE INDEX IF NOT EXISTS ix_landed_cost_charges_company ON landed_cost_charges (company_id);
CREATE INDEX IF NOT EXISTS ix_mrp_bills_of_materials_company ON mrp_bills_of_materials (company_id);
CREATE INDEX IF NOT EXISTS ix_mrp_bom_lines_company ON mrp_bom_lines (company_id);
CREATE INDEX IF NOT EXISTS ix_mrp_manufacturing_orders_company ON mrp_manufacturing_orders (company_id);
CREATE INDEX IF NOT EXISTS ix_mrp_mo_component_lines_company ON mrp_mo_component_lines (company_id);
CREATE INDEX IF NOT EXISTS ix_mrp_mo_material_entries_company ON mrp_mo_material_entries (company_id);
CREATE INDEX IF NOT EXISTS ix_notification_episodes_company ON notification_episodes (company_id);
CREATE INDEX IF NOT EXISTS outbox_messages_status_next ON outbox_messages (status, next_attempt_at);
CREATE INDEX IF NOT EXISTS outbox_messages_aggregate ON outbox_messages (aggregate_key, id);
CREATE INDEX IF NOT EXISTS ix_outbox_messages_company ON outbox_messages (company_id);
CREATE INDEX IF NOT EXISTS ix_pickings_company ON pickings (company_id);
CREATE INDEX IF NOT EXISTS ix_picking_lines_company ON picking_lines (company_id);
CREATE INDEX IF NOT EXISTS ix_price_list_items_company ON price_list_items (company_id);
CREATE INDEX IF NOT EXISTS ix_price_lists_company ON price_lists (company_id);
CREATE INDEX IF NOT EXISTS ix_price_rules_company ON price_rules (company_id);
CREATE INDEX IF NOT EXISTS ix_product_attachments_company ON product_attachments (company_id);
CREATE INDEX IF NOT EXISTS ix_product_attribute_values_company ON product_attribute_values (company_id);
CREATE INDEX IF NOT EXISTS ix_product_attributes_company ON product_attributes (company_id);
CREATE INDEX IF NOT EXISTS ix_product_images_company ON product_images (company_id);
CREATE INDEX IF NOT EXISTS ix_price_history_product ON product_price_history (product_id, changed_at);
CREATE INDEX IF NOT EXISTS ix_price_history_changed_at ON product_price_history (changed_at);
CREATE INDEX IF NOT EXISTS ix_product_price_history_company ON product_price_history (company_id);
CREATE INDEX IF NOT EXISTS ix_product_suppliers_company ON product_suppliers (company_id);
CREATE INDEX IF NOT EXISTS ix_product_variants_company ON product_variants (company_id);
CREATE INDEX IF NOT EXISTS ix_product_variant_attributes_company ON product_variant_attributes (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_approval_decisions_order ON purchase_approval_decisions (purchase_order_id);
CREATE INDEX IF NOT EXISTS ix_purchase_approval_decisions_company ON purchase_approval_decisions (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_approval_levels_company ON purchase_approval_levels (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_framework_agreements_company ON purchase_framework_agreements (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_framework_agreement_lines_company ON purchase_framework_agreement_lines (company_id);
CREATE INDEX IF NOT EXISTS ix_suppliers_company ON suppliers (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_order_company ON purchase_order (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_order_detail_company ON purchase_order_detail (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_payment_terms_company ON purchase_payment_terms (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_receipt_conditions_company ON purchase_receipt_conditions (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_requirements_company ON purchase_requirements (company_id);
CREATE INDEX IF NOT EXISTS idx_requirement_lines_requirement ON purchase_requirement_lines (requirement_id);
CREATE INDEX IF NOT EXISTS idx_requirement_lines_reorder_rule ON purchase_requirement_lines (reorder_rule_id);
CREATE INDEX IF NOT EXISTS ix_purchase_requirement_lines_company ON purchase_requirement_lines (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_requirement_orders_company ON purchase_requirement_orders (company_id);
CREATE INDEX IF NOT EXISTS ix_purchase_voucher_types_company ON purchase_voucher_types (company_id);
CREATE INDEX IF NOT EXISTS ix_quotations_company ON quotations (company_id);
CREATE INDEX IF NOT EXISTS ix_quotation_details_company ON quotation_details (company_id);
CREATE INDEX IF NOT EXISTS ix_reorder_rules_company ON reorder_rules (company_id);
CREATE INDEX IF NOT EXISTS ix_stock_lots_company ON stock_lots (company_id);
CREATE INDEX IF NOT EXISTS ix_stock_serials_company ON stock_serials (company_id);
CREATE INDEX IF NOT EXISTS ix_supplier_accounts_company ON supplier_accounts (company_id);
CREATE INDEX IF NOT EXISTS ix_supplier_files_supplier ON supplier_files (supplier_id);
CREATE INDEX IF NOT EXISTS ix_supplier_files_company ON supplier_files (company_id);
CREATE INDEX IF NOT EXISTS ix_unit_of_measures_company ON unit_of_measures (company_id);
CREATE INDEX IF NOT EXISTS ix_uom_conversions_company ON uom_conversions (company_id);
CREATE INDEX IF NOT EXISTS ix_vendor_bills_company ON vendor_bills (company_id);
CREATE INDEX IF NOT EXISTS ix_vendor_bill_lines_company ON vendor_bill_lines (company_id);
CREATE INDEX IF NOT EXISTS ix_vendor_returns_company ON vendor_returns (company_id);
CREATE INDEX IF NOT EXISTS ix_vendor_return_lines_company ON vendor_return_lines (company_id);
CREATE INDEX IF NOT EXISTS ix_warehouse_transfers_company ON warehouse_transfers (company_id);
CREATE INDEX IF NOT EXISTS ix_warehouse_transfer_lines_company ON warehouse_transfer_lines (company_id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_products_sku_company_active ON products (company_id, sku) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_variants_sku_company_active ON product_variants (company_id, sku) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_uom_abbreviation_company_active ON unit_of_measures (company_id, abbreviation) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_brands_code_company_active ON brands (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_categories_name_company_active ON categories (company_id, name) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_price_lists_code_company_active ON price_lists (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_attributes_name_company_active ON product_attributes (company_id, name) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_branches_company_code_active ON branches (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_warehouses_company_code_active ON warehouses (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_internal_locations_wh_code_active ON internal_locations (warehouse_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_reorder_rules_product_warehouse_active ON reorder_rules (product_id, warehouse_id) WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS ix_warehouses_branch ON warehouses (branch_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_warehouse_transfers_company_code ON warehouse_transfers (company_id, code);
CREATE UNIQUE INDEX IF NOT EXISTS uq_suppliers_tax_id_company_active ON suppliers (company_id, tax_id) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_supplier_accounts_user_company_active ON supplier_accounts (company_id, user_id) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_supplier_accounts_username_company_active ON supplier_accounts (company_id, username) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_purchase_approval_levels_company_threshold_active ON purchase_approval_levels (company_id, threshold_currency, threshold_amount) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_purchase_payment_terms_company_code_active ON purchase_payment_terms (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_purchase_voucher_types_company_code_active ON purchase_voucher_types (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_purchase_receipt_conditions_company_code_active ON purchase_receipt_conditions (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_business_units_company_code_active ON business_units (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_purchase_framework_agreements_company_code_active ON purchase_framework_agreements (company_id, code) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_mrp_bills_of_materials_company_code_active ON mrp_bills_of_materials (company_id, code) WHERE deleted_at IS NULL;

-- ON CONFLICT de idempotencia exige esta unicidad.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint c JOIN pg_class t ON t.oid = c.conrelid
                   JOIN pg_namespace n ON n.oid = t.relnamespace
                   WHERE n.nspname = current_schema() AND t.relname = 'idempotency_records'
                     AND c.conname = 'uq_idempotency_scope') THEN
        ALTER TABLE idempotency_records ADD CONSTRAINT uq_idempotency_scope
            UNIQUE (company_id, actor, operation, idempotency_key);
    END IF;
END $$;
