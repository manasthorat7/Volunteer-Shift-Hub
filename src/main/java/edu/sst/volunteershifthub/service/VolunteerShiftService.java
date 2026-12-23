package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.VolunteerShiftCreateRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftPatchRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftReplaceRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
    public List<VolunteerShiftResponse> findAll() {
        return shifts.findAll().stream().map(this::toResponse).toList();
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
    public List<VolunteerShiftResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag must not be blank");
        }
        String trimmedTag = tag.strip();
        if (trimmedTag.length() > 40) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag must be at most 40 characters");
        }
        return shifts.findDistinctByTag(trimmedTag).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<VolunteerShiftResponse> findByOwnerId(Long ownerId) {
        requireOwner(ownerId);
        return shifts.findByOwner_Id(ownerId).stream().map(this::toResponse).toList();
    }

    private VolunteerShift requireShift(Long id) {
        return shifts.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Volunteer shift not found"));
    }

    private OrganizerProfile requireOwner(Long id) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner ID must be positive");
        }
        return profiles.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Organizer profile not found"));
    }

    private List<String> copyTags(List<String> tags) {
        return tags == null ? new ArrayList<>() : new ArrayList<>(tags);
    }

    private VolunteerShiftResponse toResponse(VolunteerShift shift) {
        return new VolunteerShiftResponse(shift.getId(), shift.getTitle(), shift.getDescription(),
                List.copyOf(shift.getCauseTags()), shift.getOwner().getId());
    }
}
