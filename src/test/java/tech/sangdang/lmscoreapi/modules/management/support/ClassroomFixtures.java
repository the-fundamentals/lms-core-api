package tech.sangdang.lmscoreapi.modules.management.support;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import tech.sangdang.lmscoreapi.modules.management.dom.Classroom;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomStatus;
import tech.sangdang.lmscoreapi.modules.management.dom.PaymentPlanType;

public final class ClassroomFixtures {

  public static final UUID CLASSROOM_ID = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");
  public static final String CLASSROOM_NAME = "Algebra I";
  public static final String BANNER_KEY = "public/3e4ef8d1-9581-402f-9e27-fec209aeb2d8";
  public static final String NEW_BANNER_KEY = "public/540ba3e4-8026-45e9-9834-54aa0eb1a17a";
  public static final OffsetDateTime CREATED_AT =
      OffsetDateTime.of(2026, 7, 14, 0, 0, 0, 0, ZoneOffset.UTC);
  public static final OffsetDateTime MODIFIED_AT =
      OffsetDateTime.of(2026, 7, 14, 0, 0, 0, 0, ZoneOffset.UTC);

  private ClassroomFixtures() {}

  public static Classroom classroom() {
    return classroom(CLASSROOM_ID, CLASSROOM_NAME);
  }

  public static Classroom classroom(UUID id, String name) {
    return new Classroom()
        .setId(id)
        .setName(name)
        .setBannerKey(BANNER_KEY)
        .setNumberOfMembers(0)
        .setStatus(ClassroomStatus.ACTIVE)
        .setBasePaymentPlanType(PaymentPlanType.PER_SESSION)
        .setBasePaymentPlanAmount(0L)
        .setCreatedDate(CREATED_AT)
        .setLastModifiedDate(MODIFIED_AT);
  }
}
