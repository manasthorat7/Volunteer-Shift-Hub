package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.VolunteerShiftCreateRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftPageResponse;
import edu.sst.volunteershifthub.dto.VolunteerShiftPatchRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftReplaceRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import edu.sst.volunteershifthub.exception.OrganizerProfileNotFoundException;
import edu.sst.volunteershifthub.exception.VolunteerShiftNotFoundException;
import edu.sst.volunteershifthub.exception.InvalidRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class VolunteerShiftService {

    private final VolunteerShiftRepository shifts;
    private final OrganizerProfileRepository profiles;

    public VolunteerShiftService(VolunteerShiftRepository shifts, OrganizerProfileRepository profiles) {
        this.shifts = shifts;
        this.profiles = profiles;
    }

    public VolunteerShiftResponse create(VolunteerShiftCreateRequest request) {
        OrganizerProfile owner = requireOwner(request.ownerId());
        VolunteerShift shift = new VolunteerShift();
        shift.setTitle(request.title());
        shift.setDescription(request.description());
        shift.setCauseTags(copyTags(request.causeTags()));
        shift.setOwner(owner);
        return toResponse(shifts.save(shift));
    }

    @Transactional(readOnly = true)
    public VolunteerShiftPageResponse findAll(int page, int size) {
        return VolunteerShiftPageResponse.from(PageQueries.fetch(page, size, shifts::findAll).map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public VolunteerShiftResponse findById(Long id) {
        return toResponse(requireShift(id));
    }

    public VolunteerShiftResponse replace(Long id, VolunteerShiftReplaceRequest request) {
        VolunteerShift shift = requireShift(id);
        OrganizerProfile owner = requireOwner(request.ownerId());
        shift.setTitle(request.title());
        shift.setDescription(request.description());
        shift.setCauseTags(copyTags(request.causeTags()));
        shift.setOwner(owner);
        return toResponse(shifts.save(shift));
    }

    public VolunteerShiftResponse patch(Long id, VolunteerShiftPatchRequest request) {
        VolunteerShift shift = requireShift(id);
        if (request.hasOwnerId()) {
            shift.setOwner(requireOwner(request.getOwnerId()));
        }
        if (request.hasTitle()) {
            shift.setTitle(request.getTitle());
        }
        if (request.hasDescription()) {
            shift.setDescription(request.getDescription());
        }
        if (request.hasCauseTags()) {
            shift.setCauseTags(copyTags(request.getCauseTags()));
        }
        return toResponse(shifts.save(shift));
    }

    @Transactional(readOnly = true)
    public VolunteerShiftPageResponse searchByTag(String tag, int page, int size) {
        if (tag == null || tag.isBlank()) {
            throw new InvalidRequestException("Tag must not be blank");
        }
        String trimmedTag = tag.strip();
        if (trimmedTag.length() > 40) {
            throw new InvalidRequestException("Tag must be at most 40 characters");
        }
        return VolunteerShiftPageResponse.from(
                PageQueries.fetch(page, size, p -> shifts.findDistinctByTag(trimmedTag, p)).map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public VolunteerShiftPageResponse findByOwnerId(Long ownerId, int page, int size) {
        requireOwner(ownerId);
        return VolunteerShiftPageResponse.from(
                PageQueries.fetch(page, size, p -> shifts.findByOwner_Id(ownerId, p)).map(this::toResponse));
    }

    private VolunteerShift requireShift(Long id) {
        return shifts.findById(id).orElseThrow(() ->
                new VolunteerShiftNotFoundException("Volunteer shift not found"));
    }

    private OrganizerProfile requireOwner(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Owner ID must be positive");
        }
        return profiles.findById(id).orElseThrow(() ->
                new OrganizerProfileNotFoundException("Organizer profile not found"));
    }

    private List<String> copyTags(List<String> tags) {
        return tags == null ? new ArrayList<>() : new ArrayList<>(tags.stream().map(String::strip).toList());
    }

    private VolunteerShiftResponse toResponse(VolunteerShift shift) {
        return new VolunteerShiftResponse(shift.getId(), shift.getTitle(), shift.getDescription(),
                List.copyOf(shift.getCauseTags()), shift.getOwner().getId());
    }
}
