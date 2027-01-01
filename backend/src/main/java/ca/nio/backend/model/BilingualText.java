package ca.nio.backend.model;

import org.jspecify.annotations.Nullable;

/**
 * Text an employee writes about themselves, in either language or both. Unlike {@link LocalizedText} neither is
 * required, but at least one is present; readers fall back to the other when theirs is missing.
 */
public record BilingualText(@Nullable String en, @Nullable String fr) {

    /** Strips both values and drops blank ones; null when nothing is left. */
    public static @Nullable BilingualText of(@Nullable String en, @Nullable String fr) {
        String english = en == null || en.isBlank() ? null : en.strip();
        String french = fr == null || fr.isBlank() ? null : fr.strip();
        return english == null && french == null ? null : new BilingualText(english, french);
    }

}
