package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.controller.OrganizerProfileController;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import edu.sst.volunteershifthub.service.OrganizerEmailUniqueness;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        profile.setCauses(new ArrayList<>(List.of("environment")));
        when(repository.findById(1L)).thenReturn(Optional.of(profile));
        when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(repository.findDistinctByTag(anyString(), any(Pageable.class)))
                .thenAnswer(call -> Page.empty(call.getArgument(1)));
        mvc = MockMvcBuilders.standaloneSetup(
                new OrganizerProfileController(new OrganizerProfileService(repository, mock(OrganizerEmailUniqueness.class)))).build();
    }

    @Test
    void createAndValidate() throws Exception {
        when(repository.saveAndFlush(any())).thenReturn(profile);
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
    void createAndReplaceAcceptTrimmedBoundaries() throws Exception {
        String maxName = "  " + "a".repeat(100) + "  ";
        String maxMission = "  " + "m".repeat(1000) + "  ";
        String maxTag = "  " + "t".repeat(40) + "  ";
        String body = """
                {"organizationName":"%s","email":"boundary@example.test","mission":"%s","causes":["%s"]}
                """.formatted(maxName, maxMission, maxTag);
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));

        String tenTags = IntStream.range(0, 10)
                .mapToObj(i -> "\"tag" + i + "\"")
                .collect(Collectors.joining(","));
        String emptyAndTenBody = """
                {"organizationName":"ab","email":"min@example.test","mission":"12345","causes":[%s]}
                """.formatted(tenTags);
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(emptyAndTenBody))
                .andExpect(status().isCreated());
        String emptyTagsBody = """
                {"organizationName":"ab","email":"empty@example.test","mission":"12345","causes":[]}
                """;
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(emptyTagsBody))
                .andExpect(status().isCreated());

        // Exact 254-character valid email accepted (local part 64 + '@' + domain 189)
        String exact254Email = "a".repeat(64) + "@" + ("b".repeat(61) + ".").repeat(3) + "org";
        assertEquals(254, exact254Email.length());
        String exactEmailBody = """
                {"organizationName":"ab","email":"%s","mission":"12345","causes":["a"]}
                """.formatted(exact254Email);
        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(exactEmailBody))
                .andExpect(status().isCreated());
    }

    @Test
    void patchPreservesOmittedFieldsRejectsExplicitNullAndClearsTags() throws Exception {
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"organizationName\":\"New name\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("river-team@example.test"))
                .andExpect(jsonPath("$.mission").value("Organizes riverside cleanups"))
                .andExpect(jsonPath("$.causes[0]").value("environment"));

        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"causes\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.causes").isEmpty());
        assertEquals(List.of(), profile.getCauses());

        for (String field : List.of("organizationName", "email", "mission", "causes")) {
            mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"" + field + "\":null}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void replaceAllowsOwnEmailAndRejectsConflict() throws Exception {
        when(repository.findByEmailIgnoreCase("river-team@example.test")).thenReturn(Optional.of(profile));
        String body = """
                {"organizationName":"River","email":"river-team@example.test",
                 "mission":"Protecting local waterways","causes":["environment"]}
                """;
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
    void patchEmptyObjectIsNoOpAndPreservesId() throws Exception {
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.organizationName").value("River Cleanup Collective"))
                .andExpect(jsonPath("$.mission").value("Organizes riverside cleanups"));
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
    void searchDelegatesTrimmedTagAndRejectsInvalid() throws Exception {
        mvc.perform(get("/api/profiles/search").param("tag", "  viron  "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
        verify(repository).findDistinctByTag(eq("viron"), any(Pageable.class));
        mvc.perform(get("/api/profiles/search").param("tag", " "))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/profiles/search").param("tag", "t".repeat(41)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/profiles/search")).andExpect(status().isBadRequest());
    }

    @Test
    void readsAndSearch() throws Exception {
        when(repository.findAll(any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(profile), call.getArgument(0), 1));
        when(repository.findDistinctByTag(eq("EnViRoNmEnT"), any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(profile), call.getArgument(1), 1));
        mvc.perform(get("/api/profiles")).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(1));
        mvc.perform(get("/api/profiles/1")).andExpect(status().isOk());
        mvc.perform(get("/api/profiles/99")).andExpect(status().isNotFound());
        mvc.perform(get("/api/profiles/search").param("tag", "EnViRoNmEnT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(1));
        mvc.perform(get("/api/profiles/search").param("tag", "unknown"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void invalidPathIdsRejected() throws Exception {
        for (String id : List.of("0", "-1", "abc")) {
            mvc.perform(get("/api/profiles/" + id)).andExpect(status().isBadRequest());
            mvc.perform(put("/api/profiles/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                    {"organizationName":"River","email":"river@example.test",
                     "mission":"Valid mission","causes":["env"]}
                    """)).andExpect(status().isBadRequest());
            mvc.perform(patch("/api/profiles/" + id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void invalidCreateAndReplaceBodies() throws Exception {
        String over254Email = "a".repeat(64) + "@" + ("b".repeat(61) + ".").repeat(3) + "orgs";
        assertEquals(255, over254Email.length());
        String elevenTags = IntStream.range(0, 11)
                .mapToObj(i -> "\"tag" + i + "\"")
                .collect(Collectors.joining(","));

        mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest());

        for (String body : List.of(
                "{}",
                "{\"organizationName\":\" \",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[]}",
                "{\"organizationName\":\"  a  \",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[]}",
                "{\"organizationName\":\"\\u2003a\\u2003\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[]}",
                "{\"organizationName\":\"" + "a".repeat(101) + "\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[]}",
                "{\"organizationName\":\"River\",\"mission\":\"Valid mission\",\"causes\":[]}",
                "{\"organizationName\":\"River\",\"email\":\"invalid\",\"mission\":\"Valid mission\",\"causes\":[]}",
                "{\"organizationName\":\"River\",\"email\":\"" + over254Email + "\",\"mission\":\"Valid mission\",\"causes\":[]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"causes\":[]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"  1234  \",\"causes\":[]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"" + "x".repeat(1001) + "\",\"causes\":[]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\"}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":null}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[\" \"]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[null]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[\"" + "t".repeat(41) + "\"]}",
                "{\"organizationName\":\"River\",\"email\":\"valid@example.test\",\"mission\":\"Valid mission\",\"causes\":[" + elevenTags + "]}")) {
            mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
            mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void replaceAndPatchReturnUpdatedData() throws Exception {
        String body = """
                {"organizationName":"Updated","email":"river-team@example.test",
                 "mission":"Updated mission text","causes":["water"]}
                """;
        when(repository.findByEmailIgnoreCase("river-team@example.test")).thenReturn(Optional.of(profile));
        mvc.perform(put("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.organizationName").value("Updated"))
                .andExpect(jsonPath("$.mission").value("Updated mission text"))
                .andExpect(jsonPath("$.causes[0]").value("water"));
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mission\":\"New mission\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.mission").value("New mission"))
                .andExpect(jsonPath("$.causes[0]").value("water"));
    }

    @Test
    void patchRejectsBlankTooShortTooLongAndInvalidFields() throws Exception {
        String longEmail = "a".repeat(245) + "@example.test";
        String elevenTags = IntStream.range(0, 11)
                .mapToObj(i -> "\"tag" + i + "\"")
                .collect(Collectors.joining(","));

        for (String body : List.of(
                "{\"organizationName\":\"\\u2003\"}",
                "{\"organizationName\":\"  a  \"}",
                "{\"organizationName\":\"" + "a".repeat(101) + "\"}",
                "{\"email\":\"\"}",
                "{\"email\":\"invalid\"}",
                "{\"email\":\"" + longEmail + "\"}",
                "{\"mission\":\"  abcd  \"}",
                "{\"mission\":\"" + "m".repeat(1001) + "\"}",
                "{\"causes\":[\"\"]}",
                "{\"causes\":[\"" + "t".repeat(41) + "\"]}",
                "{\"causes\":[" + elevenTags + "]}")) {
            mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void missingProfilesAndConflictingPatch() throws Exception {
        mvc.perform(put("/api/profiles/99").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"organizationName":"River","email":"river@example.test",
                         "mission":"Valid mission text","causes":["env"]}
                        """))
                .andExpect(status().isNotFound());
        OrganizerProfile other = new OrganizerProfile();
        other.setId(2L);
        when(repository.findByEmailIgnoreCase("OTHER@example.test")).thenReturn(Optional.of(other));
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"OTHER@example.test\"}"))
                .andExpect(status().isConflict());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void invalidPatchDoesNotApplyOrSaveOtherFields() throws Exception {
        mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content("""
                {"organizationName":"Changed","email":"invalid","mission":"Changed mission"}
                """)).andExpect(status().isBadRequest());

        assertEquals("River Cleanup Collective", profile.getOrganizationName());
        assertEquals("river-team@example.test", profile.getEmail());
        assertEquals("Organizes riverside cleanups", profile.getMission());
        verify(repository, never()).saveAndFlush(any());
    }
}
