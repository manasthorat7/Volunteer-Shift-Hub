package edu.sst.volunteershifthub.service;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/** Installs the PostgreSQL constraint after Hibernate has initialized the schema. */
@Component
public class OrganizerEmailUniqueness implements ApplicationRunner {
    private static final String INDEX = "ux_organizer_profiles_email_lower";
    private final JdbcTemplate jdbc;
    private volatile Set<String> emailConstraints = Set.of(INDEX);

    public OrganizerEmailUniqueness(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbc.execute("CREATE UNIQUE INDEX IF NOT EXISTS " + INDEX +
                    " ON organizer_profiles (LOWER(email))");
            var expressions = jdbc.queryForList("""
                    SELECT pg_get_expr(i.indexprs, i.indrelid)
                    FROM pg_index i
                    WHERE i.indexrelid = to_regclass(?)
                      AND i.indrelid = to_regclass('organizer_profiles')
                      AND i.indisunique AND i.indisvalid AND i.indpred IS NULL AND i.indnkeyatts = 1
                    """, String.class, INDEX);
            if (expressions.size() != 1 || expressions.getFirst() == null
                    || !expressions.getFirst().replaceAll("[()\\s]", "").replace("::text", "")
                            .equalsIgnoreCase("loweremail")) {
                throw new IllegalStateException("The organizer email index does not enforce LOWER(email) uniqueness.");
            }
            var names = new HashSet<>(jdbc.queryForList("""
                    SELECT idx.relname
                    FROM pg_index i
                    JOIN pg_class idx ON idx.oid = i.indexrelid
                    JOIN pg_attribute a ON a.attrelid = i.indrelid AND a.attnum = i.indkey[0]
                    WHERE i.indrelid = to_regclass('organizer_profiles')
                      AND i.indisunique AND i.indisvalid AND i.indnkeyatts = 1 AND a.attname = 'email'
                    """, String.class));
            names.add(INDEX);
            emailConstraints = Set.copyOf(names);
        } catch (DataAccessException ex) {
            throw new IllegalStateException("Could not enforce organizer email uniqueness. Check database permissions and existing case-insensitive duplicates.", ex);
        }
    }

    public boolean isDuplicateEmail(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())
                    && violation.getConstraintName() != null
                    && emailConstraints.contains(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
