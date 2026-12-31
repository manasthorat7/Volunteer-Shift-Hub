package edu.sst.volunteershifthub.repository;

import edu.sst.volunteershifthub.entity.OrganizerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

public interface OrganizerProfileRepository extends JpaRepository<OrganizerProfile, Long> {

    Optional<OrganizerProfile> findByEmailIgnoreCase(String email);

    @Query(value = "SELECT DISTINCT o FROM OrganizerProfile o JOIN o.causes c WHERE LOWER(TRIM(c)) = LOWER(:tag)",
            countQuery = "SELECT COUNT(DISTINCT o.id) FROM OrganizerProfile o JOIN o.causes c WHERE LOWER(TRIM(c)) = LOWER(:tag)")
    Page<OrganizerProfile> findDistinctByTag(@Param("tag") String tag, Pageable pageable);
}
