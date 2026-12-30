# ValeERP Inventory

Servicio de catálogo, inventario, abastecimiento y manufactura de ValeERP. Usa Spring Boot 3.4, Java 17 y PostgreSQL.

## Arranque

```bash
./mvnw clean spring-boot:run
```

La conexión se configura con `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`. Para cargar datos de demostración usa el perfil `local` (`spring.profiles.active=local`).

El escenario de demostración de ferretería se activa con `VALEERP_DEMO_ENABLED=true` y está descrito en `valeerp-docs/demo-data.md`.

## Migraciones de base de datos

Flyway administra el esquema y Hibernate solo lo valida (`spring.jpa.hibernate.ddl-auto=validate`). Las migraciones están en `src/main/resources/db/migration` y se aplican automáticamente al iniciar el servicio.

| Versión | Contenido |
| --- | --- |
| `V1__baseline.sql` | Catálogo |
| `V2__inventory.sql` | Inventario |
| `V3__procurement.sql` | Abastecimiento |
| `V4__manufacturing.sql` | Manufactura |
| `V5__platform.sql` | Auditoría, outbox, idempotencia, notificaciones y colaboración |
| `V6__adopt_existing_schema.sql` | Tablas y columnas recientes con `IF NOT EXISTS` |
| `V7__normalize_company_and_indexes.sql` | Compañía, versiones e índices únicos parciales |
| `V8__catalog_page_indexes.sql` | Índices de variantes e imágenes del listado del catálogo |

### Base nueva

Crea una base PostgreSQL vacía e inicia el servicio. Flyway ejecuta todas las versiones desde `V1`.

### Base existente creada con `ddl-auto=update`

1. Haz un respaldo: `pg_dump valeerp_inventory_db > respaldo.sql`.
2. Si hay filas sin compañía y la base no registra una compañía por defecto, indica cuál usar con `VALEERP_MIGRATION_DEFAULT_COMPANY_ID` (por defecto `1`).
3. Inicia el servicio. Con `spring.flyway.baseline-on-migrate=true`, Flyway marca la base como versión `5` y aplica `V6` y `V7`.
4. Revisa el historial: `SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;`

Si Hibernate informa una diferencia de esquema, corrígela con una nueva migración. No vuelvas a activar `ddl-auto=update`.

### Cambios futuros

- Agrega el siguiente archivo `V9__descripcion.sql` junto con el cambio de la entidad.
- No edites una migración ya aplicada.
- Los códigos únicos de maestros usan índices parciales `WHERE deleted_at IS NULL`.
- El código Java no ejecuta DDL. Los inicializadores de arranque solo siembran datos.

## Permisos

Los permisos de escritura salen de los códigos que publica identidad. El respaldo por rol está desactivado (`valeerp.security.permission-role-fallback=false`). Actívalo temporalmente con `VALEERP_PERMISSION_ROLE_FALLBACK=true` solo si identidad aún no ha sembrado esos códigos.

## Pruebas

```bash
./mvnw clean test
```

- `BoundedContextArchitectureTest` (ArchUnit) verifica que los contextos se comuniquen mediante los contratos de `com.valeerp.integration` y el modelo publicado del catálogo.
- `PurchaseFlowIntegrationTest` recorre orden de compra, aprobación, recepción, movimiento de stock y factura de proveedor.

Las pruebas de integración extienden `IntegrationTestSupport`, que simula identidad y los catálogos de comercial. Usan el esquema `inventory_test` de PostgreSQL, aislado de los datos de desarrollo. Puedes apuntarlas a otra base con `TEST_DB_URL`, `TEST_DB_USERNAME` y `TEST_DB_PASSWORD`.

### Pruebas con otra base de datos

Las migraciones usan SQL de PostgreSQL. Si agregas una prueba con H2 u otro motor, desactiva Flyway y deja que Hibernate cree ese esquema temporal:

```properties
spring.flyway.enabled=false
spring.jpa.hibernate.ddl-auto=create-drop
```
