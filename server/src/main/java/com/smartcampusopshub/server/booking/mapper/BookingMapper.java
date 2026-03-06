package com.smartcampusopshub.server.booking.mapper;

import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.booking.dto.BookingResponseDto;
import com.smartcampusopshub.server.booking.entity.Booking;
import com.smartcampusopshub.server.resource.mapper.BookableResourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BookingMapper {

    private final BookableResourceMapper resourceMapper;
    private final UserMapper userMapper;

    public BookingResponseDto toDto(Booking booking) {
        return BookingResponseDto.builder()
                .id(booking.getId())
                .resource(resourceMapper.toDto(booking.getResource()))
                .user(userMapper.toDto(booking.getUser()))
                .startTime(booking.getStartTime())
                .endTime(booking.getEndTime())
                .purpose(booking.getPurpose())
                .expectedAttendees(booking.getExpectedAttendees())
                .status(booking.getStatus().name())
                .rejectionReason(booking.getRejectionReason())
                .createdAt(booking.getCreatedAt())
                .updatedAt(booking.getUpdatedAt())
                .build();
    }
}
