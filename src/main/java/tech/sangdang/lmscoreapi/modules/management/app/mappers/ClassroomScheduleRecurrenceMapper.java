package tech.sangdang.lmscoreapi.modules.management.app.mappers;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.mapstruct.Mapper;
import tech.sangdang.lmscoreapi.generated.model.ClassroomScheduleRecurrenceResponse;
import tech.sangdang.lmscoreapi.generated.model.RecurrenceByDay;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomScheduleRecurrence;

@Mapper(componentModel = "spring")
public interface ClassroomScheduleRecurrenceMapper {

  ClassroomScheduleRecurrenceResponse toResponse(ClassroomScheduleRecurrence recurrence);

  // Kept for filter/query paths that still stringify times; response fields are LocalTime.
  default String map(LocalTime value) {
    return value == null ? null : value.format(DateTimeFormatter.ISO_LOCAL_TIME);
  }

  default RecurrenceByDay map(DayOfWeek value) {
    return value == null ? null : RecurrenceByDay.fromValue(value.name());
  }
}
