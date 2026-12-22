package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.controller.OrganizerProfileController;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OrganizerProfileModuleTest {
    private OrganizerProfileRepository repository;
    private MockMvc mvc;
    private OrganizerProfile profile;

    @BeforeEach
    void setUp() {
        repository = mock(OrganizerProfileRepository.class);
        profile = new OrganizerProfile();
        profile.setId(1L);
        profile.setOrganizationName("River Cleanup Collective");
        profile.setEmail("river-team@example.test");
        profile.setMission("Organizes riverside cleanups");
        profile.setCauses(new java.util.ArrayList<>(List.of("environment")));
        when(repository.findById(1L)).thenReturn(Optional.of(profile));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
        mvc = MockMvcBuilders.standaloneSetup(
                new OrganizerProfileController(new OrganizerProfileService(repository))).build();
    }

    @Test
    void createAndValidate() throws Exception {
        when(repository.save(any())).thenReturn(profile);
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(
                """
                {"organizationName":"River Cleanup Collective","email":"river-team@example.test",
                 "mission":"Organizes riverside cleanups","causes":["environment"]}
                """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(1));
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON)
                .content("{\"organizationName\":\" \",\"email\":\"invalid\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchPreservesOmittedFieldsAndClearsMission() throws Exception {
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"organizationName\":\"New name\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("river-team@example.test"))
                .andExpect(jsonPath("$.causes[0]").value("environment"));
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mission\":null}"))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertNull(profile.getMission());
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":null}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void replaceAllowsOwnEmailAndRejectsConflict() throws Exception {
        when(repository.findByEmailIgnoreCase("river-team@example.test")).thenReturn(Optional.of(profile));
        String body = "{\"organizationName\":\"River\",\"email\":\"river-team@example.test\"}";
        mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        OrganizerProfile other = new OrganizerProfile();
        other.setId(2L);
        when(repository.findByEmailIgnoreCase("river-team@example.test")).thenReturn(Optional.of(other));
        mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void patchNullsAndPreservedId() throws Exception {
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.mission").value("Organizes riverside cleanups"));
        for (String field : List.of("organizationName", "email", "causes")) {
            mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                    .content("{\""+ field +"\":null}"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mission\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        org.junit.jupiter.api.Assertions.assertNull(profile.getMission());
        mvc.perform(patch("/api/profiles/99").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isNotFound());
    }

    @Test
    void emailLookupIsUsedForUpdates() throws Exception {
        when(repository.findByEmailIgnoreCase("RIVER-TEAM@example.test")).thenReturn(Optional.of(profile));
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"RIVER-TEAM@example.test\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        OrganizerProfile other = new OrganizerProfile();
        other.setId(2L);
        when(repository.findByEmailIgnoreCase("OTHER@example.test")).thenReturn(Optional.of(other));
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"OTHER@example.test\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void searchDelegatesWholeTagAndRejectsBlank() throws Exception {
        mvc.perform(get("/api/profiles/search").param("tag", "viron"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        verify(repository).findDistinctByTag("viron");
        mvc.perform(get("/api/profiles/search").param("tag", " "))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/profiles/search")).andExpect(status().isBadRequest());
    }

    @Test
    void readsAndSearch() throws Exception {
        when(repository.findAll()).thenReturn(List.of(profile));
        when(repository.findDistinctByTag("EnViRoNmEnT")).thenReturn(List.of(profile));
        mvc.perform(get("/api/profiles")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(1));
        mvc.perform(get("/api/profiles/1")).andExpect(status().isOk());
        mvc.perform(get("/api/profiles/99")).andExpect(status().isNotFound());
        mvc.perform(get("/api/profiles/search").param("tag", "EnViRoNmEnT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(1));
        mvc.perform(get("/api/profiles/search").param("tag", "unknown"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }
    @Test
    void invalidCreateAndReplaceBodies() throws Exception {
        for (String body : List.of(
                "{}",
                "{\"organizationName\":\" \",\"email\":\"valid@example.test\"}",
                "{\"organizationName\":\"River\"}",
                "{\"organizationName\":\"River\",\"email\":\"invalid\"}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"causes\":[\" \"]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"causes\":[null]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"" + "x".repeat(1001) + "\"}")) {
            mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
            mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(repository, never()).save(any());
    }

    @Test
    void replaceAndPatchReturnUpdatedData() throws Exception {
        String body = "{\"organizationName\":\"Updated\",\"email\":\"river-team@example.test\",\"mission\":null,\"causes\":[\"water\"]}";
        when(repository.findByEmailIgnoreCase("river-team@example.test")).thenReturn(Optional.of(profile));
        mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.organizationName").value("Updated"))
                .andExpect(jsonPath("$.causes[0]").value("water"));
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mission\":\"New mission\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.mission").value("New mission"))
                .andExpect(jsonPath("$.causes[0]").value("water"));
    }

    @Test
    void patchRejectsBlankNamesInvalidEmailAndTags() throws Exception {
        for (String body : List.of("{\"organizationName\":\"\\u2003\"}", "{\"email\":\"\"}", "{\"email\":\"invalid\"}", "{\"causes\":[\"\"]}")) {
            mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(repository, never()).save(any());
    }

    @Test
    void missingProfilesAndConflictingPatch() throws Exception {
        mvc.perform(put("/api/profiles/99").contentType(MediaType.APPLICATION_JSON)
                .content("{\"organizationName\":\"River\",\"email\":\"river@example.test\"}"))
                .andExpect(status().isNotFound());
        OrganizerProfile other = new OrganizerProfile();
        other.setId(2L);
        when(repository.findByEmailIgnoreCase("OTHER@example.test")).thenReturn(Optional.of(other));
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"OTHER@example.test\"}"))
                .andExpect(status().isConflict());
        verify(repository, never()).save(any());
    }

    @Test
    void invalidPatchDoesNotApplyOrSaveOtherFields() throws Exception {
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content("""
                {"organizationName":"Changed","email":"invalid","mission":"Changed mission"}
                """)).andExpect(status().isBadRequest());

        org.junit.jupiter.api.Assertions.assertEquals("River Cleanup Collective", profile.getOrganizationName());
        org.junit.jupiter.api.Assertions.assertEquals("river-team@example.test", profile.getEmail());
        org.junit.jupiter.api.Assertions.assertEquals("Organizes riverside cleanups", profile.getMission());
        verify(repository, never()).save(any());
    }
}
