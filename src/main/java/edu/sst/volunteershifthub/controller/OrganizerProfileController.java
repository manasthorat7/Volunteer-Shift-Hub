package edu.sst.volunteershifthub.controller;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileReplaceRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.dto.TrimmedSize;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/profiles")
public class OrganizerProfileController {

    private final OrganizerProfileService service;

    public OrganizerProfileController(OrganizerProfileService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<OrganizerProfileResponse> create(@Valid @RequestBody OrganizerProfileCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public List<OrganizerProfileResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public OrganizerProfileResponse findById(@PathVariable @Positive Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public OrganizerProfileResponse replace(@PathVariable @Positive Long id,
            @Valid @RequestBody OrganizerProfileReplaceRequest request) {
        return service.replace(id, request);
    }

    @PatchMapping("/{id}")
    public OrganizerProfileResponse patch(@PathVariable @Positive Long id,
            @Valid @RequestBody OrganizerProfilePatchRequest request) {
        return service.patch(id, request);
    }

    @GetMapping("/search")
    public List<OrganizerProfileResponse> searchByTag(
            @RequestParam @NotBlank @TrimmedSize(min = 1, max = 40) String tag) {
        return service.searchByTag(tag);
    }
}
