package tech.sangdang.lmscoreapi.modules.management.app.mappers;

import org.mapstruct.Mapper;
import tech.sangdang.lmscoreapi.generated.model.ClassroomMemberResponse;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomMember;

@Mapper(componentModel = "spring")
public interface ClassroomMemberMapper {

  ClassroomMemberResponse toResponse(ClassroomMember member);
}
