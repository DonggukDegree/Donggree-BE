package com.donggree.transcript.internal.application;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.curriculum.StudentTrack;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.transcript.event.ReportDepartmentChangedEvent;
import com.donggree.transcript.internal.application.exception.TranscriptErrorCode;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 성적표의 원래 학과를 그대로 두고, 졸업 요건을 확인할 학과만 바꾼다. */
@Service
@RequiredArgsConstructor
public class ReportDepartmentService {

    private final TranscriptRepository transcriptRepository;
    private final CurriculumLookupService curriculumLookupService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 학생의 교육과정 적용년도에 맞는 졸업 요건이 있는 학과. 복수전공 중인 학과는 뺀다.
     * 성적표의 원래 학과는 성적표에 적힌 과정을 따르므로 과정을 고르게 하지 않는다.
     */
    @Transactional(readOnly = true)
    public List<DepartmentView> findSelectable(Long memberId) {
        return selectable(findTranscript(memberId));
    }

    /**
     * 졸업 요건을 확인할 학과와 과정을 바꾼다. 지금 기준과 같으면 아무것도 바꾸지 않는다.
     *
     * @param departmentId 새 학과. null이거나 성적표의 원래 학과면 되돌린다
     * @param track 심화과정과 일반과정을 나누는 학과에서 고른 과정. 나누지 않는 학과면 null
     */
    @Transactional
    public void change(Long memberId, Long departmentId, StudentTrack track) {
        Transcript transcript = findTranscript(memberId);
        if (departmentId == null || departmentId.equals(transcript.getDepartmentId())) {
            if (transcript.getReportDepartmentId() == null) return;
            transcript.restoreDepartment();
        } else {
            if (selectable(transcript).stream()
                    .noneMatch(department -> department.id().equals(departmentId) && department.offers(track))) {
                throw new GeneralException(TranscriptErrorCode.REPORT_DEPARTMENT_NOT_AVAILABLE);
            }
            if (departmentId.equals(transcript.getReportDepartmentId()) && track == transcript.getReportTrack()) return;
            transcript.changeReportDepartment(departmentId, track);
        }
        eventPublisher.publishEvent(new ReportDepartmentChangedEvent(
                memberId,
                transcript.getEffectiveDepartmentId(),
                StudentTrack.of(transcript.isEffectiveEngineeringCertified())));
    }

    private List<DepartmentView> selectable(Transcript transcript) {
        return curriculumLookupService.findDepartmentsWithRequirementSet(transcript.getAdmissionYear()).stream()
                .filter(department -> !department.id().equals(transcript.getDualMajor1Id())
                        && !department.id().equals(transcript.getDualMajor2Id()))
                .map(department -> department.id().equals(transcript.getDepartmentId())
                        ? new DepartmentView(department.id(), department.collegeName(), department.departmentName())
                        : department)
                .toList();
    }

    private Transcript findTranscript(Long memberId) {
        return transcriptRepository
                .findByMemberId(memberId)
                .orElseThrow(() -> new GeneralException(TranscriptErrorCode.TRANSCRIPT_NOT_FOUND));
    }
}
