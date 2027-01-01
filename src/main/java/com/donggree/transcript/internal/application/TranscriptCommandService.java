package com.donggree.transcript.internal.application;

import com.donggree.curriculum.StudentTrack;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.transcript.event.ReportDepartmentChangedEvent;
import com.donggree.transcript.internal.application.command.CourseRecordCreateCommand;
import com.donggree.transcript.internal.application.command.CourseRecordUpdateCommand;
import com.donggree.transcript.internal.application.command.ParsedTranscriptData;
import com.donggree.transcript.internal.application.command.TranscriptCreateResult;
import com.donggree.transcript.internal.application.command.TranscriptParseResult;
import com.donggree.transcript.internal.application.command.TranscriptUpdateResult;
import com.donggree.transcript.internal.application.exception.TranscriptErrorCode;
import com.donggree.transcript.internal.application.pdf.TranscriptPdfReader;
import com.donggree.transcript.internal.application.query.TranscriptRecordGrouper;
import com.donggree.transcript.internal.domain.transcript.CourseRecordEdit;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptCreateData;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import com.donggree.user.UserIdentityService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PDF 업로드 및 성적표 변경(Command)을 담당하는 응용 서비스.
 * 트랜잭션 경계와 도메인 객체 조립만 담당한다.
 * 커리큘럼 모듈 의존(ID 조회/이름 해소)은 컨트롤러에서 처리한 뒤 이 서비스에 전달한다.
 */
@Service
@RequiredArgsConstructor
public class TranscriptCommandService {

    private final TranscriptRepository transcriptRepository;
    private final TranscriptPdfReader pdfReader;
    private final UserIdentityService memberIdentityService;
    private final ApplicationEventPublisher eventPublisher;

    /** 일반 업로드와 관리자 미리보기의 동일한 파싱·변환 경로를 사용한다. */
    public TranscriptParseResult parseTranscript(byte[] pdfBytes) {
        return pdfReader.parseTranscript(pdfBytes);
    }

    public TranscriptCreateData buildCreateData(
            Long memberId,
            String rawDataJson,
            ParsedTranscriptData parsedData,
            Long deptId,
            Long sub1Id,
            Long sub2Id,
            Long dual1Id,
            Long dual2Id) {
        return pdfReader.buildCreateData(memberId, rawDataJson, parsedData, deptId, sub1Id, sub2Id, dual1Id, dual2Id);
    }

    /**
     * 사전 resolve된 데이터로 Transcript를 생성하고 저장한다.
     * 기존 성적표가 있으면 소프트 삭제 후 새로 생성한다.
     *
     * @param createData    메타 정보 및 resolve된 학과 ID
     * @param courses       resolve된 과목 ID와 영역 ID를 포함한 수강 이력 목록
     * @return 총취득학점과 수강 이력 학점 합, 그 차이를 담은 등록 결과
     */
    @Transactional
    public TranscriptCreateResult createTranscript(
            TranscriptCreateData createData,
            List<CourseRecordCreateCommand> courses,
            String pdfStudentId,
            String pdfName) {
        Optional<Transcript> previous = transcriptRepository.findByMemberId(createData.memberId());
        previous.ifPresent(existing -> {
            existing.markAsDeleted(LocalDateTime.now());
            transcriptRepository.flush();
        });

        Transcript transcript = Transcript.create(createData);

        for (CourseRecordCreateCommand course : courses) {
            transcript.addCourseRecord(
                    course.semester(),
                    course.courseTypeName(),
                    course.areaName(),
                    course.courseCode(),
                    course.courseName(),
                    course.credits(),
                    course.grade(),
                    course.retake());
        }

        Transcript saved = transcriptRepository.save(transcript);
        memberIdentityService.verifyIdentityIfMatch(createData.memberId(), pdfStudentId, pdfName);

        // 새 성적표는 원래 학과로 판정한다. 직접 바꿨던 학과나 이전 성적표의 학과와 다르면 알린다.
        Long departmentId = saved.getEffectiveDepartmentId();
        if (previous.isEmpty() || !Objects.equals(previous.get().getEffectiveDepartmentId(), departmentId)) {
            eventPublisher.publishEvent(new ReportDepartmentChangedEvent(
                    createData.memberId(), departmentId, StudentTrack.of(saved.isEffectiveEngineeringCertified())));
        }

        // recordedCredits()와 creditGap()을 따로 호출하면 학점 합산 스트림이 중복 수행되므로 한 번만 계산해 재사용한다.
        int recordedCredits = saved.recordedCredits();
        return new TranscriptCreateResult(
                saved.getTotalCredits(), recordedCredits, saved.getTotalCredits() - recordedCredits);
    }

    @Transactional
    public TranscriptUpdateResult updateCourseRecords(Long memberId, CourseRecordUpdateCommand command) {
        Transcript transcript = transcriptRepository
                .findByMemberId(memberId)
                .orElseThrow(() -> new GeneralException(TranscriptErrorCode.TRANSCRIPT_NOT_FOUND));

        if (command.deletedRecordIds() == null) {
            // 기존 화면만 전체 교체를 허용한다. ID가 있는 요청을 전체 교체로 처리하지 않는다.
            if (command.courses().stream().anyMatch(c -> c.recordId() != null)) {
                throw new GeneralException(TranscriptErrorCode.INVALID_RECORD_SELECTION);
            }
            transcript.replaceCourseRecords(
                    command.courses().stream().map(CourseRecordEdit::data).toList());
        } else {
            try {
                transcript.editCourseRecords(command.courses(), command.deletedRecordIds());
            } catch (Transcript.InvalidRecordSelection e) {
                throw new GeneralException(TranscriptErrorCode.INVALID_RECORD_SELECTION, e, "course_validation");
            }
        }
        transcriptRepository.saveAndFlush(transcript);

        return new TranscriptUpdateResult(
                transcript.getTotalCredits(), transcript.getGpa(), TranscriptRecordGrouper.groupBySemester(transcript));
    }
}
