package com.aminio.medicare.model;

import com.aminio.medicare.model.Enums.InventoryType;
import java.math.BigDecimal;

/** Stock tracking for a medicine. current_quantity is a cache; the ledger is truth. */
public class Inventory {
    public long id;
    public long medicineId;
    public long userId;
    public InventoryType inventoryType = InventoryType.COUNTABLE;
    public BigDecimal initialQuantity;
    public BigDecimal currentQuantity;
    public String unit;
    public BigDecimal lowStockThreshold;
    public int version = 1;
    public long updatedAt;

    public String medicineName; // joined display field

    public boolean isLow() {
        return lowStockThreshold != null
                && currentQuantity != null
                && currentQuantity.compareTo(lowStockThreshold) <= 0;
    }

    public boolean isOut() {
        return currentQuantity == null || currentQuantity.signum() <= 0;
    }
}
