package com.donggree.transcript.internal.application;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.transcript.event.ReportDepartmentChangedEvent;
import com.donggree.transcript.internal.application.exception.TranscriptErrorCode;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import java.util.List;
import java.util.Objects;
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

    /** 학생의 교육과정 적용년도와 과정에 맞는 졸업 요건이 있는 학과. 복수전공 중인 학과는 뺀다. */
    @Transactional(readOnly = true)
    public List<DepartmentView> findSelectable(Long memberId) {
        return selectable(findTranscript(memberId));
    }

    /**
     * 졸업 요건을 확인할 학과를 바꾼다. 지금 기준 학과와 같으면 아무것도 바꾸지 않는다.
     *
     * @param departmentId 새 학과. null이거나 성적표의 원래 학과면 되돌린다
     */
    @Transactional
    public void change(Long memberId, Long departmentId) {
        Transcript transcript = findTranscript(memberId);
        Long before = transcript.getReportDepartmentId();
        boolean restore = departmentId == null || departmentId.equals(transcript.getDepartmentId());
        if (!restore
                && selectable(transcript).stream()
                        .noneMatch(department -> department.id().equals(departmentId))) {
            throw new GeneralException(TranscriptErrorCode.REPORT_DEPARTMENT_NOT_AVAILABLE);
        }
        if (Objects.equals(before, restore ? null : departmentId)) return;

        if (restore) transcript.restoreDepartment();
        else transcript.changeReportDepartment(departmentId);
        eventPublisher.publishEvent(new ReportDepartmentChangedEvent(memberId, transcript.getEffectiveDepartmentId()));
    }

    private List<DepartmentView> selectable(Transcript transcript) {
        return curriculumLookupService
                .findDepartmentsWithRequirementSet(transcript.getAdmissionYear(), transcript.isEngineeringCertified())
                .stream()
                .filter(department -> !department.id().equals(transcript.getDualMajor1Id())
                        && !department.id().equals(transcript.getDualMajor2Id()))
                .toList();
    }

    private Transcript findTranscript(Long memberId) {
        return transcriptRepository
                .findByMemberId(memberId)
                .orElseThrow(() -> new GeneralException(TranscriptErrorCode.TRANSCRIPT_NOT_FOUND));
    }
}
