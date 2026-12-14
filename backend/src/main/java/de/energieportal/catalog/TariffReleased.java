package de.energieportal.catalog;

import java.util.UUID;

/** Domain-Event: Tarifversion wurde im Vier-Augen-Prinzip freigegeben. */
public record TariffReleased(UUID tariffId, UUID tarifKey, int version, UUID erstelltVon, UUID freigegebenVon) {}
