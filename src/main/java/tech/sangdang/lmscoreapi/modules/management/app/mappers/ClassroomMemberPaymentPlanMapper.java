package tech.sangdang.lmscoreapi.modules.management.app.mappers;

import org.mapstruct.Mapper;
import tech.sangdang.lmscoreapi.generated.model.ClassroomMemberPaymentPlanResponse;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomMemberPaymentPlan;

@Mapper(componentModel = "spring")
public interface ClassroomMemberPaymentPlanMapper {

  ClassroomMemberPaymentPlanResponse toResponse(ClassroomMemberPaymentPlan plan);
}
