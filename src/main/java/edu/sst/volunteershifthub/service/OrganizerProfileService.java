package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePageResponse;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileReplaceRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.exception.OrganizerProfileNotFoundException;
import edu.sst.volunteershifthub.exception.DuplicateOrganizerProfileEmailException;
import edu.sst.volunteershifthub.exception.InvalidRequestException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class OrganizerProfileService {

    private final OrganizerProfileRepository repository;
    private final OrganizerEmailUniqueness emailUniqueness;

    public OrganizerProfileService(OrganizerProfileRepository repository, OrganizerEmailUniqueness emailUniqueness) {
        this.repository = repository;
        this.emailUniqueness = emailUniqueness;
    }

    public OrganizerProfileResponse create(OrganizerProfileCreateRequest request) {
        checkEmail(request.email(), null);
        OrganizerProfile profile = new OrganizerProfile();
        profile.setOrganizationName(request.organizationName());
        profile.setEmail(request.email());
        profile.setMission(request.mission());
        profile.setCauses(copyCauses(request.causes()));
        return toResponse(saveProfile(profile));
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
        return toResponse(saveProfile(profile));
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
        return toResponse(saveProfile(profile));
    }

    @Transactional(readOnly = true)
    public OrganizerProfilePageResponse searchByTag(String tag, int page, int size) {
        if (tag == null || tag.isBlank()) {
            throw new InvalidRequestException("Tag must not be blank");
        }
        String trimmedTag = tag.strip();
        if (trimmedTag.length() > 40) {
            throw new InvalidRequestException("Tag must be at most 40 characters");
        }
        return OrganizerProfilePageResponse.from(
                PageQueries.fetch(page, size, p -> repository.findDistinctByTag(trimmedTag, p)).map(this::toResponse));
    }

    private OrganizerProfile requireProfile(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new OrganizerProfileNotFoundException("Organizer profile not found"));
    }

    private void checkEmail(String email, Long currentId) {
        repository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new DuplicateOrganizerProfileEmailException("Email already exists");
            }
        });
    }

    private OrganizerProfile saveProfile(OrganizerProfile profile) {
        try {
            return repository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            if (emailUniqueness.isDuplicateEmail(ex)) {
                throw new DuplicateOrganizerProfileEmailException("Email already exists", ex);
            }
            throw ex;
        }
    }

    private List<String> copyCauses(List<String> causes) {
        return causes == null ? new ArrayList<>() : new ArrayList<>(causes.stream().map(String::strip).toList());
    }

    private OrganizerProfileResponse toResponse(OrganizerProfile profile) {
        return new OrganizerProfileResponse(profile.getId(), profile.getOrganizationName(),
                profile.getEmail(), profile.getMission(), List.copyOf(profile.getCauses()));
    }
}
