package de.energieportal.ordering;

import de.energieportal.ordering.Enums.OrderStatus;
import java.util.Map;
import java.util.UUID;

/** Domain-Events des Moduls Vertragsabschluss. */
public final class Events {
    private Events() {}

    public record OrderSubmitted(UUID orderId, UUID distributionId, UUID kundeUserId, UUID tariffId, int tariffVersion,
                                 String unterschriftName, String ip, Map<String, String> einwilligungen) {}

    public record OrderStatusChanged(UUID orderId, OrderStatus neu, UUID akteur, String bemerkung) {}
}
