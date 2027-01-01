package ca.nio.backend.services;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

import ca.nio.backend.model.BilingualText;
import ca.nio.backend.model.Employee;
import ca.nio.backend.model.Notification;
import ca.nio.backend.model.NotificationType;

import lombok.RequiredArgsConstructor;

/**
 * Notification text for what the backend sends itself (emails), from {@code messages*.properties}. The site
 * renders its in-app list from its own translations; keep the two saying the same thing.
 */
@Component
@RequiredArgsConstructor
public class NotificationMessages {

    private final MessageSource messages;
    private final NotificationService notifications;
    private final SalonProperties salon;

    /** @param action label of the link to the notification's page; null when it has none */
    public record Text(String title, String body, @Nullable String action) {
    }

    /** {@code fr} or {@code en} as stored for recipients; Canadian formats either way. */
    public static Locale locale(@Nullable String language) {
        return "en".equals(language) ? Locale.forLanguageTag("en-CA") : Locale.CANADA_FRENCH;
    }

    /** Params of the client's notifications that say where to go; {@code location} only when the employee has one. */
    static Map<String, String> appointmentParams(@Nullable Employee employee, Instant startsAt) {
        Map<String, String> params = new HashMap<>();
        params.put("employeeName", employee == null ? "" : employee.getDisplayName());
        params.put("startsAt", startsAt.toString());
        if (employee != null && employee.getLocation() != null) {
            params.put("location", employee.getLocation());
        }
        return params;
    }

    /**
     * Adds the employee's directions and other information when they have some: {@code locationDetailsEn} and
     * {@code locationDetailsFr}, each only when written in that language.
     */
    static Map<String, String> confirmationParams(@Nullable Employee employee, Instant startsAt) {
        Map<String, String> params = appointmentParams(employee, startsAt);
        BilingualText details = employee == null ? null : employee.getLocationDetails();
        if (details != null && details.en() != null) {
            params.put("locationDetailsEn", details.en());
        }
        if (details != null && details.fr() != null) {
            params.put("locationDetailsFr", details.fr());
        }
        return params;
    }

    public Text text(Notification notification, Locale locale) {
        NotificationType type = notification.getType();
        Map<String, String> params = notifications.params(notification);
        String prefix = "notification." + type + ".";
        String body = switch (type) {
            case BOOKING_CONFIRMED, BOOKING_CANCELLED, BOOKING_REMINDER -> message(prefix + "body", locale,
                    params.get("employeeName"), date(params, locale), time(params, locale));
            case STAFF_BOOKING_CREATED, STAFF_BOOKING_CANCELLED, STAFF_BOOKING_OPEN -> message(prefix + "body", locale,
                    params.get("customerName"), date(params, locale), time(params, locale));
            case STAFF_DAILY_AGENDA -> message(prefix + "body", locale, params.get("count"), time(params, locale));
            case LATE_CANCELLATION -> message(prefix + "body", locale, params.get("customerName"),
                    params.get("employeeName"), date(params, locale), time(params, locale));
            case BUG_REPORT_SUBMITTED -> message(prefix + "body", locale, params.get("reporterName"),
                    params.get("title"));
            case BUG_REPORT_CLOSED -> message(prefix + "body." + params.get("status"), locale, params.get("title"));
        };
        if (params.get("location") != null) {
            body += " " + message("notification.location", locale, params.get("location"));
        }
        String details = locationDetails(params, locale);
        if (details != null) {
            body += "\n" + message("notification.locationDetails", locale, details);
        }
        String action = notification.getLink() == null ? null : message(prefix + "action", locale);
        return new Text(message(prefix + "title", locale), body, action);
    }

    /** In the reader's language, else the other; older notifications hold a single {@code locationDetails}. */
    private static @Nullable String locationDetails(Map<String, String> params, Locale locale) {
        String en = params.get("locationDetailsEn");
        String fr = params.get("locationDetailsFr");
        boolean english = "en".equals(locale.getLanguage());
        String details = english ? en : fr;
        if (details == null) {
            details = english ? fr : en;
        }
        return details != null ? details : params.get("locationDetails");
    }

    public String message(String code, Locale locale, @Nullable Object... args) {
        return messages.getMessage(code, args, locale);
    }

    /** "jeudi 29 octobre 2026" / "Thursday, October 29, 2026", in the salon's time zone. */
    private String date(Map<String, String> params, Locale locale) {
        return startsAt(params).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale));
    }

    /** "9 h 30" / "9:30 a.m.", in the salon's time zone. */
    private String time(Map<String, String> params, Locale locale) {
        return startsAt(params).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale));
    }

    private ZonedDateTime startsAt(Map<String, String> params) {
        return Instant.parse(params.get("startsAt")).atZone(salon.zone());
    }

}
