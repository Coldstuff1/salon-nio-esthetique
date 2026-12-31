package ca.nio.backend.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Embedded;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The homepage's own text. There is exactly one, which the migration creates. */
@Getter
@Setter
@NoArgsConstructor
public class HomePage {

    public static final int ID = 1;

    @Id
    private Integer id;
    /** The paragraph under the homepage's title. */
    @Embedded.Nullable(prefix = "summary_")
    private LocalizedText summary;
    @Version
    private Integer version;

}
