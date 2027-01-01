package com.donggree.transcript.internal.domain.transcript;

import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.enums.GradeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 개별 수강 이력을 나타내는 엔티티.
 * Transcript 애그리거트의 하위 엔티티로, 반드시 Transcript를 통해 생성된다.
 * course_type_name, area_name, course_name, credits는 PDF 업로드 시점 스냅샷으로 직접 저장한다(반정규화).
 * 복수전공 과목은 PDF 원문 이수구분인 "복수1" 또는 "복수2"를 course_type_name에 보존한다.
 * course_type_name과 area_name은 PDF 원시값이며 졸업 판정에 사용하지 않는다.
 * course_code는 course_classification 매칭용 논리적 참조로 보관한다.
 */
@Entity
@Table(name = "course_record")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseRecord {

    private static final String GENERAL_ELECTIVE_TYPE = "일교";
    private static final String FREE_ELECTIVE_AREA = "자선";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transcript_id")
    private Transcript transcript;

    @Column(nullable = false, length = 10)
    private String semester;

    @Column(name = "course_type_name", length = 10)
    private String courseTypeName;

    /** 졸업 요건 기준 학과를 바꾼 뒤 달라진 이수구분의 원래 값. 달라진 적이 없으면 null이다. */
    @Column(name = "original_course_type_name", length = 10)
    private String originalCourseTypeName;

    @Column(name = "area_name", length = 30)
    private String areaName;

    /** 이수구분이 달라지기 전의 이수영역. originalCourseTypeName이 있을 때만 의미가 있고, 원래 영역이 없었으면 null이다. */
    @Column(name = "original_area_name", length = 30)
    private String originalAreaName;

    @Column(name = "course_code", length = 10)
    private String courseCode;

    @Column(name = "course_name", length = 100)
    private String courseName;

    @Column
    private int credits;

    @Convert(converter = GradeConverter.class)
    @Column(nullable = false, length = 2)
    private Grade grade;

    @Column(name = "is_retake", nullable = false)
    private boolean retake;

    private CourseRecord(
            String semester,
            String courseTypeName,
            String areaName,
            String courseCode,
            String courseName,
            int credits,
            Grade grade,
            boolean retake) {
        apply(semester, courseTypeName, areaName, courseCode, courseName, credits, grade, retake);
    }

    private void apply(
            String semester,
            String courseTypeName,
            String areaName,
            String courseCode,
            String courseName,
            int credits,
            Grade grade,
            boolean retake) {
        if (semester == null) {
            throw new IllegalArgumentException("semester must not be null");
        }
        if (courseCode == null || courseCode.isBlank()) {
            throw new IllegalArgumentException("courseCode must not be null or blank");
        }
        if (credits < 0) {
            throw new IllegalArgumentException("credits must be non-negative");
        }
        if (grade == null) {
            throw new IllegalArgumentException("grade must not be null");
        }
        this.semester = semester;
        this.courseTypeName = courseTypeName;
        this.areaName = areaName;
        this.courseCode = courseCode;
        this.courseName = courseName;
        this.credits = credits;
        this.grade = grade;
        this.retake = retake;
    }

    static CourseRecord create(
            String semester,
            String courseTypeName,
            String areaName,
            String courseCode,
            String courseName,
            int credits,
            Grade grade,
            boolean retake) {
        return new CourseRecord(semester, courseTypeName, areaName, courseCode, courseName, credits, grade, retake);
    }

    /** 같은 수강 기록의 학수번호를 고쳐도 원래 학과에서의 분류는 남긴다. */
    void edit(CourseRecordData data, boolean departmentChanged) {
        String nextArea = data.areaName();
        if (departmentChanged) {
            nextArea = inheritClassification(this, data.courseTypeName(), nextArea);
        }
        apply(
                data.semester(),
                data.courseTypeName(),
                nextArea,
                data.courseCode(),
                data.courseName(),
                data.credits(),
                data.grade(),
                data.retake());
    }

    void assignTranscript(Transcript transcript) {
        this.transcript = transcript;
    }

    /** 새 학과에서 전공이 아닌 과목으로 돌린다. 처음 바꿀 때의 이수구분과 이수영역만 원래 값으로 남긴다. */
    void changeToFreeElective() {
        if (originalCourseTypeName == null) {
            originalCourseTypeName = courseTypeName;
            originalAreaName = areaName;
        }
        courseTypeName = GENERAL_ELECTIVE_TYPE;
        areaName = FREE_ELECTIVE_AREA;
    }

    void restoreOriginal() {
        if (originalCourseTypeName == null) return;
        courseTypeName = originalCourseTypeName;
        areaName = originalAreaName;
        originalCourseTypeName = null;
        originalAreaName = null;
    }

    /**
     * 수강 이력을 통째로 바꿔도 학과를 되돌릴 수 있도록 바뀌기 전 기록의 원래 값을 잇는다.
     * 다시 전공으로 고르면서 영역을 그대로 뒀다면 영역별 전공 학점을 셀 수 있게 원래 영역을 되살린다.
     */
    void inheritOriginal(CourseRecord previous) {
        areaName = inheritClassification(previous, courseTypeName, areaName);
    }

    private String inheritClassification(CourseRecord previous, String nextType, String nextArea) {
        boolean previouslyChanged = previous.originalCourseTypeName != null;
        if (!previouslyChanged && Objects.equals(previous.courseTypeName, nextType)) return nextArea;
        originalCourseTypeName = previous.getUnchangedCourseTypeName();
        originalAreaName = previouslyChanged ? previous.originalAreaName : previous.areaName;
        if (previouslyChanged && FREE_ELECTIVE_AREA.equals(nextArea) && !GENERAL_ELECTIVE_TYPE.equals(nextType)) {
            return originalAreaName;
        }
        return nextArea;
    }

    /** 졸업 요건 기준 학과를 바꾸기 전의 이수구분. 바뀐 적이 없으면 지금 이수구분이다. */
    String getUnchangedCourseTypeName() {
        return originalCourseTypeName != null ? originalCourseTypeName : courseTypeName;
    }
}
