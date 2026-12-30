package ca.nio.backend.model;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Embedded;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One of the homepage's "Our treatments" cards. Free text that presents a family of treatments; it isn't tied
 * to the catalog's {@link ServiceType}s.
 */
@Getter
@Setter
@NoArgsConstructor
public class HomeCard {

    @Id
    private UUID id;
    @Embedded.Nullable(prefix = "title_")
    private LocalizedText title;
    @Embedded.Nullable(prefix = "text_")
    private LocalizedText text;
    /** Lowest first. */
    private int displayOrder;
    private boolean visible = true;
    @Version
    private Integer version;

    public HomeCard(LocalizedText title, LocalizedText text, int displayOrder) {
        this.id = UUID.randomUUID();
        this.title = title;
        this.text = text;
        this.displayOrder = displayOrder;
    }

}
