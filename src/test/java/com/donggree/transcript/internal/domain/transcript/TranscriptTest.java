package com.donggree.transcript.internal.domain.transcript;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.curriculum.StudentTrack;
import com.donggree.transcript.internal.domain.enums.Grade;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class TranscriptTest {

    // --- Transcript 생성 테스트 ---

    @Test
    void Transcript_생성_시_모든_필드가_올바르게_저장된다() {
        Transcript transcript = createFullTranscript();

        assertThat(transcript.getMemberId()).isEqualTo(1L);
        assertThat(transcript.getRawData()).isEqualTo("{\"pages\": []}");
        assertThat(transcript.getAdmissionYear()).isEqualTo(2023);
        assertThat(transcript.getAcademicStatus()).isEqualTo("재학");
        assertThat(transcript.getStudentType()).isEqualTo("단일");
        assertThat(transcript.getDepartmentId()).isEqualTo(100L);
        assertThat(transcript.getSubMajor1Id()).isNull();
        assertThat(transcript.getSubMajor2Id()).isNull();
        assertThat(transcript.getDualMajor1Id()).isNull();
        assertThat(transcript.getDualMajor2Id()).isNull();
        assertThat(transcript.getTotalCredits()).isEqualTo(80);
        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("3.95"));
        assertThat(transcript.getCompletedSemesters()).isEqualTo(4);
        assertThat(transcript.getEnglishLevel()).isEqualTo("S1");
        assertThat(transcript.isEngineeringCertified()).isTrue();
        assertThat(transcript.isTransfer()).isFalse();
        assertThat(transcript.isSelectiveCompletion()).isFalse();
        assertThat(transcript.isGlobalTalentTrack()).isFalse();
        assertThat(transcript.isEnglishCourseTarget()).isTrue();
        assertThat(transcript.getCompletedEnglishResult()).isTrue();
        assertThat(transcript.getTeachingAptitudeCount()).isNull();
        assertThat(transcript.isThesisStatus()).isFalse();
        assertThat(transcript.getCourseRecords()).isEmpty();
        assertThat(transcript.isDeleted()).isFalse();
    }

    @Test
    void memberId가_null이면_예외가_발생한다() {
        TranscriptCreateData data = new TranscriptCreateData(
                null,
                "{}",
                2023,
                "재학",
                null,
                null,
                null,
                null,
                null,
                null,
                0,
                BigDecimal.ZERO,
                0,
                null,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false);

        assertThatThrownBy(() -> Transcript.create(data))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("memberId");
    }

    @Test
    void rawData가_null이면_예외가_발생한다() {
        TranscriptCreateData data = new TranscriptCreateData(
                1L,
                null,
                2023,
                "재학",
                null,
                null,
                null,
                null,
                null,
                null,
                0,
                BigDecimal.ZERO,
                0,
                null,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false);

        assertThatThrownBy(() -> Transcript.create(data))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rawData");
    }

    @Test
    void academicStatus가_null이면_예외가_발생한다() {
        TranscriptCreateData data = new TranscriptCreateData(
                1L,
                "{}",
                2023,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                0,
                BigDecimal.ZERO,
                0,
                null,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false);

        assertThatThrownBy(() -> Transcript.create(data))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("academicStatus");
    }

    // --- addCourseRecord 테스트 ---

    @Test
    void 수강_이력_추가_시_양방향_관계가_설정된다() {
        Transcript transcript = createTranscript();

        transcript.addCourseRecord("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false);

        assertThat(transcript.getCourseRecords()).hasSize(1);
        CourseRecord record = transcript.getCourseRecords().get(0);
        assertThat(record.getSemester()).isEqualTo("2023-1");
        assertThat(record.getCourseTypeName()).isEqualTo("전공");
        assertThat(record.getTranscript()).isSameAs(transcript);
    }

    @Test
    void 여러_수강_이력을_추가할_수_있다() {
        Transcript transcript = createTranscript();

        transcript.addCourseRecord("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false);
        transcript.addCourseRecord("2023-1", "공교", "자아", "ENG1001", "영어1", 2, Grade.B_ZERO, false);
        transcript.addCourseRecord("2023-2", "일교", null, "HUM2001", "글쓰기", 2, Grade.P, false);

        assertThat(transcript.getCourseRecords()).hasSize(3);
    }

    @Test
    void courseTypeName이_null이어도_수강_이력을_추가할_수_있다() {
        Transcript transcript = createTranscript();

        transcript.addCourseRecord("2023-1", null, null, "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false);

        assertThat(transcript.getCourseRecords()).hasSize(1);
        assertThat(transcript.getCourseRecords().get(0).getCourseTypeName()).isNull();
    }

    @Test
    void 복수전공_학과_ID와_과목의_PDF_이수구분을_보존한다() {
        Transcript transcript = Transcript.create(new TranscriptCreateData(
                1L,
                "{\"meta\":{\"복수1기준학기\":\"2026-2\"}}",
                2022,
                "재학",
                "학사과정",
                10L,
                null,
                null,
                20L,
                null,
                9,
                new BigDecimal("4.17"),
                6,
                "S1",
                true,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false));

        CourseRecord record =
                transcript.addCourseRecord("2026-1", "복수1", "전문", "CSC4016", "컴퓨터네트워크", 3, Grade.A_PLUS, false);

        assertThat(transcript.getDualMajor1Id()).isEqualTo(20L);
        assertThat(transcript.getRawData()).contains("복수1기준학기").contains("2026-2");
        assertThat(record.getCourseTypeName()).isEqualTo("복수1");
        assertThat(record.getAreaName()).isEqualTo("전문");
    }

    @Test
    void getCourseRecords는_불변_리스트를_반환한다() {
        Transcript transcript = createTranscript();
        transcript.addCourseRecord("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false);

        assertThatThrownBy(() -> transcript
                        .getCourseRecords()
                        .add(CourseRecord.create("2023-2", "공교", null, "GEN2001", "교양강의", 2, Grade.B_PLUS, false)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    // --- 학점 정합성 테스트 ---

    @Test
    void 취득학점_비교는_P를_포함하고_F와_NP를_제외한다() {
        Transcript transcript = createTranscript();
        transcript.addCourseRecord("2023-1", "전공", null, "AAA1", "성적", 3, Grade.A_ZERO, false);
        transcript.addCourseRecord("2023-1", "공교", null, "AAA2", "패스", 2, Grade.P, false);
        transcript.addCourseRecord("2023-1", "공교", null, "AAA3", "일반F", 1, Grade.F, false);
        transcript.addCourseRecord("2023-1", "공교", null, "AAA4", "PFF", 1, Grade.NP, false);
        assertThat(transcript.recordedCredits()).isEqualTo(5);
        assertThat(transcript.creditGap()).isEqualTo(-5);
    }

    @Test
    void recordedCredits는_수강_이력_학점의_합을_반환한다() {
        Transcript transcript = createTranscript();
        transcript.addCourseRecord("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false);
        transcript.addCourseRecord("2023-1", "공교", "자아", "ENG1001", "영어1", 2, Grade.B_ZERO, false);

        assertThat(transcript.recordedCredits()).isEqualTo(5);
    }

    @Test
    void 수강_이력이_없으면_recordedCredits는_0이다() {
        Transcript transcript = createTranscript();

        assertThat(transcript.recordedCredits()).isEqualTo(0);
    }

    @Test
    void creditGap은_총취득학점에서_수강_이력_학점_합을_뺀_값이다() {
        Transcript transcript = createFullTranscript(); // totalCredits = 80
        transcript.addCourseRecord("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false);
        transcript.addCourseRecord("2023-1", "공교", "자아", "ENG1001", "영어1", 2, Grade.B_ZERO, false);

        assertThat(transcript.creditGap()).isEqualTo(75);
    }

    @Test
    void 과목_학점_합이_총취득학점보다_많으면_creditGap은_음수다() {
        Transcript transcript = createTranscript(); // totalCredits = 0
        transcript.addCourseRecord("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false);

        assertThat(transcript.creditGap()).isEqualTo(-3);
    }

    @Test
    void 과목_학점_합과_총취득학점이_같으면_creditGap은_0이다() {
        Transcript transcript = createTranscript(); // totalCredits = 0
        transcript.addCourseRecord("2023-1", "전공", null, "GEN0000", "영점학점과목", 0, Grade.P, false);

        assertThat(transcript.creditGap()).isEqualTo(0);
    }

    // --- 수강 이력 전체 치환 및 재계산 테스트 ---

    @Test
    void replaceCourseRecords는_기존_이력을_전송된_목록으로_통째_치환한다() {
        Transcript transcript = createTranscript();
        transcript.addCourseRecord("2023-1", "전공", "전문", "CSE1101", "기존과목", 3, Grade.C_ZERO, false);

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", "전공필수", "CSE2101", "자료구조", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "전공", "전공필수", "CSE2102", "알고리즘", 3, Grade.B_PLUS, false)));

        assertThat(transcript.getCourseRecords()).hasSize(2);
        assertThat(transcript.getCourseRecords())
                .extracting(CourseRecord::getCourseName)
                .containsExactly("자료구조", "알고리즘");
    }

    @Test
    void replaceCourseRecords_후_totalCredits는_이수_성공_학점의_합으로_재계산된다() {
        Transcript transcript = createFullTranscript(); // 초기 totalCredits = 80

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", null, "CSE2101", "자료구조", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "전공", null, "CSE2102", "알고리즘", 2, Grade.B_PLUS, false)));

        assertThat(transcript.getTotalCredits()).isEqualTo(5);
    }

    @Test
    void replaceCourseRecords_후_F와_NP_학점은_취득학점에서_제외된다() {
        // 3학점 A+(이수) + 3학점 F(실패) + 3학점 NP(실패) → 취득학점은 A+의 3학점만
        Transcript transcript = createTranscript();

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", null, "CSE1", "이수과목", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "전공", null, "CSE2", "F과목", 3, Grade.F, false),
                new CourseRecordData("2024-1", "일교", null, "GEN1", "NP과목", 3, Grade.NP, false)));

        assertThat(transcript.getTotalCredits()).isEqualTo(3);
    }

    @Test
    void replaceCourseRecords_후_gpa는_등급평점_가중평균으로_재계산된다() {
        // 3학점 A+(4.5) 3과목 + 3학점 B+(3.5) 2과목 = 15학점, (4.5*9 + 3.5*6)/15 = 61.5/15 = 4.10
        Transcript transcript = createTranscript();

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", null, "CSE1", "과목1", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "전공", null, "CSE2", "과목2", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "전공", null, "CSE3", "과목3", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-2", "전공", null, "CSE4", "과목4", 3, Grade.B_PLUS, false),
                new CourseRecordData("2024-2", "전공", null, "CSE5", "과목5", 3, Grade.B_PLUS, false)));

        assertThat(transcript.getTotalCredits()).isEqualTo(15);
        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("4.10"));
    }

    @Test
    void replaceCourseRecords_후_P는_취득학점에_포함되지만_GPA_계산에서는_제외된다() {
        // 2학점 A0(4.0, 이수) + 2학점 P(Pass) → 취득학점 4, GPA는 P를 분모·분자에서 제외해 A0만으로 (4.0*2)/2 = 4.00
        Transcript transcript = createTranscript();

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", null, "CSE1", "성적과목", 2, Grade.A_ZERO, false),
                new CourseRecordData("2024-1", "일교", null, "GEN1", "패스과목", 2, Grade.P, false)));

        assertThat(transcript.getTotalCredits()).isEqualTo(4);
        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("4.00"));
    }

    @Test
    void replaceCourseRecords_후_F는_GPA_분모에_포함되어_평점을_끌어내린다() {
        // 3학점 A+(4.5) + 3학점 F(0.0) → 취득학점은 3(F 제외), GPA는 F를 분모에 포함해 (4.5*3 + 0*3)/6 = 13.5/6 = 2.25
        Transcript transcript = createTranscript();

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", null, "CSE1", "이수과목", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "전공", null, "CSE2", "F과목", 3, Grade.F, false)));

        assertThat(transcript.getTotalCredits()).isEqualTo(3);
        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("2.25"));
    }

    @Test
    void replaceCourseRecords_후_NP는_취득학점과_GPA에서_모두_제외된다() {
        // 3학점 A+(4.5) + 3학점 NP → 취득학점 3, GPA는 NP를 분모·분자에서 제외해 (4.5*3)/3 = 4.50
        Transcript transcript = createTranscript();

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", null, "CSE1", "이수과목", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "일교", null, "GEN1", "NP과목", 3, Grade.NP, false)));

        assertThat(transcript.getTotalCredits()).isEqualTo(3);
        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("4.50"));
    }

    @Test
    void replaceCourseRecords_후_평점_계산용_학점이_0이면_GPA는_0이_된다() {
        // P·NP만 있으면 GPA 분모가 0 → GPA 0.00 (취득학점은 P 학점 포함)
        Transcript transcript = createTranscript();

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "일교", null, "GEN1", "패스과목", 2, Grade.P, false),
                new CourseRecordData("2024-1", "일교", null, "GEN2", "NP과목", 2, Grade.NP, false)));

        assertThat(transcript.getTotalCredits()).isEqualTo(2);
        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("0.00"));
    }

    @Test
    void replaceCourseRecords에_빈_목록을_주면_학점과_평점이_0이_된다() {
        Transcript transcript = createFullTranscript();

        transcript.replaceCourseRecords(List.of());

        assertThat(transcript.getCourseRecords()).isEmpty();
        assertThat(transcript.getTotalCredits()).isEqualTo(0);
        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("0.00"));
    }

    @Test
    void replaceCourseRecords_후_gpa는_소수_셋째자리에서_반올림된다() {
        // 3학점 A+(4.5) + 1학점 B0(3.0) = 4학점, (4.5*3 + 3.0*1)/4 = 16.5/4 = 4.125 → 4.13
        Transcript transcript = createTranscript();

        transcript.replaceCourseRecords(List.of(
                new CourseRecordData("2024-1", "전공", null, "CSE1", "과목1", 3, Grade.A_PLUS, false),
                new CourseRecordData("2024-1", "전공", null, "CSE2", "과목2", 1, Grade.B_ZERO, false)));

        assertThat(transcript.getGpa()).isEqualByComparingTo(new BigDecimal("4.13"));
    }

    // --- 전공별 조회 평점 테스트 ---

    @Test
    void 전공과_복수1_평점은_각_이수구분만_학점_가중평균으로_계산한다() {
        Transcript transcript = createTranscript(20L);
        transcript.addCourseRecord("2023-1", "전공", "기초", "CSE1", "전공1", 3, Grade.A_PLUS, false);
        transcript.addCourseRecord("2023-2", "전필", "전문", "CSE2", "전공2", 1, Grade.B_ZERO, true);
        transcript.addCourseRecord("2023-1", "복수1", "기초", "DUAL1", "복수1", 2, Grade.A_PLUS, false);
        transcript.addCourseRecord("2023-2", "복수1", "전문", "DUAL2", "복수2", 1, Grade.B_PLUS, false);
        for (String type : List.of("복수2", "공교", "학기", "일교", "자선")) {
            transcript.addCourseRecord("2023-1", type, null, type, "제외과목", 3, Grade.F, false);
        }
        transcript.addCourseRecord("2023-1", null, null, "UNKNOWN", "미분류", 3, Grade.F, false);

        assertThat(transcript.calculateMajorGpa()).isEqualByComparingTo("4.13");
        assertThat(transcript.calculateDualMajor1Gpa()).isEqualByComparingTo("4.17");
        assertThat(transcript.getGpa()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(transcript.getTotalCredits()).isZero();
    }

    @Test
    void 전공별_평점은_F를_포함하고_P와_NP를_제외한다() {
        Transcript transcript = createTranscript(20L);
        for (String type : List.of("전공", "복수1")) {
            transcript.addCourseRecord("2023-1", type, null, type + "1", "성적과목", 3, Grade.A_PLUS, false);
            transcript.addCourseRecord("2023-1", type, null, type + "2", "실패과목", 3, Grade.F, false);
            transcript.addCourseRecord("2023-1", type, null, type + "3", "패스과목", 3, Grade.P, false);
            transcript.addCourseRecord("2023-1", type, null, type + "4", "논패스과목", 3, Grade.NP, false);
        }

        assertThat(transcript.calculateMajorGpa()).isEqualByComparingTo("2.25");
        assertThat(transcript.calculateDualMajor1Gpa()).isEqualByComparingTo("2.25");
    }

    @Test
    void 전공별_성적이_없거나_계산용_학점이_0이면_null을_반환한다() {
        Transcript transcript = createTranscript(20L);
        assertThat(transcript.calculateMajorGpa()).isNull();
        assertThat(transcript.calculateDualMajor1Gpa()).isNull();

        for (String type : List.of("전공", "복수1")) {
            transcript.addCourseRecord("2023-1", type, null, type + "1", "패스과목", 3, Grade.P, false);
            transcript.addCourseRecord("2023-1", type, null, type + "2", "논패스과목", 3, Grade.NP, false);
            transcript.addCourseRecord("2023-1", type, null, type + "3", "0학점", 0, Grade.A_PLUS, false);
        }

        assertThat(transcript.calculateMajorGpa()).isNull();
        assertThat(transcript.calculateDualMajor1Gpa()).isNull();
    }

    @Test
    void 전공별_F만_있으면_null이_아닌_0점을_반환한다() {
        Transcript transcript = createTranscript(20L);
        transcript.addCourseRecord("2023-1", "전공", null, "CSE1", "주전공F", 3, Grade.F, false);
        transcript.addCourseRecord("2023-1", "복수1", null, "DUAL1", "복수전공F", 3, Grade.F, false);

        assertThat(transcript.calculateMajorGpa()).isEqualByComparingTo("0.00");
        assertThat(transcript.calculateDualMajor1Gpa()).isEqualByComparingTo("0.00");
    }

    @Test
    void 복수전공_미등록이면_복수1_과목이_있어도_복수전공평점은_null이다() {
        Transcript transcript = createTranscript();
        transcript.addCourseRecord("2023-1", "복수1", null, "DUAL1", "복수전공", 3, Grade.A_PLUS, false);

        assertThat(transcript.calculateDualMajor1Gpa()).isNull();
    }

    // --- 소프트 삭제 테스트 ---

    @Test
    void markAsDeleted_호출_시_deletedAt이_기록된다() {
        Transcript transcript = createTranscript();
        LocalDateTime now = LocalDateTime.of(2025, 1, 1, 12, 0);

        transcript.markAsDeleted(now);

        assertThat(transcript.isDeleted()).isTrue();
        assertThat(transcript.getDeletedAt()).isEqualTo(now);
    }

    @Test
    void 이미_삭제된_Transcript에_markAsDeleted_호출_시_예외가_발생한다() {
        Transcript transcript = createTranscript();
        transcript.markAsDeleted(LocalDateTime.of(2025, 1, 1, 12, 0));

        assertThatThrownBy(() -> transcript.markAsDeleted(LocalDateTime.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    // --- CourseRecord 생성 테스트 ---

    @Test
    void CourseRecord_생성_시_필드가_올바르게_저장된다() {
        CourseRecord record = CourseRecord.create("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, true);

        assertThat(record.getSemester()).isEqualTo("2023-1");
        assertThat(record.getCourseTypeName()).isEqualTo("전공");
        assertThat(record.getAreaName()).isEqualTo("전문");
        assertThat(record.getCourseCode()).isEqualTo("CSE1101");
        assertThat(record.getCourseName()).isEqualTo("컴퓨터프로그래밍");
        assertThat(record.getCredits()).isEqualTo(3);
        assertThat(record.getGrade()).isEqualTo(Grade.A_PLUS);
        assertThat(record.isRetake()).isTrue();
    }

    @Test
    void CourseRecord_생성_시_credits가_음수이면_예외가_발생한다() {
        assertThatThrownBy(
                        () -> CourseRecord.create("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", -1, Grade.A_PLUS, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("credits");
    }

    @Test
    void CourseRecord_생성_시_credits가_0이면_생성된다() {
        CourseRecord record = CourseRecord.create("2023-1", "전공", null, "GEN0000", "영점학점과목", 0, Grade.P, false);

        assertThat(record.getCredits()).isEqualTo(0);
    }

    @Test
    void CourseRecord_생성_시_grade가_null이면_예외가_발생한다() {
        assertThatThrownBy(() -> CourseRecord.create("2023-1", "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, null, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("grade");
    }

    @Test
    void CourseRecord_생성_시_semester가_null이면_예외가_발생한다() {
        assertThatThrownBy(() -> CourseRecord.create(null, "전공", "전문", "CSE1101", "컴퓨터프로그래밍", 3, Grade.A_PLUS, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("semester");
    }

    @Test
    void CourseRecord_생성_시_courseCode가_null이면_예외가_발생한다() {
        assertThatThrownBy(() -> CourseRecord.create("2023-1", "전공", "전문", null, "특강", 1, Grade.A_PLUS, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("courseCode");
    }

    // --- Grade enum 테스트 ---

    @Test
    void Grade_enum의_value가_올바르게_매핑된다() {
        assertThat(Grade.A_PLUS.getValue()).isEqualTo("A+");
        assertThat(Grade.A_ZERO.getValue()).isEqualTo("A0");
        assertThat(Grade.B_PLUS.getValue()).isEqualTo("B+");
        assertThat(Grade.B_ZERO.getValue()).isEqualTo("B0");
        assertThat(Grade.C_PLUS.getValue()).isEqualTo("C+");
        assertThat(Grade.C_ZERO.getValue()).isEqualTo("C0");
        assertThat(Grade.D_PLUS.getValue()).isEqualTo("D+");
        assertThat(Grade.D_ZERO.getValue()).isEqualTo("D0");
        assertThat(Grade.F.getValue()).isEqualTo("F");
        assertThat(Grade.P.getValue()).isEqualTo("P");
    }

    @Test
    void Grade_enum의_gradePoint가_올바르게_매핑된다() {
        assertThat(Grade.A_PLUS.getGradePoint()).isEqualByComparingTo(new BigDecimal("4.5"));
        assertThat(Grade.A_ZERO.getGradePoint()).isEqualByComparingTo(new BigDecimal("4.0"));
        assertThat(Grade.B_PLUS.getGradePoint()).isEqualByComparingTo(new BigDecimal("3.5"));
        assertThat(Grade.D_ZERO.getGradePoint()).isEqualByComparingTo(new BigDecimal("1.0"));
        assertThat(Grade.F.getGradePoint()).isEqualByComparingTo(new BigDecimal("0.0"));
        assertThat(Grade.P.getGradePoint()).isEqualByComparingTo(new BigDecimal("0.0"));
        assertThat(Grade.NP.getGradePoint()).isEqualByComparingTo(new BigDecimal("0.0"));
    }

    @Test
    void Grade_fromValue로_문자열에서_enum을_복원할_수_있다() {
        assertThat(Grade.fromValue("A+")).isEqualTo(Grade.A_PLUS);
        assertThat(Grade.fromValue("B0")).isEqualTo(Grade.B_ZERO);
        assertThat(Grade.fromValue("F")).isEqualTo(Grade.F);
        assertThat(Grade.fromValue("P")).isEqualTo(Grade.P);
    }

    @Test
    void Grade_fromValue에_존재하지_않는_값을_넘기면_예외가_발생한다() {
        assertThatThrownBy(() -> Grade.fromValue("X")).isInstanceOf(IllegalArgumentException.class);
    }

    // --- 헬퍼 메서드 ---

    // --- 졸업 요건 기준 학과 변경 테스트 ---

    @Test
    void 학과를_바꾸면_제1전공만_일반교양이_되고_되돌리면_원래_이수구분이_된다() {
        Transcript transcript = transcriptWithMajors();

        transcript.changeReportDepartment(200L, null);

        assertThat(transcript.getDepartmentId()).isEqualTo(100L);
        assertThat(transcript.getEffectiveDepartmentId()).isEqualTo(200L);
        assertThat(courseTypes(transcript)).containsExactly("일교", "일교", "일교", "공교", "복수1");
        assertThat(areas(transcript)).containsExactly("자선", "자선", "자선", null, null);
        assertThat(transcript.calculateMajorGpa()).isNull();
        assertThat(transcript.calculateOriginalMajorGpa()).isEqualByComparingTo("4.00");

        transcript.restoreDepartment();

        assertThat(transcript.getEffectiveDepartmentId()).isEqualTo(100L);
        assertThat(courseTypes(transcript)).containsExactly("전공", "전필", "전선", "공교", "복수1");
        assertThat(areas(transcript)).containsExactly("전문", "전문", "전문", null, null);
        assertThat(transcript.getCourseRecords())
                .extracting(CourseRecord::getOriginalCourseTypeName)
                .containsOnlyNulls();
    }

    @Test
    void 학과를_바꾼_뒤_직접_고친_이수구분도_되돌리거나_다른_학과를_고르면_처음부터_다시_정한다() {
        Transcript transcript = transcriptWithMajors();
        transcript.changeReportDepartment(200L, null);

        transcript.replaceCourseRecords(List.of(
                data("2023-1", "MAJ0001", "전공"),
                data("2023-1", "MAJ0002", "일교"),
                data("2023-2", "GEN0001", "자선"),
                data("2024-1", "NEW0001", "전공")));

        assertThat(transcript.getCourseRecords())
                .extracting(CourseRecord::getOriginalCourseTypeName)
                .containsExactly("전공", "전필", "공교", null);

        transcript.changeReportDepartment(300L, null);
        assertThat(courseTypes(transcript)).containsExactly("일교", "일교", "공교", "일교");

        transcript.restoreDepartment();
        assertThat(courseTypes(transcript)).containsExactly("전공", "전필", "공교", "전공");
    }

    @Test
    void 다시_전공으로_고른_과목은_영역을_그대로_두면_원래_영역이_되고_직접_고친_영역은_지킨다() {
        Transcript transcript = transcriptWithMajors();
        transcript.changeReportDepartment(200L, null);

        transcript.replaceCourseRecords(List.of(
                data("2023-1", "MAJ0001", "전공", "자선"),
                data("2023-1", "MAJ0002", "전공", "기초"),
                data("2023-2", "MAJ0003", "일교", "자선")));
        assertThat(areas(transcript)).containsExactly("전문", "기초", "자선");

        transcript.restoreDepartment();
        assertThat(courseTypes(transcript)).containsExactly("전공", "전필", "전선");
        assertThat(areas(transcript)).containsExactly("전문", "전문", "전문");
    }

    @Test
    void 바꾼_학과는_고른_과정으로_판정하고_과정만_바꾸면_고친_이수구분을_지킨다() {
        Transcript transcript = transcriptWithMajors();
        assertThat(transcript.isEffectiveEngineeringCertified()).isTrue();

        transcript.changeReportDepartment(200L, StudentTrack.GENERAL);
        assertThat(transcript.isEffectiveEngineeringCertified()).isFalse();
        transcript.replaceCourseRecords(List.of(data("2023-1", "MAJ0001", "전공", "전문")));

        transcript.changeReportDepartment(200L, StudentTrack.ADVANCED);
        assertThat(transcript.isEffectiveEngineeringCertified()).isTrue();
        assertThat(courseTypes(transcript)).containsExactly("전공");

        transcript.changeReportDepartment(300L, null);
        assertThat(transcript.isEffectiveEngineeringCertified()).isFalse();
        transcript.restoreDepartment();
        assertThat(transcript.getReportTrack()).isNull();
        assertThat(transcript.isEffectiveEngineeringCertified()).isTrue();
    }

    @Test
    void 원래_학과에서_고친_이수구분은_되돌릴_값으로_남기지_않는다() {
        Transcript transcript = transcriptWithMajors();

        transcript.replaceCourseRecords(List.of(data("2023-1", "MAJ0001", "일교")));

        assertThat(transcript.getCourseRecords().getFirst().getOriginalCourseTypeName())
                .isNull();
    }

    private Transcript transcriptWithMajors() {
        Transcript transcript = createFullTranscript();
        transcript.addCourseRecord("2023-1", "전공", "전문", "MAJ0001", "전공1", 3, Grade.A_ZERO, false);
        transcript.addCourseRecord("2023-1", "전필", "전문", "MAJ0002", "전공2", 3, Grade.A_ZERO, false);
        transcript.addCourseRecord("2023-2", "전선", "전문", "MAJ0003", "전공3", 3, Grade.A_ZERO, false);
        transcript.addCourseRecord("2023-2", "공교", null, "GEN0001", "교양", 3, Grade.A_ZERO, false);
        transcript.addCourseRecord("2023-2", "복수1", null, "DUA0001", "복수", 3, Grade.A_ZERO, false);
        return transcript;
    }

    private static CourseRecordData data(String semester, String code, String type) {
        return data(semester, code, type, null);
    }

    private static CourseRecordData data(String semester, String code, String type, String area) {
        return new CourseRecordData(semester, type, area, code, code, 3, Grade.A_ZERO, false);
    }

    private static List<String> areas(Transcript transcript) {
        return transcript.getCourseRecords().stream()
                .map(CourseRecord::getAreaName)
                .toList();
    }

    private static List<String> courseTypes(Transcript transcript) {
        return transcript.getCourseRecords().stream()
                .map(CourseRecord::getCourseTypeName)
                .toList();
    }

    private Transcript createTranscript() {
        return createTranscript(null);
    }

    private Transcript createTranscript(Long dualMajor1Id) {
        return Transcript.create(new TranscriptCreateData(
                1L,
                "{\"pages\": []}",
                2023,
                "재학",
                null,
                null,
                null,
                null,
                dualMajor1Id,
                null,
                0,
                BigDecimal.ZERO,
                0,
                null,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false));
    }

    private Transcript createFullTranscript() {
        return Transcript.create(new TranscriptCreateData(
                1L,
                "{\"pages\": []}",
                2023,
                "재학",
                "단일",
                100L,
                null,
                null,
                null,
                null,
                80,
                new BigDecimal("3.95"),
                4,
                "S1",
                true,
                false,
                false,
                false,
                true,
                true,
                null,
                null,
                false));
    }

    @Test
    void 학수번호를_고쳐도_원래_학과의_이수구분과_영역을_복원한다() {
        var transcript = createFullTranscript();
        var row = transcript.addCourseRecord("2024-1", "전공", "기초", "CSE1", "자료구조", 3, Grade.B_ZERO, false);
        transcript.changeReportDepartment(200L, StudentTrack.ADVANCED);
        row.edit(data("2024-1", "CSE2", "일교", "자선"), true);
        assertThat(row.getCourseTypeName()).isEqualTo("일교");
        transcript.restoreDepartment();
        assertThat(row.getCourseCode()).isEqualTo("CSE2");
        assertThat(row.getCourseTypeName()).isEqualTo("전공");
        assertThat(row.getAreaName()).isEqualTo("기초");
    }

    @Test
    void 제1전공으로_다시_고를_때_원래_영역을_살린다() {
        var transcript = createFullTranscript();
        var row = transcript.addCourseRecord("2024-1", "전필", "기초", "CSE1", "자료구조", 3, Grade.B_ZERO, false);
        transcript.changeReportDepartment(200L, StudentTrack.ADVANCED);
        row.edit(data("2024-1", "CSE1", "전공", "자선"), true);
        assertThat(row.getAreaName()).isEqualTo("기초");
        transcript.restoreDepartment();
        assertThat(row.getCourseTypeName()).isEqualTo("전필");
    }
}
