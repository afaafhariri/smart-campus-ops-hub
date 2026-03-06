package com.smartcampusopshub.server.resource.repository;

import com.smartcampusopshub.server.resource.entity.BookableResource;
import com.smartcampusopshub.server.resource.enums.ResourceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface BookableResourceRepository extends JpaRepository<BookableResource, UUID> {

    @Query("SELECT r FROM BookableResource r WHERE " +
            "(:type IS NULL OR r.type = :type) AND " +
            "(:minCapacity IS NULL OR r.capacity >= :minCapacity) AND " +
            "(:location IS NULL OR LOWER(r.location) LIKE LOWER(CONCAT('%', :location, '%')))")
    Page<BookableResource> findWithFilters(
            @Param("type") ResourceType type,
            @Param("minCapacity") Integer minCapacity,
            @Param("location") String location,
            Pageable pageable);
}
