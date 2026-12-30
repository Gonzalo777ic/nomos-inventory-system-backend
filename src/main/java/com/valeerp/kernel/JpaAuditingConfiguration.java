package com.valeerp.kernel;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.Clock;
import java.util.Optional;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "actorAuditor", dateTimeProviderRef = "auditClock")
public class JpaAuditingConfiguration {

    @Bean
    public AuditorAware<String> actorAuditor() {
        return () -> Optional.of(Actors.current());
    }

    @Bean
    public DateTimeProvider auditClock(Clock clock) {
        return () -> Optional.of(clock.instant());
    }
}
