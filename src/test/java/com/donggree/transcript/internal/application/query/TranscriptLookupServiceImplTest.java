package com.donggree.transcript.internal.application.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.RequirementSetView;
import com.donggree.transcript.CourseRecordView;
import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.transcript.CourseRecord;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TranscriptLookupServiceImplTest {

    private final TranscriptRepository repository = mock(TranscriptRepository.class);
    private final CurriculumLookupService curriculum = mock(CurriculumLookupService.class);
    private final TranscriptLookupServiceImpl service =
            new TranscriptLookupServiceImpl(repository, new TranscriptViewMapper(new ObjectMapper()), curriculum);

    @ParameterizedTest
    @CsvSource({"true,true,true", "false,true,true", "true,false,false", "false,false,false"})
    void 직접_고른_학과는_성적표의_공학인증_여부와_관계없이_심화과정을_먼저_쓴다(boolean certified, boolean hasAdvanced, boolean expected) {
        Transcript transcript = givenTranscript("{}");
        given(transcript.isEngineeringCertified()).willReturn(certified);
        given(transcript.getAdmissionYear()).willReturn(2024);
        given(transcript.getReportDepartmentId()).willReturn(300L);
        given(curriculum.findActiveRequirementSet(300L, 2024, true))
                .willReturn(hasAdvanced ? Optional.of(new RequirementSetView(1L, 300L, 2020, 2025)) : Optional.empty());

        assertThat(service.findByMemberId(1L).orElseThrow().engineeringCertified())
                .isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 학과를_바꾸지_않았으면_성적표의_공학인증_여부를_따른다(boolean certified) {
        Transcript transcript = givenTranscript("{}");
        given(transcript.isEngineeringCertified()).willReturn(certified);
        given(transcript.getReportDepartmentId()).willReturn(null);

        assertThat(service.findByMemberId(1L).orElseThrow().engineeringCertified())
                .isEqualTo(certified);
        verifyNoInteractions(curriculum);
    }

    @Test
    void 저장된_복수1_합격_결과를_주전공과_분리해서_전달한다() {
        Transcript transcript = givenTranscript("{\"meta\":{\"복수1졸업논문심사\":\"합격\"}}");
        given(transcript.isThesisStatus()).willReturn(false);

        var view = service.findByMemberId(1L).orElseThrow();

        assertThat(view.thesisStatus()).isFalse();
        assertThat(view.dualMajor1ThesisStatus()).isTrue();
        assertThat(service.findById(1L).orElseThrow().dualMajor1ThesisStatus()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"meta\":{}}",
                "{\"meta\":{\"복수1졸업논문심사\":null}}",
                "{\"meta\":{\"복수1졸업논문심사\":\"미판정\"}}",
                "{\"meta\":{\"복수1졸업논문심사\":\"불합격\"}}",
                "{\"meta\":{\"졸업논문심사\":\"합격\",\"복수2졸업논문심사\":\"합격\"}}",
                "invalid-json"
            })
    void 복수1의_명시적_합격이_없으면_주전공_합격으로_대체하지_않는다(String rawData) {
        Transcript transcript = givenTranscript(rawData);
        given(transcript.isThesisStatus()).willReturn(true);

        var view = service.findByMemberId(1L).orElseThrow();

        assertThat(view.thesisStatus()).isTrue();
        assertThat(view.dualMajor1ThesisStatus()).isFalse();
    }

    private Transcript givenTranscript(String rawData) {
        Transcript transcript = mock(Transcript.class);
        given(transcript.getDualMajor1Id()).willReturn(200L);
        given(transcript.getRawData()).willReturn(rawData);
        given(repository.findWithCourseRecordsByMemberId(1L)).willReturn(Optional.of(transcript));
        given(repository.findWithCourseRecordsById(1L)).willReturn(Optional.of(transcript));
        return transcript;
    }

    @Test
    void 복수전공_ID가_없어도_원문의_복수전공_여부와_미지원_안내를_유지한다() {
        Transcript transcript = givenTranscript("{\"meta\":{\"복수1\":\"컴퓨터공학전공\"}}");
        given(transcript.getDualMajor1Id()).willReturn(null);

        var view = service.findByMemberId(1L).orElseThrow();

        assertThat(view.dualMajor1Id()).isNull();
        assertThat(view.dualMajorDeclared()).isTrue();
        assertThat(view.unresolvedAdditionalMajor()).isTrue();
    }

    @Test
    void 학과가_정상_연결된_복수전공은_미해결_전공이_아니다() {
        givenTranscript("{\"meta\":{\"복수1\":\"컴퓨터공학전공\"}}");

        var view = service.findByMemberId(1L).orElseThrow();

        assertThat(view.dualMajorDeclared()).isTrue();
        assertThat(view.unresolvedAdditionalMajor()).isFalse();
    }

    @Test
    void 미등록_부전공은_경고_대상이지만_복수전공자로_판단하지_않는다() {
        Transcript transcript = givenTranscript("{\"meta\":{\"부전공1\":\"미등록학과\"}}");
        given(transcript.getDualMajor1Id()).willReturn(null);
        given(transcript.getSubMajor1Id()).willReturn(null);

        var view = service.findByMemberId(1L).orElseThrow();

        assertThat(view.dualMajorDeclared()).isFalse();
        assertThat(view.unresolvedAdditionalMajor()).isTrue();
    }

    @Test
    void 수강_이력의_성적_원시값과_이수_여부를_함께_전달한다() {
        Transcript transcript = givenTranscript("{}");
        CourseRecord passed = givenCourseRecord(Grade.A_PLUS);
        CourseRecord failed = givenCourseRecord(Grade.F);
        given(transcript.getCourseRecords()).willReturn(List.of(passed, failed));

        var view = service.findByMemberId(1L).orElseThrow();

        assertThat(view.courseRecords())
                .extracting(CourseRecordView::grade, CourseRecordView::passed)
                .containsExactly(tuple("A+", true), tuple("F", false));
    }

    private CourseRecord givenCourseRecord(Grade grade) {
        CourseRecord record = mock(CourseRecord.class);
        given(record.getGrade()).willReturn(grade);
        given(record.getCredits()).willReturn(3);
        return record;
    }
}
