package tech.sangdang.lmscoreapi.modules.management.app.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.sangdang.lmscoreapi.common.exception.ObjectNotFoundException;
import tech.sangdang.lmscoreapi.common.querying.BaseQuery;
import tech.sangdang.lmscoreapi.common.querying.Operators;
import tech.sangdang.lmscoreapi.common.querying.QueryFilterConditions;
import tech.sangdang.lmscoreapi.common.security.CurrentUser;
import tech.sangdang.lmscoreapi.generated.model.ClassroomInvoiceFilter;
import tech.sangdang.lmscoreapi.generated.model.ClassroomInvoiceResponse;
import tech.sangdang.lmscoreapi.generated.model.CompleteClassroomInvoiceCommand;
import tech.sangdang.lmscoreapi.generated.model.CreateClassroomInvoiceAdhocCommand;
import tech.sangdang.lmscoreapi.generated.model.CreateClassroomInvoiceAdhocLineCommand;
import tech.sangdang.lmscoreapi.generated.model.UpdateClassroomInvoiceCommand;
import tech.sangdang.lmscoreapi.modules.account.dom.AccountProfile;
import tech.sangdang.lmscoreapi.modules.account.dom.repository.AccountProfileRepository;
import tech.sangdang.lmscoreapi.modules.management.app.ClassroomInvoiceService;
import tech.sangdang.lmscoreapi.modules.management.app.mappers.ClassroomInvoiceMapper;
import tech.sangdang.lmscoreapi.modules.management.dom.*;
import tech.sangdang.lmscoreapi.modules.management.dom.repository.ClassroomInvoiceRepository;
import tech.sangdang.lmscoreapi.modules.management.dom.repository.ClassroomMemberRepository;
import tech.sangdang.lmscoreapi.modules.management.dom.repository.ClassroomRepository;

@Service
@RequiredArgsConstructor
public class ClassroomInvoiceServiceImpl implements ClassroomInvoiceService {

  private final ClassroomRepository classroomRepository;
  private final ClassroomMemberRepository classroomMemberRepository;
  private final ClassroomInvoiceRepository classroomInvoiceRepository;
  private final AccountProfileRepository accountProfileRepository;
  private final ClassroomInvoiceMapper classroomInvoiceMapper;

  @Override
  @Transactional
  public ClassroomInvoiceResponse createAdhocInvoice(
      UUID classroomId, CreateClassroomInvoiceAdhocCommand command) {
    requireMemberInClassroom(classroomId, command.getMemberId());

    // Cross-aggregate denorm: snapshot creator from account profile (ADHOC only).
    String cognitoSub = CurrentUser.requireCognitoSub();
    AccountProfile creator =
        accountProfileRepository
            .findByCognitoSub(cognitoSub)
            .orElseThrow(() -> ObjectNotFoundException.of(AccountProfile.class, cognitoSub));

    Set<ClassroomInvoiceLine> lines = mapLines(command.getLines());

    ClassroomInvoice invoice =
        ClassroomInvoice.ofAdhoc(
            classroomId,
            command.getMemberId(),
            lines,
            command.getNote(),
            creator.getId(),
            // FQCN: generated.model also has CreatorDetails
            tech.sangdang.lmscoreapi.modules.management.dom.CreatorDetails.from(creator));
    return classroomInvoiceMapper.toResponse(classroomInvoiceRepository.insert(invoice));
  }

  @Override
  @Transactional(readOnly = true)
  public List<ClassroomInvoiceResponse> queryInvoices(
      UUID classroomId, ClassroomInvoiceFilter filter) {
    classroomRepository
        .findById(classroomId)
        .orElseThrow(() -> ObjectNotFoundException.of(Classroom.class, classroomId));

    BaseQuery query = classroomInvoiceMapper.toBaseQuery(filter);
    List<QueryFilterConditions> filters =
        query.getFilters() == null ? new ArrayList<>() : new ArrayList<>(query.getFilters());

    // scope query to this classroom; optional memberId comes from the client filter
    filters.add(
        QueryFilterConditions.of(
            ClassroomInvoice.Fields.classroomId, Operators.EQUAL, classroomId.toString()));
    query.setFilters(filters);

    return classroomInvoiceRepository.query(query).map(classroomInvoiceMapper::toResponse).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public ClassroomInvoiceResponse getInvoiceById(UUID classroomId, UUID invoiceId) {
    return classroomInvoiceMapper.toResponse(requireInvoiceInClassroom(classroomId, invoiceId));
  }

  @Override
  @Transactional
  public ClassroomInvoiceResponse updateInvoice(
      UUID classroomId, UUID invoiceId, UpdateClassroomInvoiceCommand command) {
    ClassroomInvoice invoice = requireInvoiceInClassroom(classroomId, invoiceId);
    Set<ClassroomInvoiceLine> lines = mapLines(command.getLines());
    // null note from omitted property keeps existing note in domain
    invoice.replaceDraftLines(lines, command.getNote());
    return classroomInvoiceMapper.toResponse(classroomInvoiceRepository.update(invoice));
  }

  @Override
  @Transactional
  public ClassroomInvoiceResponse approveInvoice(UUID classroomId, UUID invoiceId) {
    ClassroomInvoice invoice = requireInvoiceInClassroom(classroomId, invoiceId);
    invoice.approve();
    return classroomInvoiceMapper.toResponse(classroomInvoiceRepository.update(invoice));
  }

  @Override
  @Transactional
  public ClassroomInvoiceResponse completeInvoice(
      UUID classroomId, UUID invoiceId, CompleteClassroomInvoiceCommand command) {
    ClassroomInvoice invoice = requireInvoiceInClassroom(classroomId, invoiceId);
    // paidAt is server time, same as approvedAt — clients do not send it
    invoice.complete(
        command.getPaidAmount(),
        ClassroomInvoicePaymentMethod.valueOf(command.getPaymentMethod().getValue()),
        command.getPaymentReference(),
        command.getPaymentNote());
    return classroomInvoiceMapper.toResponse(classroomInvoiceRepository.update(invoice));
  }

  @Override
  @Transactional
  public ClassroomInvoiceResponse cancelInvoice(UUID classroomId, UUID invoiceId) {
    ClassroomInvoice invoice = requireInvoiceInClassroom(classroomId, invoiceId);
    invoice.cancel();
    return classroomInvoiceMapper.toResponse(classroomInvoiceRepository.update(invoice));
  }

  private static Set<ClassroomInvoiceLine> mapLines(
      List<CreateClassroomInvoiceAdhocLineCommand> lines) {
    return lines.stream()
        .map(
            line ->
                ClassroomInvoiceLine.of(
                    ClassroomInvoiceLineKind.valueOf(line.getKind().getValue()),
                    line.getDescription(),
                    line.getUnitPrice(),
                    line.getQuantity()))
        .collect(Collectors.toSet());
  }

  /** Active members only — adhoc invoice create must not target REMOVED rows. */
  private ClassroomMember requireMemberInClassroom(UUID classroomId, UUID memberId) {
    ClassroomMember member =
        classroomMemberRepository
            .findById(memberId)
            .orElseThrow(() -> ObjectNotFoundException.of(ClassroomMember.class, memberId));
    if (!classroomId.equals(member.getClassroomId()) || !member.isActive()) {
      throw ObjectNotFoundException.of(ClassroomMember.class, memberId);
    }
    return member;
  }

  private ClassroomInvoice requireInvoiceInClassroom(UUID classroomId, UUID invoiceId) {
    ClassroomInvoice invoice =
        classroomInvoiceRepository
            .findById(invoiceId)
            .orElseThrow(() -> ObjectNotFoundException.of(ClassroomInvoice.class, invoiceId));

    if (!classroomId.equals(invoice.getClassroomId())) {
      throw ObjectNotFoundException.of(ClassroomInvoice.class, invoiceId);
    }
    return invoice;
  }
}
