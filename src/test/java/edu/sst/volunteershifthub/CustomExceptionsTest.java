package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.controller.OrganizerProfileController;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.exception.DuplicateOrganizerProfileEmailException;
import edu.sst.volunteershifthub.exception.InvalidRequestException;
import edu.sst.volunteershifthub.exception.OrganizerProfileNotFoundException;
import edu.sst.volunteershifthub.exception.VolunteerShiftNotFoundException;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import edu.sst.volunteershifthub.service.OrganizerEmailUniqueness;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import edu.sst.volunteershifthub.service.VolunteerShiftService;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomExceptionsTest {
    private OrganizerProfileRepository profiles;
    private VolunteerShiftRepository shifts;
    private OrganizerProfileService profileService;
    private VolunteerShiftService shiftService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        profiles = mock(OrganizerProfileRepository.class);
        shifts = mock(VolunteerShiftRepository.class);
        profileService = new OrganizerProfileService(profiles, new OrganizerEmailUniqueness(mock(JdbcTemplate.class)));
        shiftService = new VolunteerShiftService(shifts, profiles);
        mvc = MockMvcBuilders.standaloneSetup(new OrganizerProfileController(profileService)).build();
    }

    private DataIntegrityViolationException violation(String constraint, String state) {
        return new DataIntegrityViolationException("Constraint violation",
                new ConstraintViolationException("Constraint violation", new SQLException("Failure", state), constraint));
    }

    @Test
    void serviceExceptionsHaveMeaningfulMessages() {
        assertTrue(assertThrows(OrganizerProfileNotFoundException.class,
                () -> profileService.findById(12L)).getMessage().contains("Organizer"));
        assertTrue(assertThrows(VolunteerShiftNotFoundException.class,
                () -> shiftService.findById(12L)).getMessage().contains("shift"));
        assertThrows(OrganizerProfileNotFoundException.class, () -> shiftService.findByOwnerId(12L, 0, 10));
        assertThrows(InvalidRequestException.class, () -> shiftService.findByOwnerId(null, 0, 10));
        assertThrows(InvalidRequestException.class, () -> shiftService.findByOwnerId(0L, 0, 10));
        assertThrows(InvalidRequestException.class, () -> profileService.searchByTag(" ", 0, 10));
        assertThrows(InvalidRequestException.class, () -> shiftService.searchByTag("x".repeat(41), 0, 10));
        assertThrows(InvalidRequestException.class, () -> profileService.findAll(-1, 10));
        assertThrows(InvalidRequestException.class, () -> profileService.searchByTag("tag", 0, 0));
        assertThrows(InvalidRequestException.class, () -> shiftService.findAll(0, 101));
        assertThrows(InvalidRequestException.class, () -> shiftService.searchByTag("tag", -1, 10));
    }

    @Test
    void databaseEmailConflictReturns409ButOtherConstraintsPropagate() throws Exception {
        String body = """
                {"organizationName":"River","email":"river@example.test","mission":"Valid mission","causes":[]}
                """;
        when(profiles.saveAndFlush(any())).thenThrow(violation("ux_organizer_profiles_email_lower", "23505"));
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        DataIntegrityViolationException unrelated = violation("other_unique_index", "23505");
        doThrow(unrelated).when(profiles).saveAndFlush(any());
        assertSame(unrelated, assertThrows(DataIntegrityViolationException.class, () ->
                profileService.create(new edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest(
                        "River", "river@example.test", "Valid mission", new ArrayList<>()))));
    }

    @Test
    void databaseConflictDuringReplaceAndPatchIsTranslated() throws Exception {
        OrganizerProfile profile = new OrganizerProfile();
        profile.setId(1L);
        profile.setCauses(new ArrayList<>());
        when(profiles.findById(1L)).thenReturn(Optional.of(profile));
        when(profiles.saveAndFlush(any())).thenThrow(violation("ux_organizer_profiles_email_lower", "23505"));
        mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content("""
                {"organizationName":"River","email":"other@example.test","mission":"Valid mission","causes":[]}
                """)).andExpect(status().isConflict());
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"other@example.test\"}")).andExpect(status().isConflict());
    }

    @Test
    void duplicatePrecheckUsesTypedException() {
        OrganizerProfile other = new OrganizerProfile();
        other.setId(2L);
        when(profiles.findByEmailIgnoreCase("OTHER@example.test")).thenReturn(Optional.of(other));
        var failure = assertThrows(DuplicateOrganizerProfileEmailException.class, () ->
                profileService.create(new edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest(
                        "River", "OTHER@example.test", "Valid mission", new ArrayList<>())));
        assertTrue(failure.getMessage().contains("Email"));
        verify(profiles, never()).saveAndFlush(any());
    }
}
