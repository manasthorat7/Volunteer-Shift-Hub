package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.service.OrganizerEmailUniqueness;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class OrganizerEmailUniquenessTest {
    @Test
    void startupFailsIfDatabaseCannotCreateIndex() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        doThrow(new DataAccessResourceFailureException("Database unavailable"))
                .when(jdbc).execute(anyString());
        var failure = assertThrows(IllegalStateException.class, () -> new OrganizerEmailUniqueness(jdbc).run(null));
        assertTrue(failure.getMessage().contains("uniqueness"));
        assertInstanceOf(DataAccessResourceFailureException.class, failure.getCause());
    }
}
