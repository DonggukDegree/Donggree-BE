package com.donggree.transcript.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.transcript.event.ReportDepartmentChangedEvent;
import com.donggree.transcript.internal.application.exception.TranscriptErrorCode;
import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptCreateData;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class ReportDepartmentServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long ORIGINAL = 100L;
    private static final Long DUAL = 150L;
    private static final Long OTHER = 200L;

    private final TranscriptRepository transcripts = mock(TranscriptRepository.class);
    private final CurriculumLookupService curriculum = mock(CurriculumLookupService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ReportDepartmentService service = new ReportDepartmentService(transcripts, curriculum, events);

    private Transcript transcript;

    @BeforeEach
    void setUp() {
        transcript = Transcript.create(new TranscriptCreateData(
                MEMBER_ID,
                "{}",
                2023,
                "재학",
                "단일",
                ORIGINAL,
                null,
                null,
                DUAL,
                null,
                3,
                BigDecimal.ONE,
                1,
                null,
                true,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false));
        transcript.addCourseRecord("2023-1", "전공", null, "MAJ0001", "전공", 3, Grade.A_ZERO, false);
        given(transcripts.findByMemberId(MEMBER_ID)).willReturn(Optional.of(transcript));
        given(curriculum.findDepartmentsWithRequirementSet(2023, true))
                .willReturn(List.of(department(ORIGINAL), department(DUAL), department(OTHER)));
    }

    @Test
    void 학생의_년도와_과정에_맞는_학과를_주되_복수전공은_뺀다() {
        assertThat(service.findSelectable(MEMBER_ID))
                .extracting(DepartmentView::id)
                .containsExactly(ORIGINAL, OTHER);
    }

    @Test
    void 학과를_바꾸거나_되돌릴_때만_이벤트를_발행한다() {
        service.change(MEMBER_ID, ORIGINAL);
        service.change(MEMBER_ID, null);
        verify(events, never()).publishEvent(any(Object.class));

        service.change(MEMBER_ID, OTHER);
        assertThat(transcript.getEffectiveDepartmentId()).isEqualTo(OTHER);
        service.change(MEMBER_ID, OTHER);
        verify(events, times(1)).publishEvent(new ReportDepartmentChangedEvent(MEMBER_ID, OTHER));

        service.change(MEMBER_ID, ORIGINAL);
        assertThat(transcript.getReportDepartmentId()).isNull();
        assertThat(transcript.getCourseRecords().getFirst().getCourseTypeName()).isEqualTo("전공");
        verify(events, times(1)).publishEvent(new ReportDepartmentChangedEvent(MEMBER_ID, ORIGINAL));
    }

    @Test
    void 졸업_요건이_없거나_복수전공_중인_학과는_고를_수_없다() {
        for (Long departmentId : List.of(DUAL, 999L)) {
            assertThatThrownBy(() -> service.change(MEMBER_ID, departmentId))
                    .isInstanceOfSatisfying(GeneralException.class, ex -> assertThat(ex.getCode())
                            .isEqualTo(TranscriptErrorCode.REPORT_DEPARTMENT_NOT_AVAILABLE));
        }
        assertThat(transcript.getReportDepartmentId()).isNull();
    }

    private static DepartmentView department(Long id) {
        return new DepartmentView(id, "대학", "학과" + id);
    }
}
