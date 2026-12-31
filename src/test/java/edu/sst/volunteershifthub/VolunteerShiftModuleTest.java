package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.controller.VolunteerShiftController;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import edu.sst.volunteershifthub.service.VolunteerShiftService;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class VolunteerShiftModuleTest {
    private VolunteerShiftRepository shifts;
    private OrganizerProfileRepository profiles;
    private VolunteerShift shift;
    private OrganizerProfile owner;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        shifts = mock(VolunteerShiftRepository.class);
        profiles = mock(OrganizerProfileRepository.class);
        owner = new OrganizerProfile();
        owner.setId(7L);
        shift = new VolunteerShift();
        shift.setId(3L);
        shift.setTitle("Riverside Sorting Shift");
        shift.setDescription("Saturday 09:00 at the east entrance");
        shift.setCauseTags(new ArrayList<>(List.of("cleanup")));
        shift.setOwner(owner);
        when(profiles.findById(7L)).thenReturn(Optional.of(owner));
        when(shifts.findById(3L)).thenReturn(Optional.of(shift));
        when(shifts.save(any())).thenAnswer(call -> {
            VolunteerShift saved = call.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(3L);
            }
            return saved;
        });
        when(shifts.findDistinctByTag(anyString(), any(Pageable.class)))
                .thenAnswer(call -> Page.empty(call.getArgument(1)));
        when(shifts.findByOwner_Id(anyLong(), any(Pageable.class)))
                .thenAnswer(call -> Page.empty(call.getArgument(1)));
        mvc = MockMvcBuilders.standaloneSetup(
                new VolunteerShiftController(new VolunteerShiftService(shifts, profiles))).build();
    }

    @Test
    void createRequiresExistingOwner() throws Exception {
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Riverside Sorting Shift","description":"Saturday 09:00 at the east entrance",
                 "causeTags":["cleanup"],"ownerId":7}
                """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.ownerId").value(7));
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Shift","description":"Meeting","causeTags":[],"ownerId":99}
                """)).andExpect(status().isNotFound());
        verify(shifts, times(1)).save(any());
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"","description":"Meeting","ownerId":7}
                """)).andExpect(status().isBadRequest());
    }

    @Test
    void createAndReplaceAcceptTrimmedBoundaries() throws Exception {
        String maxTitle = "  " + "a".repeat(100) + "  ";
        String maxDescription = "  " + "d".repeat(1000) + "  ";
        String maxTag = "  " + "t".repeat(40) + "  ";
        String body = """
                {"title":"%s","description":"%s","causeTags":["%s"],"ownerId":7}
                """.formatted(maxTitle, maxDescription, maxTag);
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(3));

        String tenTags = IntStream.range(0, 10)
                .mapToObj(i -> "\"tag" + i + "\"")
                .collect(Collectors.joining(","));
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"ab","description":"12345","causeTags":[%s],"ownerId":7}
                """.formatted(tenTags)))
                .andExpect(status().isCreated());
    }

    @Test
    void listAndRetrieve() throws Exception {
        when(shifts.findAll(any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(shift), call.getArgument(0), 1));
        mvc.perform(get("/api/listings")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(3));
        mvc.perform(get("/api/listings/3")).andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(7));
        mvc.perform(get("/api/listings/99")).andExpect(status().isNotFound());
    }

    @Test
    void replaceChecksOwnerAndPreservesId() throws Exception {
        OrganizerProfile newOwner = new OrganizerProfile();
        newOwner.setId(8L);
        when(profiles.findById(8L)).thenReturn(Optional.of(newOwner));
        mvc.perform(put("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"New shift","description":"New meeting","causeTags":[],"ownerId":8}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.ownerId").value(8)).andExpect(jsonPath("$.title").value("New shift"));
        mvc.perform(put("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Shift","description":"Meeting","causeTags":[],"ownerId":99}
                """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/listings/99").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Shift","description":"Meeting","causeTags":[],"ownerId":7}
                """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Shift"}
                """)).andExpect(status().isBadRequest());
    }

    @Test
    void patchPreservesOmittedFieldsClearsTagsAndChecksOwner() throws Exception {
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"New title"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.ownerId").value(7))
                .andExpect(jsonPath("$.description").value("Saturday 09:00 at the east entrance"))
                .andExpect(jsonPath("$.causeTags[0]").value("cleanup"));
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"causeTags":[]}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.causeTags").isEmpty());
        assertEquals(List.of(), shift.getCauseTags());
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Not applied","ownerId":99}
                """)).andExpect(status().isNotFound());
        assertEquals("New title", shift.getTitle());
        OrganizerProfile newOwner = new OrganizerProfile();
        newOwner.setId(8L);
        when(profiles.findById(8L)).thenReturn(Optional.of(newOwner));
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"ownerId":8}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.ownerId").value(8));
        mvc.perform(patch("/api/listings/99").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchEmptyObjectIsNoOp() throws Exception {
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.title").value("Riverside Sorting Shift"))
                .andExpect(jsonPath("$.description").value("Saturday 09:00 at the east entrance"))
                .andExpect(jsonPath("$.ownerId").value(7));
    }

    @Test
    void createAndReplaceRejectNullCauseTags() throws Exception {
        String body = """
                {"title":"Shift","description":"Meeting","causeTags":null,"ownerId":7}
                """;
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(shifts, never()).save(any());
    }

    @Test
    void patchRejectsExplicitNulls() throws Exception {
        Long originalId = shift.getId();
        String originalTitle = shift.getTitle();
        String originalDescription = shift.getDescription();
        List<String> originalTags = List.copyOf(shift.getCauseTags());
        OrganizerProfile originalOwner = shift.getOwner();

        for (String field : List.of("title", "description", "causeTags", "ownerId")) {
            mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"" + field + "\":null}")).andExpect(status().isBadRequest());
            assertEquals(originalId, shift.getId());
            assertEquals(originalTitle, shift.getTitle());
            assertEquals(originalDescription, shift.getDescription());
            assertEquals(originalTags, shift.getCauseTags());
            assertSame(originalOwner, shift.getOwner());
        }
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ownerId\":0}")).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ownerId\":-2}")).andExpect(status().isBadRequest());
        verify(shifts, never()).save(any());
    }

    @Test
    void searchUsesTrimmedWholeTagAndRejectsInvalid() throws Exception {
        when(shifts.findDistinctByTag(eq("ClEaNuP"), any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(shift), call.getArgument(1), 1));
        mvc.perform(get("/api/listings/search").param("tag", "  ClEaNuP  "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(3));
        mvc.perform(get("/api/listings/search").param("tag", "clean"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
        verify(shifts).findDistinctByTag(eq("clean"), any(Pageable.class));
        mvc.perform(get("/api/listings/search").param("tag", " "))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/listings/search").param("tag", "t".repeat(41)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/listings/search"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ownerLookupDistinguishesEmptyAndUnknown() throws Exception {
        when(shifts.findByOwner_Id(eq(7L), any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(shift), call.getArgument(1), 1));
        when(profiles.findById(8L)).thenReturn(Optional.of(new OrganizerProfile()));
        mvc.perform(get("/api/listings/by-owner/7")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(3));
        mvc.perform(get("/api/listings/by-owner/8")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/listings/by-owner/99")).andExpect(status().isNotFound());
        verify(shifts, never()).findByOwner_Id(eq(99L), any(Pageable.class));
    }

    @Test
    void invalidPathIdsRejected() throws Exception {
        for (String id : List.of("0", "-1", "abc")) {
            mvc.perform(get("/api/listings/" + id)).andExpect(status().isBadRequest());
            mvc.perform(put("/api/listings/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                    {"title":"Shift","description":"Meeting","causeTags":[],"ownerId":7}
                    """)).andExpect(status().isBadRequest());
            mvc.perform(patch("/api/listings/" + id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
            mvc.perform(get("/api/listings/by-owner/" + id)).andExpect(status().isBadRequest());
        }
        verify(shifts, never()).save(any());
    }

    @Test
    void invalidCreateAndReplaceBodies() throws Exception {
        String elevenTags = IntStream.range(0, 11)
                .mapToObj(i -> "\"tag" + i + "\"")
                .collect(Collectors.joining(","));

        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest());

        for (String body : List.of(
                "{}",
                "{\"title\":\" \",\"description\":\"Meeting\",\"causeTags\":[],\"ownerId\":7}",
                "{\"title\":\"  a  \",\"description\":\"Meeting\",\"causeTags\":[],\"ownerId\":7}",
                "{\"title\":\"\\u2003a\\u2003\",\"description\":\"Meeting\",\"causeTags\":[],\"ownerId\":7}",
                "{\"title\":\"" + "a".repeat(101) + "\",\"description\":\"Meeting\",\"causeTags\":[],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"causeTags\":[],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"description\":\"  1234  \",\"causeTags\":[],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"description\":\"" + "d".repeat(1001) + "\",\"causeTags\":[],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"causeTags\":[\" \"],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"causeTags\":[null],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"causeTags\":[\"" + "t".repeat(41) + "\"],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"causeTags\":[" + elevenTags + "],\"ownerId\":7}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"causeTags\":[],\"ownerId\":0}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"causeTags\":[],\"ownerId\":-3}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"causeTags\":[],\"ownerId\":\"abc\"}",
                "{\"title\":\"Shift\",\"description\":\"Meeting\",\"ownerId\":7}")) {
            mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
            mvc.perform(put("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(shifts, never()).save(any());
    }

    @Test
    void patchRejectsBlankTooShortTooLongAndInvalidTags() throws Exception {
        String elevenTags = IntStream.range(0, 11)
                .mapToObj(i -> "\"tag" + i + "\"")
                .collect(Collectors.joining(","));

        for (String body : List.of(
                "{\"title\":\"\\u2003\"}",
                "{\"title\":\"  a  \"}",
                "{\"title\":\"" + "a".repeat(101) + "\"}",
                "{\"description\":\"\"}",
                "{\"description\":\"  abcd  \"}",
                "{\"description\":\"" + "d".repeat(1001) + "\"}",
                "{\"causeTags\":[\" \"]}",
                "{\"causeTags\":[\"" + "t".repeat(41) + "\"]}",
                "{\"causeTags\":[" + elevenTags + "]}")) {
            mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(shifts, never()).save(any());
    }

    @Test
    void failedPatchDoesNotApplyOrSaveOtherFields() throws Exception {
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Changed","description":"","causeTags":["new"]}
                """)).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/listings/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Changed","ownerId":99}
                """)).andExpect(status().isNotFound());

        assertEquals(3L, shift.getId());
        assertEquals("Riverside Sorting Shift", shift.getTitle());
        assertEquals("Saturday 09:00 at the east entrance", shift.getDescription());
        assertEquals(List.of("cleanup"), shift.getCauseTags());
        assertSame(owner, shift.getOwner());
        verify(shifts, never()).save(any());
    }
}
