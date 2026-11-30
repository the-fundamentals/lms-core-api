package tech.sangdang.lmscoreapi.modules.management.app.mappers;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.mapstruct.Mapper;
import tech.sangdang.lmscoreapi.common.querying.QueryMapper;
import tech.sangdang.lmscoreapi.generated.model.ClassroomSessionFilter;
import tech.sangdang.lmscoreapi.generated.model.ClassroomSessionResponse;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomSession;

@Mapper(componentModel = "spring")
public interface ClassroomSessionMapper extends QueryMapper<ClassroomSessionFilter> {

  ClassroomSessionResponse toResponse(ClassroomSession session);

  // Kept for filter/query paths that still stringify times; response fields are LocalTime.
  default String map(LocalTime value) {
    return value == null ? null : value.format(DateTimeFormatter.ISO_LOCAL_TIME);
  }
}
