package tech.sangdang.lmscoreapi.modules.management.dom;

import java.time.OffsetDateTime;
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
import org.springframework.data.relational.core.mapping.Table;

@Getter
@Setter
@Accessors(chain = true)
@NoArgsConstructor
@AllArgsConstructor
@FieldNameConstants
@Table(ClassroomMember.TABLE_NAME)
public class ClassroomMember {
  public static final String TABLE_NAME = "classroom_member";

  private @Id UUID id;
  private @CreatedDate OffsetDateTime createdDate;
  private @LastModifiedDate OffsetDateTime lastModifiedDate;
  private String accountId;
  private UUID classroomId;
  private ClassroomMemberRole role;
  private ClassroomMemberStatus status;
  private OffsetDateTime removedDate;

  /** Denormalized field — sourced from account/identity service (via account profile cache). */
  private String email;

  /** Denormalized field — sourced from account/identity service (via account profile cache). */
  private String name;

  /** Denormalized field — copied from AccountProfile.avatarKey at membership create/upsert. */
  private String avatar;

  public boolean isActive() {
    return status == ClassroomMemberStatus.ACTIVE;
  }
}
