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
@Table(ClassroomSessionAttendance.TABLE_NAME)
public class ClassroomSessionAttendance {
  public static final String TABLE_NAME = "classroom_attendance";

  private @Id UUID id;
  private @CreatedDate OffsetDateTime createdDate;
  private @LastModifiedDate OffsetDateTime lastModifiedDate;
  private UUID sessionId;
  private UUID classroomMemberId;
  private OffsetDateTime attendanceDate;
  private ClassroomSessionAttendanceStatus status;

  public boolean hasAttended() {
    return status == ClassroomSessionAttendanceStatus.ATTENDED;
  }
}
