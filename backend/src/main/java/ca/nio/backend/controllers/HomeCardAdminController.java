package ca.nio.backend.controllers;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ca.nio.backend.controllers.CatalogAdminController.LocalizedName;
import ca.nio.backend.controllers.CatalogAdminController.LocalizedRequest;
import ca.nio.backend.model.HomeCard;
import ca.nio.backend.repositories.HomeCardRepository;
import ca.nio.backend.services.ConflictException;
import ca.nio.backend.services.ErrorCode;
import ca.nio.backend.services.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/**
 * Admin management of the homepage's treatment cards. Nothing else points at a card, so deleting really deletes.
 */
@RestController
@RequestMapping("/api/admin/home-cards")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class HomeCardAdminController {

    private final HomeCardRepository homeCards;

    /** Every card in display order, including hidden ones. */
    @GetMapping
    public List<HomeCard> homeCards() {
        return homeCards.findAllByOrderByDisplayOrderAscIdAsc();
    }

    /** Adds a card after the others. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HomeCard createHomeCard(@Valid @RequestBody HomeCardRequest request) {
        HomeCard card = new HomeCard(request.title().text(), request.text().text(), homeCards.nextDisplayOrder());
        card.setVisible(request.visible() == null || request.visible());
        return homeCards.save(card);
    }

    @PutMapping("/{id}")
    public HomeCard updateHomeCard(@PathVariable UUID id, @Valid @RequestBody HomeCardRequest request) {
        HomeCard card = homeCards.findById(id).orElseThrow(() -> notFound(id));
        card.setTitle(request.title().text());
        card.setText(request.text().text());
        card.setVisible(request.visible() == null || request.visible());
        return homeCards.save(card);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteHomeCard(@PathVariable UUID id) {
        homeCards.delete(homeCards.findById(id).orElseThrow(() -> notFound(id)));
    }

    /** Puts the cards in the order given, which must name every card once, hidden ones included. */
    @PutMapping("/order")
    @Transactional
    public List<HomeCard> reorderHomeCards(@Valid @RequestBody HomeCardOrder request) {
        List<UUID> ids = request.ids();
        Map<UUID, HomeCard> cards = homeCards.findAll().stream()
                .collect(Collectors.toMap(HomeCard::getId, Function.identity()));
        if (ids.size() != cards.size() || !new HashSet<>(ids).equals(cards.keySet())) {
            throw new ConflictException(ErrorCode.CONCURRENT_UPDATE, "The order doesn't list every current card once");
        }
        for (int i = 0; i < ids.size(); i++) {
            cards.get(ids.get(i)).setDisplayOrder(i);
        }
        homeCards.saveAll(cards.values());
        return homeCards.findAllByOrderByDisplayOrderAscIdAsc();
    }

    private static NotFoundException notFound(UUID id) {
        return new NotFoundException(ErrorCode.HOME_CARD_NOT_FOUND, "Home card " + id + " not found");
    }

    public record HomeCardText(@NotBlank @Size(max = 500) String en, @Size(max = 500) @Nullable String fr)
            implements LocalizedRequest {
    }

    /** {@code visible} defaults to true. */
    public record HomeCardRequest(@NotNull @Valid LocalizedName title, @NotNull @Valid HomeCardText text,
                                  @Nullable Boolean visible) {
    }

    public record HomeCardOrder(@NotNull List<@NotNull UUID> ids) {
    }

}
