package com.valeerp.notification;

import com.valeerp.kernel.company.CompanyScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Episodio vigente de una condición notificada; al cerrarse permite volver a avisar. */
@Entity
@Table(name = "notification_episodes", uniqueConstraints = @UniqueConstraint(
        name = "uq_notification_episodes_condition", columnNames = {"company_id", "condition_key"}))
public class NotificationEpisode extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "condition_key", nullable = false, length = 80)
    private String conditionKey;

    @Column(nullable = false)
    private int episode;

    @Column(name = "is_open", nullable = false)
    private boolean open;

    protected NotificationEpisode() {
    }

    public static NotificationEpisode start(String conditionKey) {
        NotificationEpisode created = new NotificationEpisode();
        created.conditionKey = conditionKey;
        created.episode = 1;
        created.open = true;
        return created;
    }

    /** Abre un nuevo episodio si el anterior estaba cerrado. */
    public boolean reopen() {
        if (open) {
            return false;
        }
        episode++;
        open = true;
        return true;
    }

    public void close() {
        open = false;
    }

    public String sourceKey() {
        return conditionKey + ":" + episode;
    }

    @Override
    public Long getId() {
        return id;
    }

    public String getConditionKey() {
        return conditionKey;
    }

    public boolean isOpen() {
        return open;
    }
}
