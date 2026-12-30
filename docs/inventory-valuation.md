# Valoración de inventario

`InventoryValuationService` valora el stock al coste promedio ponderado móvil de cada producto.

- Cada `InventoryMovement` guarda `unitCost` y `averageCostAfter`.
- Las entradas recalculan el promedio; las salidas se valorizan al promedio vigente.
- Las transferencias internas no alteran el promedio.
- Los movimientos legados sin coste se reconstruyen con el coste del quant.

## API

`GET /api/inventory/valuation?mode=PERPETUAL|PERIODIC&warehouseId=&asOf=`

- `PERPETUAL`: stock vigente y mercadería en tránsito.
- `PERIODIC`: stock a la fecha de corte `asOf`, reconstruido desde el libro.

`GET /api/inventory/kardex?productId=&warehouseId=&from=&to=`

No se publican asientos contables desde inventario.
