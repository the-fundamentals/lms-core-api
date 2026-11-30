package tech.sangdang.lmscoreapi.modules.management.app.mappers;

import org.mapstruct.Mapper;
import tech.sangdang.lmscoreapi.common.querying.QueryMapper;
import tech.sangdang.lmscoreapi.generated.model.ClassroomSessionAttendanceFilter;
import tech.sangdang.lmscoreapi.generated.model.ClassroomSessionAttendanceResponse;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomSessionAttendance;

@Mapper(componentModel = "spring")
public interface ClassroomSessionAttendanceMapper
    extends QueryMapper<ClassroomSessionAttendanceFilter> {

  ClassroomSessionAttendanceResponse toResponse(ClassroomSessionAttendance attendance);
}
