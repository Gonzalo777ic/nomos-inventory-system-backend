package com.valeerp.inventory.stock;

import com.valeerp.inventory.stock.StockAlertDtos.ExpirySnapshot;
import com.valeerp.inventory.stock.StockAlertDtos.LowStockSnapshot;
import com.valeerp.kernel.ErpLinks;
import com.valeerp.notification.NotificationPublisher;
import com.valeerp.notification.NotificationType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Notificaciones de stock bajo y lotes por vencer. */
@Component
public class StockNotifications {

    private static final String LOW_STOCK_PREFIX = "low-stock:";

    private final NotificationPublisher publisher;
    private final String permission;

    public StockNotifications(NotificationPublisher publisher,
                              @Value("${valeerp.notifications.stock-permission}") String permission) {
        this.publisher = publisher;
        this.permission = permission;
    }

    /** Avisa una vez por episodio de stock bajo y cierra los episodios ya repuestos. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lowStock(List<LowStockSnapshot> snapshots) {
        Set<String> current = new HashSet<>();
        for (LowStockSnapshot snapshot : snapshots) {
            String condition = LOW_STOCK_PREFIX + snapshot.productId();
            current.add(condition);
            publisher.openEpisode(condition).ifPresent(key -> publisher.publishOnce(NotificationType.LOW_STOCK, key,
                    "Stock bajo: " + snapshot.productName(),
                    snapshot.sku() + " · Stock " + snapshot.currentStock() + " / umbral " + snapshot.minStockThreshold(),
                    ErpLinks.ALERTS, permission));
        }
        publisher.closeEpisodesExcept(LOW_STOCK_PREFIX, current);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void expiringLots(List<ExpirySnapshot> snapshots) {
        for (ExpirySnapshot snapshot : snapshots) {
            String lot = snapshot.lotNumber() == null ? "#" + snapshot.inventoryItemId() : snapshot.lotNumber();
            publisher.publishOnce(NotificationType.DUE_DATE,
                    "lot-expiry:" + snapshot.inventoryItemId() + ":" + snapshot.expirationDate() + ":" + snapshot.level(),
                    "Lote " + lot + " vence el " + snapshot.expirationDate(),
                    "Producto " + snapshot.productSku(),
                    ErpLinks.EXPIRING_LOTS, permission);
        }
    }
}
