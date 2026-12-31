package edu.sst.volunteershifthub.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record VolunteerShiftPageResponse(
        List<VolunteerShiftResponse> content, int page, int size,
        long totalElements, int totalPages, boolean first, boolean last
) {
    public static VolunteerShiftPageResponse from(Page<VolunteerShiftResponse> result) {
        boolean empty = result.getTotalElements() == 0;
        return new VolunteerShiftPageResponse(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), empty || result.isFirst(), empty || result.isLast());
    }
}
