package com.aminio.medicare.model;

import com.aminio.medicare.model.Enums.InventoryTransactionType;
import java.math.BigDecimal;

/** An immutable ledger entry; the source of truth for inventory balances. */
public class InventoryTransaction {
    public long id;
    public long inventoryId;
    public long userId;
    public InventoryTransactionType transactionType;
    public BigDecimal quantityChange;
    public BigDecimal balanceAfter;
    public String unit;
    public Long doseEventId;
    public String reason;
    public long createdAt;
}
