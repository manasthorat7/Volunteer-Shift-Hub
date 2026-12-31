package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.dto.OrganizerProfilePageResponse;
import edu.sst.volunteershifthub.dto.VolunteerShiftPageResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import edu.sst.volunteershifthub.service.VolunteerShiftService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// Run explicitly with -Dtest=PaginationPostgresIT against the configured PostgreSQL database.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false"
})
@Transactional
class PaginationPostgresIT {
    @Autowired private OrganizerProfileRepository profiles;
    @Autowired private VolunteerShiftRepository shifts;
    @Autowired private OrganizerProfileService profileService;
    @Autowired private VolunteerShiftService shiftService;
    @Autowired private EntityManager entityManager;

    @Test
    void databaseFiltersCountsAndOrdersBeforePaging() {
        String unique = UUID.randomUUID().toString();
        String tag = "tag-" + unique.substring(0, 20);
        String upperTag = tag.toUpperCase(Locale.ROOT);
        OrganizerProfile first = saveProfile(unique, 1, List.of(tag, upperTag));
        OrganizerProfile second = saveProfile(unique, 2, List.of(tag));
        OrganizerProfile third = saveProfile(unique, 3, List.of(upperTag));
        saveProfile(unique, 4, List.of("other-" + unique.substring(0, 12)));
        VolunteerShift one = saveShift(first, List.of(tag, upperTag));
        VolunteerShift two = saveShift(first, List.of(tag));
        VolunteerShift three = saveShift(first, List.of(upperTag));
        VolunteerShift otherOwner = saveShift(second, List.of(tag));
        entityManager.flush();
        entityManager.clear();

        OrganizerProfilePageResponse profilePage = profileService.searchByTag(upperTag, 0, 2);
        assertEquals(3, profilePage.totalElements());
        assertEquals(2, profilePage.totalPages());
        assertTrue(profilePage.first());
        assertFalse(profilePage.last());
        assertEquals(List.of(first.getId(), second.getId()),
                profilePage.content().stream().map(p -> p.id()).toList());
        assertEquals(List.of(third.getId()), profileService.searchByTag(tag, 1, 2)
                .content().stream().map(p -> p.id()).toList());

        VolunteerShiftPageResponse tagPage = shiftService.searchByTag(upperTag, 0, 2);
        assertEquals(4, tagPage.totalElements());
        assertEquals(2, tagPage.totalPages());
        assertEquals(List.of(one.getId(), two.getId()), tagPage.content().stream().map(s -> s.id()).toList());
        assertEquals(List.of(three.getId(), otherOwner.getId()), shiftService.searchByTag(tag, 1, 2)
                .content().stream().map(s -> s.id()).toList());
        VolunteerShiftPageResponse ownerPage = shiftService.findByOwnerId(first.getId(), 1, 2);
        assertEquals(3, ownerPage.totalElements());
        assertEquals(2, ownerPage.totalPages());
        assertEquals(List.of(three.getId()), ownerPage.content().stream().map(s -> s.id()).toList());
        assertTrue(ownerPage.last());
        assertTrue(shiftService.findByOwnerId(third.getId(), 0, 2).content().isEmpty());

        OrganizerProfilePageResponse beyond = profileService.searchByTag(tag, 9, 2);
        assertTrue(beyond.content().isEmpty());
        assertEquals(3, beyond.totalElements());
        assertEquals(2, beyond.totalPages());
        assertTrue(beyond.last());
        OrganizerProfilePageResponse farBeyond = profileService.searchByTag(tag, Integer.MAX_VALUE, 100);
        assertTrue(farBeyond.content().isEmpty());
        assertEquals(3, farBeyond.totalElements());
        assertEquals(Integer.MAX_VALUE, farBeyond.page());
        VolunteerShiftPageResponse empty = shiftService.searchByTag("absent-" + unique.substring(0, 20), 3, 2);
        assertTrue(empty.content().isEmpty());
        assertEquals(0, empty.totalElements());
        assertEquals(0, empty.totalPages());
        assertTrue(empty.first());
        assertTrue(empty.last());
        assertEquals(profiles.count(), profileService.findAll(0, 2).totalElements());
        assertEquals(shifts.count(), shiftService.findAll(0, 2).totalElements());
    }

    @Test
    void searchesTrimmedTagsAsCompleteValues() {
        String tag = "trim-" + UUID.randomUUID().toString().substring(0, 20);
        OrganizerProfile owner = saveProfile(UUID.randomUUID().toString(), 1, List.of("  " + tag + "  "));
        VolunteerShift shift = saveShift(owner, List.of("  " + tag + "  "));
        entityManager.clear();
        assertEquals(List.of(owner.getId()), profileService.searchByTag(tag.toUpperCase(Locale.ROOT), 0, 10)
                .content().stream().map(p -> p.id()).toList());
        assertEquals(List.of(shift.getId()), shiftService.searchByTag(tag.toUpperCase(Locale.ROOT), 0, 10)
                .content().stream().map(s -> s.id()).toList());
        assertTrue(profileService.searchByTag(tag.substring(0, 10), 0, 10).content().isEmpty());
        assertTrue(shiftService.searchByTag(tag.substring(0, 10), 0, 10).content().isEmpty());
    }

    private OrganizerProfile saveProfile(String unique, int number, List<String> tags) {
        OrganizerProfile profile = new OrganizerProfile();
        profile.setOrganizationName("Pagination " + number);
        profile.setEmail(unique + "-" + number + "@example.test");
        profile.setCauses(tags);
        return profiles.saveAndFlush(profile);
    }

    private VolunteerShift saveShift(OrganizerProfile owner, List<String> tags) {
        VolunteerShift shift = new VolunteerShift();
        shift.setTitle("Pagination shift");
        shift.setDescription("Pagination verification");
        shift.setCauseTags(tags);
        shift.setOwner(owner);
        return shifts.saveAndFlush(shift);
    }
}
