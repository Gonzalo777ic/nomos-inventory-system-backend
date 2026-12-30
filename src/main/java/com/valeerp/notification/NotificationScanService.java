package com.valeerp.notification;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Ejecuta las revisiones de notificación de la compañía activa. */
@Service
public class NotificationScanService {

    private final List<NotificationSource> sources;

    public NotificationScanService(List<NotificationSource> sources) {
        this.sources = sources;
    }

    @Transactional
    public void scan() {
        sources.forEach(NotificationSource::scan);
    }
}
