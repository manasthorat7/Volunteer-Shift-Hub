package edu.sst.volunteershifthub.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record OrganizerProfilePageResponse(
        List<OrganizerProfileResponse> content, int page, int size,
        long totalElements, int totalPages, boolean first, boolean last
) {
    public static OrganizerProfilePageResponse from(Page<OrganizerProfileResponse> result) {
        boolean empty = result.getTotalElements() == 0;
        return new OrganizerProfilePageResponse(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), empty || result.isFirst(), empty || result.isLast());
    }
}
