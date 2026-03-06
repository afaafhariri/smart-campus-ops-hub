package com.smartcampusopshub.server.ticket.repository;

import com.smartcampusopshub.server.ticket.entity.Ticket;
import com.smartcampusopshub.server.ticket.enums.TicketCategory;
import com.smartcampusopshub.server.ticket.enums.TicketPriority;
import com.smartcampusopshub.server.ticket.enums.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    Page<Ticket> findByReporterId(UUID reporterId, Pageable pageable);

    Page<Ticket> findByAssigneeId(UUID assigneeId, Pageable pageable);

    Page<Ticket> findByStatus(TicketStatus status, Pageable pageable);

    @Query("SELECT t FROM Ticket t WHERE " +
            "(:status IS NULL OR t.status = :status) AND " +
            "(:priority IS NULL OR t.priority = :priority) AND " +
            "(:category IS NULL OR t.category = :category) AND " +
            "(:reporterId IS NULL OR t.reporter.id = :reporterId) AND " +
            "(:assigneeId IS NULL OR t.assignee.id = :assigneeId)")
    Page<Ticket> findWithFilters(
            @Param("status") TicketStatus status,
            @Param("priority") TicketPriority priority,
            @Param("category") TicketCategory category,
            @Param("reporterId") UUID reporterId,
            @Param("assigneeId") UUID assigneeId,
            Pageable pageable);
}
