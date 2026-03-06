package com.smartcampusopshub.server.resource.entity;

import com.smartcampusopshub.server.common.entity.BaseEntity;
import com.smartcampusopshub.server.resource.enums.ResourceStatus;
import com.smartcampusopshub.server.resource.enums.ResourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "bookable_resources")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookableResource extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ResourceType type;

    @Column(nullable = false)
    private Integer capacity;

    @Column(nullable = false)
    private String location;

    @Column(name = "availability_windows")
    private String availabilityWindows; // e.g., "08:00-18:00"

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ResourceStatus status = ResourceStatus.ACTIVE;
}
