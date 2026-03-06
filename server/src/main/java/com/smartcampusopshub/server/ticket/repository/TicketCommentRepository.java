package com.smartcampusopshub.server.ticket.repository;

import com.smartcampusopshub.server.ticket.entity.TicketComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface TicketCommentRepository extends JpaRepository<TicketComment, UUID> {

    Page<TicketComment> findByTicketIdOrderByCreatedAtAsc(UUID ticketId, Pageable pageable);
}
