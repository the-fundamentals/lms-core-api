package tech.sangdang.lmscoreapi.modules.management.dom;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;
import tech.sangdang.lmscoreapi.modules.management.dom.exception.ClassroomInvoiceCannotBeApprovedException;
import tech.sangdang.lmscoreapi.modules.management.dom.exception.ClassroomInvoiceCannotBeCancelledException;
import tech.sangdang.lmscoreapi.modules.management.dom.exception.ClassroomInvoiceCannotBeCompletedException;
import tech.sangdang.lmscoreapi.modules.management.dom.exception.ClassroomInvoiceCannotBeUpdatedException;

@Getter
@Setter
@Accessors(chain = true)
@NoArgsConstructor
@AllArgsConstructor
@FieldNameConstants
@Table(ClassroomInvoice.TABLE_NAME)
public class ClassroomInvoice {
  public static final String TABLE_NAME = "classroom_invoice";

  private @Id UUID id;
  private @CreatedDate OffsetDateTime createdDate;
  private @LastModifiedDate OffsetDateTime lastModifiedDate;

  /** FK to {@code classroom.id} (column {@code classroom_id}). */
  private UUID classroomId;

  /** FK to {@code classroom_member.id} (column {@code member_id}). */
  private UUID memberId;

  private ClassroomInvoiceStatus status;
  private ClassroomInvoiceType type;

  /**
   * Inclusive start of the GENERATED billing window (same date as the generation job window start).
   * Null on ADHOC.
   */
  private LocalDate billingStart;

  /**
   * End of the GENERATED billing window (same date as the generation job window end — for the
   * monthly job, first day of the following month). Null on ADHOC.
   */
  private LocalDate billingEnd;

  private Long totalAmount;
  private String note;
  private OffsetDateTime approvedAt;
  private OffsetDateTime paidAt;
  private Long paidAmount;
  private ClassroomInvoicePaymentMethod paymentMethod;
  private String paymentReference;
  private String paymentNote;

  /** ADHOC only — FK to {@code account_profile.id}. Null on GENERATED (job has no actor). */
  private UUID createdBy;

  /** ADHOC only — denormalized creator snapshot at create time. Null on GENERATED. */
  private CreatorDetails createdByDetails;

  /** Aggregate children. {@code invoice_id} is owned by SD JDBC (not a field on the line). */
  @MappedCollection(idColumn = "invoice_id")
  private Set<ClassroomInvoiceLine> lines = new HashSet<>();

  // ===============================
  // Invoice Creation
  // ===============================

  public static ClassroomInvoice ofGenerated(
      UUID classroomId,
      UUID memberId,
      Set<ClassroomInvoiceLine> lines,
      LocalDate billingStart,
      LocalDate billingEnd,
      String note) {
    Set<ClassroomInvoiceLine> invoiceLines = lines == null ? new HashSet<>() : lines;
    return new ClassroomInvoice()
        .setClassroomId(classroomId)
        .setMemberId(memberId)
        .setStatus(ClassroomInvoiceStatus.DRAFT)
        .setType(ClassroomInvoiceType.GENERATED)
        .setBillingStart(billingStart)
        .setBillingEnd(billingEnd)
        .setNote(note)
        .setTotalAmount(ClassroomInvoice.calculateTotalAmount(invoiceLines))
        .setLines(invoiceLines);
  }

  public static ClassroomInvoice ofAdhoc(
      UUID classroomId,
      UUID memberId,
      Set<ClassroomInvoiceLine> lines,
      String note,
      UUID createdBy,
      CreatorDetails createdByDetails) {
    Set<ClassroomInvoiceLine> invoiceLines = lines == null ? new HashSet<>() : lines;
    return new ClassroomInvoice()
        .setClassroomId(classroomId)
        .setMemberId(memberId)
        .setStatus(ClassroomInvoiceStatus.DRAFT)
        .setType(ClassroomInvoiceType.ADHOC)
        .setBillingStart(null)
        .setBillingEnd(null)
        .setNote(note)
        .setCreatedBy(createdBy)
        .setCreatedByDetails(createdByDetails)
        .setTotalAmount(ClassroomInvoice.calculateTotalAmount(invoiceLines))
        .setLines(invoiceLines);
  }

  // ===============================
  // Invoice Draft Update
  // ===============================

  /**
   * Replaces all lines on a DRAFT invoice and recomputes {@code totalAmount}.
   *
   * <ul>
   *   <li>{@code note} null keeps the existing note; non-null replaces it.
   * </ul>
   */
  public void replaceDraftLines(Set<ClassroomInvoiceLine> newLines, String note) {
    requireCanBeUpdated();
    Set<ClassroomInvoiceLine> invoiceLines = newLines == null ? new HashSet<>() : newLines;
    this.lines = invoiceLines;
    this.totalAmount = ClassroomInvoice.calculateTotalAmount(invoiceLines);
    if (note != null) {
      this.note = note;
    }
  }

  public boolean canBeUpdated() {
    return status == ClassroomInvoiceStatus.DRAFT;
  }

  public void requireCanBeUpdated() {
    if (!canBeUpdated()) {
      throw ClassroomInvoiceCannotBeUpdatedException.of();
    }
  }

  // ===============================
  // Invoice Approval
  // ===============================

  public void approve() {
    requireCanBeApproved();
    status = ClassroomInvoiceStatus.APPROVED;
    approvedAt = OffsetDateTime.now(ZoneOffset.UTC);
  }

  public boolean canBeApproved() {
    return status == ClassroomInvoiceStatus.DRAFT;
  }

  public void requireCanBeApproved() {
    if (!canBeApproved()) {
      throw ClassroomInvoiceCannotBeApprovedException.of();
    }
  }

  // ===============================
  // Invoice Completion
  // ===============================

  public void complete(
      Long paidAmount,
      ClassroomInvoicePaymentMethod paymentMethod,
      String paymentReference,
      String paymentNote) {
    requireCanBeCompleted();
    this.status = ClassroomInvoiceStatus.COMPLETED;
    this.paidAt = OffsetDateTime.now(ZoneOffset.UTC);
    this.paymentReference = paymentReference;
    this.paymentNote = paymentNote;
    this.paidAmount = paidAmount;
    this.paymentMethod = paymentMethod;
  }

  public boolean canBeCompleted() {
    return status == ClassroomInvoiceStatus.APPROVED;
  }

  public void requireCanBeCompleted() {
    if (!canBeCompleted()) {
      throw ClassroomInvoiceCannotBeCompletedException.of();
    }
  }

  // ===============================
  // Invoice Cancellation
  // ===============================

  public void cancel() {
    requireCanBeCancelled();
    status = ClassroomInvoiceStatus.CANCELLED;
  }

  public boolean canBeCancelled() {
    return status == ClassroomInvoiceStatus.DRAFT || status == ClassroomInvoiceStatus.APPROVED;
  }

  public void requireCanBeCancelled() {
    if (!canBeCancelled()) {
      throw ClassroomInvoiceCannotBeCancelledException.of();
    }
  }

  // ===============================
  // Utilities
  // ===============================

  public static Long calculateTotalAmount(Set<ClassroomInvoiceLine> items) {
    return items.stream().mapToLong(ClassroomInvoiceLine::getFinalAmount).sum();
  }
}
