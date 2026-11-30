package com.smartcampusopshub.server.ticket.dto;

import org.springframework.core.io.Resource;

public record DownloadedAttachment(Resource resource, String fileName, String contentType) {
}
