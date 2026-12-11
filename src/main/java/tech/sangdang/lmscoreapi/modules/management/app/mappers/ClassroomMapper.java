package tech.sangdang.lmscoreapi.modules.management.app.mappers;

import org.mapstruct.Mapper;
import tech.sangdang.lmscoreapi.common.querying.QueryMapper;
import tech.sangdang.lmscoreapi.generated.model.ClassroomFilter;
import tech.sangdang.lmscoreapi.generated.model.ClassroomResponse;
import tech.sangdang.lmscoreapi.modules.management.dom.Classroom;

@Mapper(componentModel = "spring")
public interface ClassroomMapper extends QueryMapper<ClassroomFilter> {

  ClassroomResponse toResponse(Classroom classroom);
}
