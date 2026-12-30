package com.valeerp.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationEpisodeRepository extends JpaRepository<NotificationEpisode, Long> {

    Optional<NotificationEpisode> findByConditionKey(String conditionKey);

    List<NotificationEpisode> findByOpenTrue();
}
