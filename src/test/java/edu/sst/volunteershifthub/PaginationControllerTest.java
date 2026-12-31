package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.controller.OrganizerProfileController;
import edu.sst.volunteershifthub.controller.VolunteerShiftController;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import edu.sst.volunteershifthub.service.OrganizerEmailUniqueness;
import edu.sst.volunteershifthub.service.VolunteerShiftService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PaginationControllerTest {
    private final OrganizerProfileRepository profiles = mock(OrganizerProfileRepository.class);
    private final VolunteerShiftRepository shifts = mock(VolunteerShiftRepository.class);
    private final OrganizerProfile owner = new OrganizerProfile();
    private MockMvc mvc;

    private static final List<String> ROUTES = List.of(
            "/api/profiles", "/api/profiles/search", "/api/listings",
            "/api/listings/search", "/api/listings/by-owner/7");

    @BeforeEach
    void setUp() {
        owner.setId(7L);
        when(profiles.findById(7L)).thenReturn(Optional.of(owner));
        mvc = MockMvcBuilders.standaloneSetup(
                new OrganizerProfileController(new OrganizerProfileService(profiles, mock(OrganizerEmailUniqueness.class))),
                new VolunteerShiftController(new VolunteerShiftService(shifts, profiles))).build();
    }

    private void stubPages(boolean populated) {
        OrganizerProfile third = new OrganizerProfile();
        third.setId(3L);
        OrganizerProfile fourth = new OrganizerProfile();
        fourth.setId(4L);
        VolunteerShift thirdShift = new VolunteerShift();
        thirdShift.setId(3L);
        thirdShift.setOwner(owner);
        VolunteerShift fourthShift = new VolunteerShift();
        fourthShift.setId(4L);
        fourthShift.setOwner(owner);
        when(profiles.findAll(any(Pageable.class))).thenAnswer(call -> {
            Pageable page = call.getArgument(0);
            return populated ? profilePage(page, third, fourth) : Page.empty(page);
        });
        when(profiles.findDistinctByTag(anyString(), any(Pageable.class))).thenAnswer(call -> {
            Pageable page = call.getArgument(1);
            return populated ? profilePage(page, third, fourth) : Page.empty(page);
        });
        when(shifts.findAll(any(Pageable.class))).thenAnswer(call -> {
            Pageable page = call.getArgument(0);
            return populated ? profilePage(page, thirdShift, fourthShift) : Page.empty(page);
        });
        when(shifts.findDistinctByTag(anyString(), any(Pageable.class))).thenAnswer(call -> {
            Pageable page = call.getArgument(1);
            return populated ? profilePage(page, thirdShift, fourthShift) : Page.empty(page);
        });
        when(shifts.findByOwner_Id(anyLong(), any(Pageable.class))).thenAnswer(call -> {
            Pageable page = call.getArgument(1);
            return populated ? profilePage(page, thirdShift, fourthShift) : Page.empty(page);
        });
    }

    private <T> Page<T> profilePage(Pageable page, T third, T fourth) {
        return new PageImpl<>(page.getPageNumber() == 1 ? List.of(third, fourth) : List.of(), page, 5);
    }

    private boolean matchesPage(Pageable page, int number, int size) {
        return page.getPageNumber() == number && page.getPageSize() == size
                && page.getSort().equals(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    void defaultPagesAreEmptyAndSorted() throws Exception {
        stubPages(false);
        for (String route : ROUTES) {
            mvc.perform(get(route).param("tag", "MixedTag"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty())
                    .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(10))
                    .andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.totalPages").value(0))
                    .andExpect(jsonPath("$.first").value(true)).andExpect(jsonPath("$.last").value(true));
        }
        verify(profiles).findAll(argThat((Pageable p) -> matchesPage(p, 0, 10)));
        verify(profiles).findDistinctByTag(eq("MixedTag"), argThat((Pageable p) -> matchesPage(p, 0, 10)));
        verify(shifts).findAll(argThat((Pageable p) -> matchesPage(p, 0, 10)));
        verify(shifts).findDistinctByTag(eq("MixedTag"), argThat((Pageable p) -> matchesPage(p, 0, 10)));
        verify(shifts).findByOwner_Id(eq(7L), argThat((Pageable p) -> matchesPage(p, 0, 10)));
    }

    @Test
    void customAndOutOfRangePagesKeepMetadata() throws Exception {
        stubPages(true);
        for (String route : ROUTES) {
            mvc.perform(get(route).param("tag", "MixedTag").param("page", "1").param("size", "2"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(3))
                    .andExpect(jsonPath("$.content[1].id").value(4))
                    .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.size").value(2))
                    .andExpect(jsonPath("$.totalElements").value(5)).andExpect(jsonPath("$.totalPages").value(3))
                    .andExpect(jsonPath("$.first").value(false)).andExpect(jsonPath("$.last").value(false));
            mvc.perform(get(route).param("tag", "MixedTag").param("page", "3").param("size", "2"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty())
                    .andExpect(jsonPath("$.page").value(3)).andExpect(jsonPath("$.totalElements").value(5))
                    .andExpect(jsonPath("$.totalPages").value(3)).andExpect(jsonPath("$.last").value(true));
        }
        verify(profiles).findAll(argThat((Pageable p) -> matchesPage(p, 1, 2)));
        verify(shifts).findAll(argThat((Pageable p) -> matchesPage(p, 1, 2)));
        verify(shifts).findByOwner_Id(eq(7L), argThat((Pageable p) -> matchesPage(p, 1, 2)));
    }

    @Test
    void invalidParametersNeverReachRepositories() throws Exception {
        for (String route : ROUTES) {
            for (String[] input : List.of(new String[]{"page", "-1"}, new String[]{"size", "0"},
                    new String[]{"size", "101"}, new String[]{"page", "abc"}, new String[]{"size", "1.5"},
                    new String[]{"page", "2147483648"})) {
                mvc.perform(get(route).param("tag", "MixedTag").param(input[0], input[1]))
                        .andExpect(status().isBadRequest());
            }
        }
        verifyNoInteractions(profiles, shifts);
    }

    @Test
    void unknownOwnerStillReturnsNotFound() throws Exception {
        mvc.perform(get("/api/listings/by-owner/99").param("page", "2").param("size", "5"))
                .andExpect(status().isNotFound());
        verify(profiles).findById(99L);
        verifyNoInteractions(shifts);
    }
}
