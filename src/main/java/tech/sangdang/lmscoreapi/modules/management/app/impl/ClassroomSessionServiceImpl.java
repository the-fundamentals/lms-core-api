package tech.sangdang.lmscoreapi.modules.management.app.impl;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.sangdang.lmscoreapi.common.exception.ConflictException;
import tech.sangdang.lmscoreapi.common.exception.GenericBadRequestException;
import tech.sangdang.lmscoreapi.common.exception.ObjectNotFoundException;
import tech.sangdang.lmscoreapi.common.querying.BaseQuery;
import tech.sangdang.lmscoreapi.common.querying.Operators;
import tech.sangdang.lmscoreapi.common.querying.QueryFilterConditions;
import tech.sangdang.lmscoreapi.common.security.CurrentUser;
import tech.sangdang.lmscoreapi.generated.model.*;
import tech.sangdang.lmscoreapi.modules.account.dom.AccountProfile;
import tech.sangdang.lmscoreapi.modules.account.dom.repository.AccountProfileRepository;
import tech.sangdang.lmscoreapi.modules.management.app.ClassroomSessionService;
import tech.sangdang.lmscoreapi.modules.management.app.mappers.ClassroomSessionAttendanceMapper;
import tech.sangdang.lmscoreapi.modules.management.app.mappers.ClassroomSessionMapper;
import tech.sangdang.lmscoreapi.modules.management.app.useCase.SessionGeneration.ClassroomSessionGenerationService;
import tech.sangdang.lmscoreapi.modules.management.dom.*;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomSessionAttendanceStatus;
import tech.sangdang.lmscoreapi.modules.management.dom.ClassroomSessionCancelCause;
import tech.sangdang.lmscoreapi.modules.management.dom.repository.*;

@Service
@RequiredArgsConstructor
public class ClassroomSessionServiceImpl implements ClassroomSessionService {

  private final ClassroomRepository classroomRepository;
  private final ClassroomSessionRepository classroomSessionRepository;
  private final ClassroomMemberRepository classroomMemberRepository;
  private final ClassroomSessionAttendanceRepository classroomSessionAttendanceRepository;
  private final AccountProfileRepository accountProfileRepository;
  private final ClassroomSessionMapper classroomSessionMapper;
  private final ClassroomSessionAttendanceMapper classroomSessionAttendanceMapper;
  private final ClassroomSessionGenerationService classroomSessionGenerationService;

  @Override
  @Transactional
  public ClassroomSessionResponse createClassroomSessionAdhoc(
      UUID classroomId, CreateClassroomSessionAdhocCommand command) {
    // check classroom exists
    classroomRepository
        .findById(classroomId)
        .orElseThrow(() -> ObjectNotFoundException.of(Classroom.class, classroomId));

    // Cross-aggregate denorm: snapshot creator from account profile (not @CreatedBy — ADHOC only).
    String cognitoSub = CurrentUser.requireCognitoSub();
    AccountProfile creator =
        accountProfileRepository
            .findByCognitoSub(cognitoSub)
            .orElseThrow(() -> ObjectNotFoundException.of(AccountProfile.class, cognitoSub));

    ClassroomSession session =
        ClassroomSession.fromAdhoc(
            command.getSessionDate(),
            command.getStartTime(),
            command.getEndTime(),
            classroomId,
            command.getName(),
            command.getDescription(),
            creator.getId(),
            // FQCN: generated.model also has CreatorDetails
            tech.sangdang.lmscoreapi.modules.management.dom.CreatorDetails.from(creator));
    return classroomSessionMapper.toResponse(classroomSessionRepository.insert(session));
  }

  @Override
  @Transactional(readOnly = true)
  public ClassroomSessionResponse getClassroomSessionById(UUID classroomId, UUID sessionId) {
    return classroomSessionMapper.toResponse(requireSessionInClassroom(classroomId, sessionId));
  }

  @Override
  @Transactional
  public ClassroomSessionResponse updateClassroomSession(
      UUID classroomId, UUID sessionId, UpdateClassroomSessionCommand command) {
    ClassroomSession session = requireSessionInClassroom(classroomId, sessionId);
    session.updateDetails(
        command.getName(),
        command.getDescription(),
        command.getSessionDate(),
        command.getStartTime(),
        command.getEndTime());
    return classroomSessionMapper.toResponse(classroomSessionRepository.update(session));
  }

  @Override
  @Transactional
  public ClassroomSessionResponse completeClassroomSession(UUID classroomId, UUID sessionId) {
    ClassroomSession session = requireSessionInClassroom(classroomId, sessionId);
    session.complete();
    return classroomSessionMapper.toResponse(classroomSessionRepository.update(session));
  }

  @Override
  @Transactional
  public ClassroomSessionResponse manuallyCancelClassroomSession(UUID classroomId, UUID sessionId) {
    ClassroomSession session = requireSessionInClassroom(classroomId, sessionId);
    // Domain enum — generated.model.* also has ClassroomSessionCancelCause
    session.cancel(ClassroomSessionCancelCause.MANUAL);
    return classroomSessionMapper.toResponse(classroomSessionRepository.update(session));
  }

  @Override
  @Transactional
  public List<ClassroomSessionResponse> queryClassroomSessions(
      UUID classroomId, ClassroomSessionFilter filter) {
    // check classroom exists
    classroomRepository
        .findById(classroomId)
        .orElseThrow(() -> ObjectNotFoundException.of(Classroom.class, classroomId));

    BaseQuery query = classroomSessionMapper.toBaseQuery(filter);
    List<QueryFilterConditions> filters =
        query.getFilters() == null ? new ArrayList<>() : new ArrayList<>(query.getFilters());

    // PATCHWORK: query also generates missing schedule sessions for the requested date window.
    // Will be updated in the future. Not read-only because generation writes.
    maybeGenerateSessionsForDateWindow(classroomId, filter);

    // scope query to this classroom
    filters.add(
        QueryFilterConditions.of(
            ClassroomSession.Fields.classroomId, Operators.EQUAL, classroomId.toString()));
    query.setFilters(filters);

    return classroomSessionRepository.query(query).map(classroomSessionMapper::toResponse).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<ClassroomSessionAttendanceResponse> queryClassroomSessionAttendancesByMember(
      UUID classroomId, UUID memberId, ClassroomSessionAttendanceFilter filter) {
    // check classroom exists
    classroomRepository
        .findById(classroomId)
        .orElseThrow(() -> ObjectNotFoundException.of(Classroom.class, classroomId));
    // check member exists in classroom
    requireMemberInClassroom(classroomId, memberId);

    BaseQuery query = classroomSessionAttendanceMapper.toBaseQuery(filter);
    List<QueryFilterConditions> filters =
        query.getFilters() == null ? new ArrayList<>() : new ArrayList<>(query.getFilters());

    // scope query to this member
    filters.add(
        QueryFilterConditions.of(
            ClassroomSessionAttendance.Fields.classroomMemberId,
            Operators.EQUAL,
            memberId.toString()));
    query.setFilters(filters);

    return classroomSessionAttendanceRepository
        .query(query)
        .map(classroomSessionAttendanceMapper::toResponse)
        .toList();
  }

  @Override
  @Transactional
  public List<ClassroomSessionAttendanceResponse> createClassroomSessionAttendances(
      UUID classroomId, UUID sessionId, CreateClassroomSessionAttendancesCommand command) {
    // check session exists in classroom
    ClassroomSession session = requireSessionInClassroom(classroomId, sessionId);
    session.requireCanBeUpdated();
    List<CreateClassroomSessionAttendanceCommand> items = command.getAttendances();

    // reject duplicate member ids in request
    Set<UUID> seenMemberIds = new HashSet<>();
    List<UUID> memberIds = new ArrayList<>(items.size());
    for (CreateClassroomSessionAttendanceCommand item : items) {
      UUID memberId = item.getClassroomMemberId();
      if (!seenMemberIds.add(memberId)) {
        throw GenericBadRequestException.of(
            "DUPLICATE_CLASSROOM_MEMBER_ID",
            "Duplicate classroom member id in request: " + memberId);
      }
      memberIds.add(memberId);
    }

    // check member ids exist in the classroom and are still active
    Map<UUID, ClassroomMember> membersById =
        classroomMemberRepository.findAllById(memberIds).stream()
            .collect(Collectors.toMap(ClassroomMember::getId, Function.identity()));
    for (UUID memberId : memberIds) {
      ClassroomMember member = membersById.get(memberId);
      if (member == null || !classroomId.equals(member.getClassroomId()) || !member.isActive()) {
        throw ObjectNotFoundException.of(ClassroomMember.class, memberId);
      }
    }

    // reject members that already have attendance in this session
    Map<UUID, ClassroomSessionAttendance> existingByMemberId =
        classroomSessionAttendanceRepository
            .findBySessionIdAndClassroomMemberIdIn(session.getId(), memberIds)
            .stream()
            .collect(
                Collectors.toMap(
                    ClassroomSessionAttendance::getClassroomMemberId, Function.identity()));
    for (UUID memberId : memberIds) {
      if (existingByMemberId.containsKey(memberId)) {
        throw ConflictException.of(
            "CLASSROOM_SESSION_ATTENDANCE_ALREADY_EXISTS",
            "Attendance already exists for member in session: " + memberId);
      }
    }

    // insert attendance records
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    List<ClassroomSessionAttendance> toInsert = new ArrayList<>(items.size());
    for (CreateClassroomSessionAttendanceCommand item : items) {
      OffsetDateTime attendanceDate =
          item.getAttendanceDate() != null ? item.getAttendanceDate() : now;
      toInsert.add(
          new ClassroomSessionAttendance()
              .setSessionId(session.getId())
              .setClassroomMemberId(item.getClassroomMemberId())
              .setAttendanceDate(attendanceDate)
              .setStatus(ClassroomSessionAttendanceStatus.valueOf(item.getStatus().getValue())));
    }

    Map<UUID, ClassroomSessionAttendance> savedByMemberId =
        classroomSessionAttendanceRepository.insertAll(toInsert).stream()
            .collect(
                Collectors.toMap(
                    ClassroomSessionAttendance::getClassroomMemberId, Function.identity()));

    // return in request order
    return items.stream()
        .map(item -> savedByMemberId.get(item.getClassroomMemberId()))
        .map(classroomSessionAttendanceMapper::toResponse)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<ClassroomSessionAttendanceResponse> getClassroomSessionAttendances(
      UUID classroomId, UUID sessionId) {
    // check session exists in classroom
    ClassroomSession session = requireSessionInClassroom(classroomId, sessionId);

    return classroomSessionAttendanceRepository.findBySessionId(session.getId()).stream()
        .map(classroomSessionAttendanceMapper::toResponse)
        .toList();
  }

  @Override
  @Transactional
  public ClassroomSessionAttendanceResponse updateClassroomSessionAttendance(
      UUID classroomId,
      UUID sessionId,
      UUID attendanceId,
      UpdateClassroomSessionAttendanceCommand command) {
    // check session exists in classroom
    ClassroomSession session = requireSessionInClassroom(classroomId, sessionId);
    session.requireCanBeUpdated();

    // check attendance exists on this session
    ClassroomSessionAttendance attendance = requireAttendanceOnSession(sessionId, attendanceId);

    // update attendance status only
    attendance.setStatus(ClassroomSessionAttendanceStatus.valueOf(command.getStatus().getValue()));
    return classroomSessionAttendanceMapper.toResponse(
        classroomSessionAttendanceRepository.update(attendance));
  }

  @Override
  @Transactional
  public void deleteClassroomSessionAttendance(
      UUID classroomId, UUID sessionId, UUID attendanceId) {
    // check session exists in classroom
    ClassroomSession session = requireSessionInClassroom(classroomId, sessionId);
    session.requireCanBeUpdated();

    // check attendance exists on this session
    requireAttendanceOnSession(sessionId, attendanceId);

    classroomSessionAttendanceRepository.deleteById(attendanceId);
  }

  private ClassroomSession requireSessionInClassroom(UUID classroomId, UUID sessionId) {
    ClassroomSession session =
        classroomSessionRepository
            .findById(sessionId)
            .orElseThrow(() -> ObjectNotFoundException.of(ClassroomSession.class, sessionId));

    if (!classroomId.equals(session.getClassroomId())) {
      throw ObjectNotFoundException.of(ClassroomSession.class, sessionId);
    }
    return session;
  }

  private ClassroomSessionAttendance requireAttendanceOnSession(UUID sessionId, UUID attendanceId) {
    ClassroomSessionAttendance attendance =
        classroomSessionAttendanceRepository
            .findById(attendanceId)
            .orElseThrow(
                () -> ObjectNotFoundException.of(ClassroomSessionAttendance.class, attendanceId));

    if (!sessionId.equals(attendance.getSessionId())) {
      throw ObjectNotFoundException.of(ClassroomSessionAttendance.class, attendanceId);
    }
    return attendance;
  }

  private ClassroomMember requireMemberInClassroom(UUID classroomId, UUID memberId) {
    ClassroomMember member =
        classroomMemberRepository
            .findById(memberId)
            .orElseThrow(() -> ObjectNotFoundException.of(ClassroomMember.class, memberId));

    if (!classroomId.equals(member.getClassroomId())) {
      throw ObjectNotFoundException.of(ClassroomMember.class, memberId);
    }
    return member;
  }

  // PATCHWORK: infers an inclusive generation window from sessionDate gte/gt + lte/lt on the
  // API filter (BaseQuery mapping currently drops filters). gt/lt treated as inclusive.
  // Will be updated in the future.
  private void maybeGenerateSessionsForDateWindow(UUID classroomId, ClassroomSessionFilter filter) {
    if (filter == null || filter.getFilters() == null) {
      return;
    }
    LocalDate startDate = null;
    LocalDate endDate = null;
    for (ClassroomSessionFilterFiltersInner condition : filter.getFilters()) {
      if (condition == null
          || !"sessionDate".equals(condition.getField())
          || condition.getOperator() == null) {
        continue;
      }
      LocalDate parsed;
      try {
        parsed = LocalDate.parse(condition.getValue());
      } catch (DateTimeParseException ignored) {
        continue;
      }
      switch (condition.getOperator()) {
        case Operators.GREATER_OR_EQUAL, Operators.GREATER_THAN -> startDate = parsed;
        case Operators.LESS_OR_EQUAL, Operators.LESS_THAN -> endDate = parsed;
        default -> {}
      }
    }
    if (startDate != null && endDate != null) {
      classroomSessionGenerationService.generateSessionsForClassroom(
          classroomId, startDate, endDate);
    }
  }
}
