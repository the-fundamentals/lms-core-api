package tech.sangdang.lmscoreapi.modules.management.app.useCase.InvoiceGeneration;

import java.time.OffsetDateTime;

public interface ClassroomInvoiceGenerationService {

  /**
   * Generates DRAFT {@code GENERATED} invoices for all active students whose attendance falls in
   * {@code [startDateTime, endDateTime]} (inclusive on both ends).
   */
  void generateInvoices(OffsetDateTime startDateTime, OffsetDateTime endDateTime);
}
