package ca.nio.backend.controllers;

import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ca.nio.backend.controllers.CatalogAdminController.LocalizedRequest;
import ca.nio.backend.controllers.PublicController.HomePageView;
import ca.nio.backend.model.HomePage;
import ca.nio.backend.repositories.HomePageRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** Admin editing of the homepage's own text; everyone reads it through {@link PublicController}. */
@RestController
@RequestMapping("/api/admin/home-page")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class HomePageAdminController {

    private final HomePageRepository homePages;

    @PutMapping
    public HomePageView updateHomePage(@Valid @RequestBody HomePageRequest request) {
        HomePage page = homePages.get();
        page.setSummary(request.summary().text());
        return HomePageView.of(homePages.save(page));
    }

    public record HomePageSummary(@NotBlank @Size(max = 500) String en, @Size(max = 500) @Nullable String fr)
            implements LocalizedRequest {
    }

    public record HomePageRequest(@NotNull @Valid HomePageSummary summary) {
    }

}
