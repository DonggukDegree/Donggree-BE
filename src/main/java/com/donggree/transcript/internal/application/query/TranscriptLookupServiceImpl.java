package com.donggree.transcript.internal.application.query;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.transcript.TranscriptLookupService;
import com.donggree.transcript.TranscriptView;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TranscriptLookupServiceImpl implements TranscriptLookupService {
    private final TranscriptRepository transcriptRepository;
    private final TranscriptViewMapper viewMapper;
    private final CurriculumLookupService curriculumLookupService;

    @Override
    public Optional<TranscriptView> findById(Long transcriptId) {
        return transcriptRepository.findWithCourseRecordsById(transcriptId).map(this::toView);
    }

    @Override
    public Optional<TranscriptView> findByMemberId(Long memberId) {
        return transcriptRepository.findWithCourseRecordsByMemberId(memberId).map(this::toView);
    }

    /** 성적표의 공학인증심화대상 값은 원래 학과의 것이다. 학생이 고른 학과는 심화과정 요건을 먼저 쓰고, 없으면 일반과정 요건을 쓴다. */
    private TranscriptView toView(Transcript transcript) {
        Long chosen = transcript.getReportDepartmentId();
        if (chosen == null) return viewMapper.toView(transcript);
        boolean advanced = curriculumLookupService
                .findActiveRequirementSet(chosen, transcript.getAdmissionYear(), true)
                .isPresent();
        return viewMapper.toView(transcript, advanced);
    }

    @Override
    public Optional<Integer> findCompletedSemestersByMemberId(Long memberId) {
        return transcriptRepository.findCompletedSemestersByMemberId(memberId);
    }

    @Override
    public java.util.Map<Long, Long> findDepartmentIdsByMemberIds(java.util.Collection<Long> memberIds) {
        var ids =
                memberIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return java.util.Map.of();
        }
        return transcriptRepository.findDepartmentIdsByMemberIds(ids).stream()
                .collect(java.util.stream.Collectors.toMap(
                        row -> (Long) row[0], row -> (Long) row[1], (first, second) -> first));
    }
}
