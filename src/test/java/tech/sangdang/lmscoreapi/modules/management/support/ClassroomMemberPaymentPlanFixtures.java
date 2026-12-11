package tech.sangdang.lmscoreapi.modules.management.support;

import static tech.sangdang.lmscoreapi.modules.management.support.ClassroomMemberFixtures.MEMBER_ID;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomMemberPaymentPlan;
import tech.sangdang.lmscoreapi.modules.management.dom.PaymentPlanType;

public final class ClassroomMemberPaymentPlanFixtures {

  public static final UUID PAYMENT_PLAN_ID =
      UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
  public static final UUID PREVIOUS_PAYMENT_PLAN_ID =
      UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8");
  public static final long AMOUNT = 150_000L;
  public static final OffsetDateTime CREATED_AT =
      OffsetDateTime.of(2026, 7, 14, 0, 0, 0, 0, ZoneOffset.UTC);
  public static final OffsetDateTime MODIFIED_AT =
      OffsetDateTime.of(2026, 7, 14, 0, 0, 0, 0, ZoneOffset.UTC);

  private ClassroomMemberPaymentPlanFixtures() {}

  public static ClassroomMemberPaymentPlan currentPaymentPlan() {
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    return paymentPlan(PAYMENT_PLAN_ID, MEMBER_ID, now, null, now);
  }

  public static ClassroomMemberPaymentPlan paymentPlan(
      UUID id,
      UUID classroomMemberId,
      OffsetDateTime effectiveFrom,
      OffsetDateTime effectiveTo,
      OffsetDateTime createdDate) {
    return new ClassroomMemberPaymentPlan()
        .setId(id)
        .setClassroomMemberId(classroomMemberId)
        .setType(PaymentPlanType.PER_SESSION)
        .setAmount(AMOUNT)
        .setEffectiveFrom(effectiveFrom)
        .setEffectiveTo(effectiveTo)
        .setFromClassroomBase(false)
        .setCreatedDate(createdDate)
        .setLastModifiedDate(createdDate);
  }
}
