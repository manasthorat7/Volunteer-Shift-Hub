package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.exception.DuplicateOrganizerProfileEmailException;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.service.OrganizerEmailUniqueness;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.mockito.AdditionalAnswers.delegatesTo;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false"
})
class EmailUniquenessPostgresIT {
    @Autowired private OrganizerProfileRepository profiles;
    @Autowired private OrganizerProfileService service;
    @Autowired private OrganizerEmailUniqueness uniqueness;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;

    private OrganizerProfileCreateRequest request(String email) {
        return new OrganizerProfileCreateRequest("Test organizer", email, "Test mission", List.of("test"));
    }

    // Simulate two requests that both passed the application-level precheck.
    private OrganizerProfileService withoutPrecheck() {
        OrganizerProfileRepository bypass = mock(OrganizerProfileRepository.class, delegatesTo(profiles));
        doReturn(Optional.empty()).when(bypass).findByEmailIgnoreCase(anyString());
        return new OrganizerProfileService(bypass, uniqueness);
    }

    @Test
    void databaseConflictIsTranslatedAndFailedUpdateRollsBack() {
        String key = UUID.randomUUID().toString();
        String email = key + "@example.test";
        Long first = service.create(request(email)).id();
        Long second = null;
        try {
            second = service.create(request(key + "-other@example.test")).id();
            assertThrows(DuplicateOrganizerProfileEmailException.class, () ->
                    transactions.execute(status -> withoutPrecheck().create(request(email))));
            Long target = second;
            OrganizerProfilePatchRequest patch = new OrganizerProfilePatchRequest();
            patch.setOrganizationName("Changed name");
            patch.setEmail(email.toUpperCase(Locale.ROOT));
            DuplicateOrganizerProfileEmailException failure = assertThrows(
                    DuplicateOrganizerProfileEmailException.class,
                    () -> transactions.executeWithoutResult(status -> withoutPrecheck().patch(target, patch)));
            assertNotNull(failure.getCause());
            var unchanged = service.findById(target);
            assertEquals("Test organizer", unchanged.organizationName());
            assertEquals(key + "-other@example.test", unchanged.email());
            assertEquals(email, service.findById(first).email());
        } finally {
            if (second != null) profiles.deleteById(second);
            profiles.deleteById(first);
        }
    }

    @Test
    void initializationFailsWithoutChangingConflictingRecords() {
        // A transaction-local temporary table shadows the application table.
        var failure = assertThrows(IllegalStateException.class, () ->
                transactions.executeWithoutResult(status -> {
                    jdbc.execute("CREATE TEMP TABLE organizer_profiles (email text) ON COMMIT DROP");
                    jdbc.update("INSERT INTO organizer_profiles(email) VALUES (?), (?)",
                            "duplicate@example.test", "DUPLICATE@example.test");
                    try {
                        uniqueness.run(null);
                    } finally {
                        status.setRollbackOnly();
                    }
                }));
        assertTrue(failure.getMessage().contains("uniqueness"));
        assertNotNull(failure.getCause());
    }

    @Test
    void concurrentCaseVariantsCannotBothBeInserted() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        CyclicBarrier barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        var created = new java.util.concurrent.ConcurrentLinkedQueue<Long>();
        try {
            java.util.function.Function<String, Callable<Boolean>> attempt = value -> () -> {
                barrier.await(15, TimeUnit.SECONDS);
                try {
                    Long id = transactions.execute(status -> withoutPrecheck().create(request(value)).id());
                    created.add(id);
                    return true;
                } catch (DuplicateOrganizerProfileEmailException expected) {
                    assertNotNull(expected.getCause());
                    return false;
                }
            };
            var a = executor.submit(attempt.apply(email));
            var b = executor.submit(attempt.apply(email.toUpperCase(Locale.ROOT)));
            boolean first = a.get(30, TimeUnit.SECONDS);
            boolean second = b.get(30, TimeUnit.SECONDS);
            assertNotEquals(first, second);
            assertEquals(1, created.size());
            assertTrue(profiles.findByEmailIgnoreCase(email).isPresent());
        } finally {
            executor.shutdown();
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) executor.shutdownNow();
            created.forEach(profiles::deleteById);
        }
    }
}
