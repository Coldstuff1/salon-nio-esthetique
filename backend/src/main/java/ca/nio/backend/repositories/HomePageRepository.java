package ca.nio.backend.repositories;

import org.springframework.data.repository.ListCrudRepository;

import ca.nio.backend.model.HomePage;

public interface HomePageRepository extends ListCrudRepository<HomePage, Integer> {

    /** The one homepage. */
    default HomePage get() {
        return findById(HomePage.ID).orElseThrow();
    }

}
