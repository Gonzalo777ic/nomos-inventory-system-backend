package com.valeerp.inventory.reservation;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DocumentReservationRepository extends JpaRepository<DocumentReservation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from DocumentReservation r where r.referenceService = :service and r.referenceId = :referenceId")
    Optional<DocumentReservation> findForUpdate(@Param("service") String service,
                                                @Param("referenceId") Long referenceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from DocumentReservation r where r.id = :id")
    Optional<DocumentReservation> lockById(@Param("id") Long id);

    @Query("""
            select r from DocumentReservation r
            where r.status = com.valeerp.inventory.reservation.DocumentReservationStatus.HELD
              and r.expiresAt <= :now
            order by r.expiresAt
            """)
    List<DocumentReservation> findExpired(@Param("now") Instant now, Pageable page);
}
