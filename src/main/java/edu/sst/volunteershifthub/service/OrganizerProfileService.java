package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePageResponse;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileReplaceRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class OrganizerProfileService {

    private final OrganizerProfileRepository repository;

    public OrganizerProfileService(OrganizerProfileRepository repository) {
        this.repository = repository;
    }

    public OrganizerProfileResponse create(OrganizerProfileCreateRequest request) {
        checkEmail(request.email(), null);
        OrganizerProfile profile = new OrganizerProfile();
        profile.setOrganizationName(request.organizationName());
        profile.setEmail(request.email());
        profile.setMission(request.mission());
        profile.setCauses(copyCauses(request.causes()));
        return toResponse(repository.save(profile));
    }

    @Transactional(readOnly = true)
    public OrganizerProfilePageResponse findAll(int page, int size) {
        return OrganizerProfilePageResponse.from(
                PageQueries.fetch(page, size, repository::findAll).map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public OrganizerProfileResponse findById(Long id) {
        return toResponse(requireProfile(id));
    }

    public OrganizerProfileResponse replace(Long id, OrganizerProfileReplaceRequest request) {
        OrganizerProfile profile = requireProfile(id);
        checkEmail(request.email(), id);
        profile.setOrganizationName(request.organizationName());
        profile.setEmail(request.email());
        profile.setMission(request.mission());
        profile.setCauses(copyCauses(request.causes()));
        return toResponse(repository.save(profile));
    }

    public OrganizerProfileResponse patch(Long id, OrganizerProfilePatchRequest request) {
        OrganizerProfile profile = requireProfile(id);
        if (request.hasEmail()) {
            checkEmail(request.getEmail(), id);
            profile.setEmail(request.getEmail());
        }
        if (request.hasOrganizationName()) {
            profile.setOrganizationName(request.getOrganizationName());
        }
        if (request.hasMission()) {
            profile.setMission(request.getMission());
        }
        if (request.hasCauses()) {
            profile.setCauses(copyCauses(request.getCauses()));
        }
        return toResponse(repository.save(profile));
    }

    @Transactional(readOnly = true)
    public OrganizerProfilePageResponse searchByTag(String tag, int page, int size) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag must not be blank");
        }
        String trimmedTag = tag.strip();
        if (trimmedTag.length() > 40) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag must be at most 40 characters");
        }
        return OrganizerProfilePageResponse.from(
                PageQueries.fetch(page, size, p -> repository.findDistinctByTag(trimmedTag, p)).map(this::toResponse));
    }

    private OrganizerProfile requireProfile(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Organizer profile not found"));
    }

    private void checkEmail(String email, Long currentId) {
        repository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
            }
        });
    }

    private List<String> copyCauses(List<String> causes) {
        return causes == null ? new ArrayList<>() : new ArrayList<>(causes);
    }

    private OrganizerProfileResponse toResponse(OrganizerProfile profile) {
        return new OrganizerProfileResponse(profile.getId(), profile.getOrganizationName(),
                profile.getEmail(), profile.getMission(), List.copyOf(profile.getCauses()));
    }
}
