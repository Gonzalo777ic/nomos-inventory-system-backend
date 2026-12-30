-- Apoyo a la carga por lote de variantes e imágenes del listado paginado del catálogo.
CREATE INDEX IF NOT EXISTS ix_product_variants_product_active
    ON product_variants (company_id, product_id) WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS ix_product_images_main_active
    ON product_images (company_id, product_id) WHERE deleted_at IS NULL AND is_main;
