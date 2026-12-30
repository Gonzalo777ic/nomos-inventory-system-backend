package com.valeerp.inventory.stock;

import com.valeerp.notification.NotificationSource;
import org.springframework.stereotype.Component;

@Component
public class StockNotificationSource implements NotificationSource {

    private final StockAlertService alerts;
    private final StockNotifications notifications;

    public StockNotificationSource(StockAlertService alerts, StockNotifications notifications) {
        this.alerts = alerts;
        this.notifications = notifications;
    }

    @Override
    public void scan() {
        notifications.lowStock(alerts.calculateLowStock());
        notifications.expiringLots(alerts.calculateExpiryAlerts());
    }
}
