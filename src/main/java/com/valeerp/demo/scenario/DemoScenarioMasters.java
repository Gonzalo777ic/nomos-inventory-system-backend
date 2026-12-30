package com.valeerp.demo.scenario;

import com.valeerp.catalog.BrandDtos.CreateBrandRequest;
import com.valeerp.catalog.BrandService;
import com.valeerp.catalog.CatalogProductDtos.CreateProductRequest;
import com.valeerp.catalog.CatalogProductService;
import com.valeerp.catalog.CatalogUomDtos.CreateUomRequest;
import com.valeerp.catalog.CatalogUomService;
import com.valeerp.catalog.CategoryDtos.CreateCategoryRequest;
import com.valeerp.catalog.CategoryService;
import com.valeerp.catalog.model.Brand;
import com.valeerp.catalog.model.Category;
import com.valeerp.catalog.model.CostingMethod;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.catalog.model.UnitOfMeasure;
import com.valeerp.catalog.repository.BrandRepository;
import com.valeerp.catalog.repository.CategoryRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.catalog.repository.UnitOfMeasureRepository;
import com.valeerp.demo.scenario.DemoScenarioData.Item;
import com.valeerp.inventory.BranchDtos.CreateBranchRequest;
import com.valeerp.inventory.BranchService;
import com.valeerp.inventory.WarehouseDtos.CreateWarehouseRequest;
import com.valeerp.inventory.WarehouseDtos.WarehouseResponse;
import com.valeerp.inventory.WarehouseService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Sucursal, almacén y catálogo del escenario de demostración. */
@Component
@ConditionalOnProperty(name = DemoScenarioSeeder.ENABLED, havingValue = "true")
class DemoScenarioMasters {

    private final BranchService branches;
    private final WarehouseService warehouses;
    private final CategoryService categories;
    private final BrandService brands;
    private final CatalogUomService units;
    private final CatalogProductService products;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final UnitOfMeasureRepository unitRepository;
    private final ProductRepository productRepository;

    DemoScenarioMasters(BranchService branches, WarehouseService warehouses, CategoryService categories,
                        BrandService brands, CatalogUomService units, CatalogProductService products,
                        CategoryRepository categoryRepository, BrandRepository brandRepository,
                        UnitOfMeasureRepository unitRepository, ProductRepository productRepository) {
        this.branches = branches;
        this.warehouses = warehouses;
        this.categories = categories;
        this.brands = brands;
        this.units = units;
        this.products = products;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.unitRepository = unitRepository;
        this.productRepository = productRepository;
    }

    Long warehouse(Long companyId) {
        Long branchId = branches.listByCompany(companyId).stream()
                .filter(branch -> DemoScenarioData.BRANCH_CODE.equals(branch.code()))
                .map(branch -> branch.id())
                .findAny()
                .orElseGet(() -> branches.create(new CreateBranchRequest(companyId, DemoScenarioData.BRANCH_CODE,
                        DemoScenarioData.BRANCH_NAME, DemoScenarioData.ADDRESS)).id());
        List<WarehouseResponse> existing = warehouses.listByCompany(companyId);
        for (WarehouseResponse warehouse : existing) {
            if (DemoScenarioData.WAREHOUSE_CODE.equals(warehouse.code())) {
                if (!Objects.equals(warehouse.branchId(), branchId)) {
                    branches.assignWarehouse(warehouse.id(), branchId);
                }
                return warehouse.id();
            }
        }
        boolean main = existing.stream().noneMatch(WarehouseResponse::main);
        return warehouses.create(new CreateWarehouseRequest(companyId, branchId, DemoScenarioData.WAREHOUSE_CODE,
                DemoScenarioData.WAREHOUSE_NAME, DemoScenarioData.ADDRESS, main)).id();
    }

    /** Devuelve el id de cada producto por SKU. */
    Map<String, Long> catalog() {
        Map<DemoScenarioData.Category, Long> categoryIds = new EnumMap<>(DemoScenarioData.Category.class);
        for (DemoScenarioData.Category category : DemoScenarioData.Category.values()) {
            categoryIds.put(category, categoryRepository.findByName(category.label).map(Category::getId)
                    .orElseGet(() -> categories.create(new CreateCategoryRequest(category.label,
                            DemoScenarioData.NOTES, null)).id()));
        }
        Map<DemoScenarioData.Brand, Long> brandIds = new EnumMap<>(DemoScenarioData.Brand.class);
        for (DemoScenarioData.Brand brand : DemoScenarioData.Brand.values()) {
            brandIds.put(brand, brandRepository.findByCode(brand.code).map(Brand::getId)
                    .orElseGet(() -> brands.create(new CreateBrandRequest(brand.label, brand.code, null, null)).id()));
        }
        Map<DemoScenarioData.Unit, Long> unitIds = new EnumMap<>(DemoScenarioData.Unit.class);
        for (DemoScenarioData.Unit unit : DemoScenarioData.Unit.values()) {
            unitIds.put(unit, unitRepository.findByAbbreviation(unit.abbreviation).map(UnitOfMeasure::getId)
                    .orElseGet(() -> units.createUnit(new CreateUomRequest(unit.label, unit.abbreviation,
                            unit.category.name())).id()));
        }
        Map<String, Long> productIds = new LinkedHashMap<>();
        for (Item item : DemoScenarioData.items()) {
            productIds.put(item.sku(), productRepository.findBySku(item.sku()).map(Product::getId)
                    .orElseGet(() -> products.create(new CreateProductRequest(item.sku(), item.name(),
                            ProductType.STORABLE.name(), null, brandIds.get(item.brand()),
                            categoryIds.get(item.category()), unitIds.get(item.unit()),
                            item.price().amount(), item.price().currencyCode(), DemoScenarioData.MIN_STOCK,
                            CostingMethod.AVERAGE, item.cost().amount(), item.cost().currencyCode())).id()));
        }
        return productIds;
    }
}
