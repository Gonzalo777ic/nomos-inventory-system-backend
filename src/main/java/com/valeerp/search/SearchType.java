package com.valeerp.search;

import com.valeerp.kernel.security.WritePermission;

public enum SearchType {
    PRODUCT(WritePermission.CATALOG_PRODUCT_READ),
    SUPPLIER(WritePermission.PURCHASE_SUPPLIER_READ),
    PURCHASE_ORDER(WritePermission.PURCHASE_ORDER_READ),
    VENDOR_BILL(WritePermission.PURCHASE_VENDOR_BILL_READ);

    private final WritePermission permission;

    SearchType(WritePermission permission) {
        this.permission = permission;
    }

    public WritePermission permission() {
        return permission;
    }
}
