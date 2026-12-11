package tech.sangdang.lmscoreapi.modules.management.infra.jobs;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tech.sangdang.lmscoreapi.modules.management.app.useCase.InvoiceGeneration.ClassroomInvoiceGenerationService;

@RequiredArgsConstructor
@Component
public class ClassroomInvoiceGenerationJob {
  private final ClassroomInvoiceGenerationService classroomInvoiceGenerationService;

  /**
   * 1st of each month 00:00 — one GENERATED draft invoice per active student for the previous
   * calendar month.
   *
   * <ul>
   *   <li>Cron {@code app.modules.management.invoice-generation-cron}, default {@code 0 0 0 1 * *}.
   *   <li>Window is day 1 of the previous month through day 1 of this month, truncated to UTC
   *       midnight. The service includes both ends ({@code >=} start, {@code <=} end).
   *   <li>Loads active classrooms ({@code ACTIVE} and {@code isActive}), then their active {@code
   *       STUDENT} members. Classrooms, members, and attendances each use {@code fetchAll} (max
   *       10k). No active classrooms or students: logs and returns.
   *   <li>Counts {@code ATTENDED} rows in the window ({@code hasAttended}). Zero attendances still
   *       get an invoice; quantity is 0.
   *   <li>One {@code LESSON} line. Unit price is the member's <em>current</em> plan ({@code
   *       effective_to} null), or 0 if none — not the plan effective on each attendance date
   *       (deferred). {@code billingStart}/{@code billingEnd} copy the attendance window dates
   *       (previous-month start through first day of this month). Status stays {@code DRAFT}.
   *   <li>Insert skips an existing GENERATED invoice for the same member and billing window
   *       (partial unique index). Does not create ad-hoc invoices, and does not approve or
   *       complete.
   * </ul>
   */
  @Scheduled(cron = "${app.modules.management.invoice-generation-cron:0 0 0 1 * *}")
  public void generateInvoices() {
    // UTC calendar month for now; switch to Asia/Ho_Chi_Minh when business-zone crons land.
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    OffsetDateTime previousMonthStart =
        now.minusMonths(1).withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS);
    OffsetDateTime previousMonthEnd =
        now.with(TemporalAdjusters.firstDayOfMonth()).truncatedTo(ChronoUnit.DAYS);
    classroomInvoiceGenerationService.generateInvoices(previousMonthStart, previousMonthEnd);
  }
}
