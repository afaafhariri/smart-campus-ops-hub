package com.smartcampusopshub.server.booking.repository;

import com.smartcampusopshub.server.booking.entity.Booking;
import com.smartcampusopshub.server.booking.enums.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface BookingRepository extends JpaRepository<Booking, UUID> {

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.resource.id = :resourceId " +
            "AND b.status IN (com.smartcampusopshub.server.booking.enums.BookingStatus.PENDING, " +
            "com.smartcampusopshub.server.booking.enums.BookingStatus.APPROVED) " +
            "AND b.startTime < :endTime AND b.endTime > :startTime")
    boolean existsConflictingBooking(@Param("resourceId") UUID resourceId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.resource.id = :resourceId " +
            "AND b.id <> :excludeBookingId " +
            "AND b.status = com.smartcampusopshub.server.booking.enums.BookingStatus.APPROVED " +
            "AND b.startTime < :endTime AND b.endTime > :startTime")
    boolean existsApprovedConflictingBookingExcluding(@Param("resourceId") UUID resourceId,
            @Param("excludeBookingId") UUID excludeBookingId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    boolean existsByResourceId(UUID resourceId);

    @Query("SELECT b FROM Booking b WHERE " +
            "(:userId IS NULL OR b.user.id = :userId) AND " +
            "(:status IS NULL OR b.status = :status) AND " +
            "(:resourceId IS NULL OR b.resource.id = :resourceId)")
    Page<Booking> findWithFilters(@Param("userId") UUID userId,
            @Param("status") BookingStatus status,
            @Param("resourceId") UUID resourceId,
            Pageable pageable);
}
