# MRP — puertos de integración con inventario

Fecha: 10 de noviembre de 2026. Alcance: inventario de ValeERP (App MRP).

## Objetivo

La orden de fabricación (`ManufacturingOrder`) emite hechos de consumo y producción
que se traducen en movimientos reales del libro de inventario.

## Puerto y adaptador

`com.valeerp.integration.mrp.InventoryMovementPort`, implementado por
`com.valeerp.inventory.adapter.StockInventoryMovementAdapter`.

| Método | Hecho | Efecto |
|---|---|---|
| `publishConsume(ComponentConsumed)` | Consumo o merma de componente | Salida por FEFO; cada movimiento nombra su lote. Devuelve el coste unitario real. |
| `publishProduce(FinishedGoodProduced)` | Entrada de producto terminado | `StockService.receive` con lote `OF-<código>` y coste real de materiales. |

Referencia: `referenceId = manufacturingOrderId`, `referenceService = "MRP_MANUFACTURING_ORDER"`.
Los productos de tipo servicio no mueven stock.

## Multi-nivel BOM

La explosión de hojas vive en `BomService.explode` / `theoreticalLeaves`.
La OF congela ese snapshot al `confirm`; el puerto solo ve productos hoja y cantidades.
