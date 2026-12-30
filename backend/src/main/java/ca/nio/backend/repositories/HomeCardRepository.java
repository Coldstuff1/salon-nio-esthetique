package ca.nio.backend.repositories;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

import ca.nio.backend.model.HomeCard;

public interface HomeCardRepository extends ListCrudRepository<HomeCard, UUID> {

    List<HomeCard> findAllByOrderByDisplayOrderAscIdAsc();

    List<HomeCard> findByVisibleTrueOrderByDisplayOrderAscIdAsc();

    /** The position after the last card. */
    @Query("SELECT COALESCE(MAX(display_order) + 1, 0) FROM home_card")
    int nextDisplayOrder();

}
