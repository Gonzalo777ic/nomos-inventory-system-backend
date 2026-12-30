package com.valeerp.notification;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxPublisher;
import com.valeerp.outbox.OutboxRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Encola notificaciones en el outbox; el despachador las entrega a identidad. */
@Component
public class NotificationPublisher {

    private static final String KEY_PREFIX = "notification:";

    private final NotificationEpisodeRepository episodes;
    private final OutboxPublisher outbox;
    private final OutboxRepository repository;

    public NotificationPublisher(OutboxPublisher outbox, OutboxRepository repository,
                                 NotificationEpisodeRepository episodes) {
        this.episodes = episodes;
        this.outbox = outbox;
        this.repository = repository;
    }

    /** Encola la notificación una sola vez por {@code sourceKey} dentro de la compañía. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean publishOnce(NotificationType type, String sourceKey, String title, String body, String link,
                               String recipientPermission) {
        NotificationMessage message = new NotificationMessage(CompanyContext.current(), type, title, body, link,
                NotificationMessage.SOURCE_SERVICE, sourceKey, List.of(), recipientPermission);
        String aggregateKey = KEY_PREFIX + message.sourceKey();
        if (repository.existsByEventTypeAndAggregateKey(IntegrationEvents.NOTIFICATION, aggregateKey)) {
            return false;
        }
        outbox.publish(IntegrationEvents.NOTIFICATION, aggregateKey, message);
        return true;
    }

    /** Clave del episodio si la condición acaba de empezar. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<String> openEpisode(String condition) {
        NotificationEpisode episode = episodes.findByConditionKey(condition).orElse(null);
        if (episode == null) {
            return Optional.of(episodes.save(NotificationEpisode.start(condition)).sourceKey());
        }
        return episode.reopen() ? Optional.of(episode.sourceKey()) : Optional.empty();
    }

    /** Cierra los episodios del prefijo cuya condición ya no se cumple. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeEpisodesExcept(String prefix, Set<String> active) {
        for (NotificationEpisode episode : episodes.findByOpenTrue()) {
            if (episode.getConditionKey().startsWith(prefix) && !active.contains(episode.getConditionKey())) {
                episode.close();
            }
        }
    }
}
