package com.donggree.transcript.internal.domain.transcript;

import com.donggree.curriculum.StudentTrack;
import com.donggree.global.entity.BaseEntity;
import com.donggree.transcript.internal.domain.enums.Grade;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

/**
 * PDF 파싱 결과를 저장하는 루트 애그리거트.
 * 회원 1명당 하나의 Transcript만 존재하며(member_id unique),
 * 개별 수강 이력(CourseRecord)을 하위 엔티티로 소유한다.
 */
@Entity
@Table(name = "transcript", indexes = @Index(name = "idx_transcript_member_id", columnList = "member_id"))
@SQLRestriction("deleted_at IS NULL")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transcript extends BaseEntity {

    private static final Set<String> FIRST_MAJOR_TYPES = Set.of("전공", "전필", "전선");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id")
    private Long memberId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_data", nullable = false, columnDefinition = "jsonb")
    private String rawData;

    @Column(name = "admission_year", nullable = false)
    private int admissionYear;

    // PDF "과정" 원문. "학석사연계과정"(7자) 같은 값이 들어오므로 5자로는 부족하다.
    @Column(name = "student_type", length = 10)
    private String studentType;

    @Column(name = "department_id")
    private Long departmentId;

    /** 학생이 졸업 요건을 확인하려고 고른 학과. 고르지 않았으면 null이고 성적표의 원래 학과로 판정한다. */
    @Column(name = "report_department_id")
    private Long reportDepartmentId;

    /** 고른 학과가 심화과정과 일반과정을 나눌 때 함께 고른 과정. 나누지 않는 학과면 null이다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "report_track", length = 10)
    private StudentTrack reportTrack;

    @Column(name = "sub_major1_id")
    private Long subMajor1Id;

    @Column(name = "sub_major2_id")
    private Long subMajor2Id;

    @Column(name = "dual_major1_id")
    private Long dualMajor1Id;

    @Column(name = "dual_major2_id")
    private Long dualMajor2Id;

    @Column(name = "total_credits", nullable = false)
    private int totalCredits;

    @Column(nullable = false, precision = 3, scale = 2)
    private BigDecimal gpa;

    @Column(name = "completed_semesters", nullable = false)
    private int completedSemesters;

    @Column(name = "english_level", length = 5)
    private String englishLevel;

    @Column(name = "academic_status", nullable = false, length = 5)
    private String academicStatus;

    @Column(name = "engineering_certified", nullable = false)
    private boolean engineeringCertified;

    @Column(name = "is_transfer", nullable = false)
    private boolean transfer;

    @Column(name = "selective_completion", nullable = false)
    private boolean selectiveCompletion;

    @Column(name = "global_talent_track", nullable = false)
    private boolean globalTalentTrack;

    @Column(name = "english_course_target", nullable = false)
    private boolean englishCourseTarget;

    @Column(name = "completed_english_result")
    private Boolean completedEnglishResult;

    @Column(name = "english_pass_result")
    private Boolean englishPassResult;

    @Column(name = "teaching_aptitude_count")
    private Integer teachingAptitudeCount;

    @Column(name = "thesis_status", nullable = false)
    private boolean thesisStatus;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    // 이수구분만 바꿔도 화면의 과목 순서가 달라지지 않도록 저장한 순서로 읽는다.
    @OneToMany(mappedBy = "transcript", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<CourseRecord> courseRecords = new ArrayList<>();

    private Transcript(TranscriptCreateData data) {
        if (data.memberId() == null) {
            throw new IllegalArgumentException("memberId must not be null");
        }
        if (data.rawData() == null) {
            throw new IllegalArgumentException("rawData must not be null");
        }
        if (data.academicStatus() == null) {
            throw new IllegalArgumentException("academicStatus must not be null");
        }
        this.memberId = data.memberId();
        this.rawData = data.rawData();
        this.admissionYear = data.admissionYear();
        this.academicStatus = data.academicStatus();
        this.studentType = data.studentType();
        this.departmentId = data.departmentId();
        this.subMajor1Id = data.subMajor1Id();
        this.subMajor2Id = data.subMajor2Id();
        this.dualMajor1Id = data.dualMajor1Id();
        this.dualMajor2Id = data.dualMajor2Id();
        this.totalCredits = data.totalCredits();
        this.gpa = data.gpa();
        this.completedSemesters = data.completedSemesters();
        this.englishLevel = data.englishLevel();
        this.engineeringCertified = data.engineeringCertified();
        this.transfer = data.transfer();
        this.selectiveCompletion = data.selectiveCompletion();
        this.globalTalentTrack = data.globalTalentTrack();
        this.englishCourseTarget = data.englishCourseTarget();
        this.completedEnglishResult = data.completedEnglishResult();
        this.englishPassResult = data.englishPassResult();
        this.teachingAptitudeCount = data.teachingAptitudeCount();
        this.thesisStatus = data.thesisStatus();
    }

    /**
     * PDF 파싱 결과를 기반으로 Transcript를 생성하는 팩토리 메서드.
     * 파싱이 완료된 시점에 모든 데이터를 한 번에 받아 생성한다.
     */
    public static Transcript create(TranscriptCreateData data) {
        return new Transcript(data);
    }

    /**
     * 수강 이력을 생성하여 추가하고 양방향 관계를 설정한다.
     * CourseRecord는 Transcript의 하위 엔티티이므로 반드시 루트를 통해 생성한다.
     * 생성된 CourseRecord를 반환하여 저장 후 ID를 참조할 수 있도록 한다.
     * courseTypeName은 PDF 원시 문자열 그대로 저장한다 (ex. "공교", "전필", "복수1", "복수2", "학기").
     */
    public CourseRecord addCourseRecord(
            String semester,
            String courseTypeName,
            String areaName,
            String courseCode,
            String courseName,
            int credits,
            Grade grade,
            boolean retake) {
        CourseRecord record =
                CourseRecord.create(semester, courseTypeName, areaName, courseCode, courseName, credits, grade, retake);
        courseRecords.add(record);
        record.assignTranscript(this);
        return record;
    }

    /**
     * 보유한 수강 이력을 전송된 목록으로 통째 치환한다.
     * 기존 이력은 모두 제거(orphanRemoval로 삭제)되고 전달된 목록만 남으므로,
     * 사용자가 수정·삭제·추가를 한 번에 반영할 수 있다.
     * 치환 후 학점 수와 평점 평균을 재계산하여 메타 값을 갱신한다.
     */
    public void replaceCourseRecords(List<CourseRecordData> newRecords) {
        List<CourseRecord> previousRecords = new ArrayList<>(courseRecords);
        courseRecords.clear();
        for (CourseRecordData data : newRecords) {
            CourseRecord added = addCourseRecord(
                    data.semester(),
                    data.courseTypeName(),
                    data.areaName(),
                    data.courseCode(),
                    data.courseName(),
                    data.credits(),
                    data.grade(),
                    data.retake());
            if (reportDepartmentId != null) inheritOriginal(added, previousRecords);
        }
        recalculateCreditsAndGpa();
    }

    /** 기존 ID가 유지 또는 삭제 목록에 한 번씩 있는지 먼저 확인한다. 누락을 삭제로 해석하지 않는다. */
    public void editCourseRecords(List<CourseRecordEdit> edits, List<Long> deletedRecordIds) {
        var existing = new HashMap<Long, CourseRecord>();
        for (CourseRecord record : courseRecords) existing.put(record.getId(), record);
        var deleted = new HashSet<>(deletedRecordIds);
        var accounted = new HashSet<>(deleted);
        if (edits.isEmpty() || deleted.size() != deletedRecordIds.size()) throw new InvalidRecordSelection();
        for (CourseRecordEdit edit : edits) {
            if (edit.recordId() != null && !accounted.add(edit.recordId())) throw new InvalidRecordSelection();
        }
        if (!accounted.equals(existing.keySet())) throw new InvalidRecordSelection();

        courseRecords.removeIf(record -> deleted.contains(record.getId()));
        for (CourseRecordEdit edit : edits) {
            var data = edit.data();
            if (edit.recordId() == null) {
                addCourseRecord(
                        data.semester(),
                        data.courseTypeName(),
                        data.areaName(),
                        data.courseCode(),
                        data.courseName(),
                        data.credits(),
                        data.grade(),
                        data.retake());
            } else {
                existing.get(edit.recordId()).edit(data, reportDepartmentId != null);
            }
        }
        recalculateCreditsAndGpa();
    }

    public static final class InvalidRecordSelection extends RuntimeException {}

    /** 같은 학기의 같은 학수번호를 같은 수강 기록으로 보고 한 번씩만 잇는다. */
    private static void inheritOriginal(CourseRecord added, List<CourseRecord> previousRecords) {
        previousRecords.stream()
                .filter(previous -> previous.getSemester().equals(added.getSemester())
                        && Objects.equals(previous.getCourseCode(), added.getCourseCode()))
                .findFirst()
                .ifPresent(previous -> {
                    added.inheritOriginal(previous);
                    previousRecords.remove(previous);
                });
    }

    /**
     * 졸업 요건을 확인할 학과를 바꾸고 제1전공 과목의 이수구분은 일교, 이수영역은 자선으로 돌린다.
     * 새 학과에서도 전공으로 인정되는 과목은 학생이 직접 다시 고른다. 원래 학과와 이수구분, 이수영역은 남겨 둔다.
     * 같은 학과에서 과정만 바꾸면 전공 과목은 그대로이므로 직접 고친 이수구분을 지킨다.
     *
     * @param track 과정을 나누지 않는 학과면 null
     */
    public void changeReportDepartment(Long departmentId, StudentTrack track) {
        if (departmentId == null) throw new IllegalArgumentException("departmentId must not be null");
        if (departmentId.equals(reportDepartmentId)) {
            this.reportTrack = track;
            return;
        }
        restoreDepartment();
        this.reportDepartmentId = departmentId;
        this.reportTrack = track;
        courseRecords.stream()
                .filter(record -> isFirstMajor(record.getCourseTypeName()))
                .forEach(CourseRecord::changeToFreeElective);
    }

    /** 성적표의 원래 학과와 이수구분, 이수영역으로 되돌린다. 학과를 바꾼 뒤 추가한 과목은 그대로 둔다. */
    public void restoreDepartment() {
        this.reportDepartmentId = null;
        this.reportTrack = null;
        courseRecords.forEach(CourseRecord::restoreOriginal);
    }

    // 이수구분이 없는 과목도 있다. Set.of는 null을 물으면 예외를 던진다.
    public static boolean isFirstMajor(String courseTypeName) {
        return courseTypeName != null && FIRST_MAJOR_TYPES.contains(courseTypeName);
    }

    /** 졸업 요건을 판정할 학과. */
    public Long getEffectiveDepartmentId() {
        return reportDepartmentId != null ? reportDepartmentId : departmentId;
    }

    /** 졸업 요건을 심화과정으로 판정할지 여부. 성적표의 공학인증심화대상 값은 원래 학과에만 쓴다. */
    public boolean isEffectiveEngineeringCertified() {
        return reportDepartmentId != null ? reportTrack == StudentTrack.ADVANCED : engineeringCertified;
    }

    /**
     * 보유한 수강 이력을 기준으로 총취득학점과 평점 평균(GPA)을 다시 계산해 갱신한다.
     * 대학 학사 규칙에 따라 취득학점과 평점 계산용 학점(GPA 분모)을 분리한다.
     * - totalCredits: 이수에 성공한 학점의 합. 이수 실패인 F·NP 과목 학점은 제외한다.
     * - gpa: Σ(등급 평점 × 과목 학점) ÷ 평점 계산용 학점. 소수 셋째 자리에서 반올림하여 소수 둘째 자리까지.
     *   Pass/Fail 과목인 P·NP는 평점 계산(분모·분자)에서 완전히 제외한다.
     *   F는 취득학점에는 포함되지 않지만 평점 분모에는 포함되어 평점을 끌어내린다(평점 0).
     *   평점 계산용 학점이 0이면 GPA는 0.00이다.
     */
    private void recalculateCreditsAndGpa() {
        // 취득학점: F·NP(이수 실패)를 제외한 학점의 합
        this.totalCredits = courseRecords.stream()
                .filter(r -> r.getGrade() != Grade.F && r.getGrade() != Grade.NP)
                .mapToInt(CourseRecord::getCredits)
                .sum();

        BigDecimal calculatedGpa = calculateGpa(courseRecords);
        this.gpa = calculatedGpa != null ? calculatedGpa : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    /** 현재 수강 이력의 전공·전필 평점. 평가 가능한 학점이 없으면 0점과 구별하기 위해 null을 반환한다. */
    public BigDecimal calculateMajorGpa() {
        return calculateGpa(courseRecords.stream()
                .filter(record -> isFirstMajor(record.getCourseTypeName()))
                .toList());
    }

    /** 성적표 기본 정보에 보여 줄 전공 평점. 졸업 요건 기준 학과를 바꿔도 원래 학과의 전공 과목으로 계산한다. */
    public BigDecimal calculateOriginalMajorGpa() {
        return calculateGpa(courseRecords.stream()
                .filter(record -> isFirstMajor(record.getUnchangedCourseTypeName()))
                .toList());
    }

    /**
     * 성적표 기본 정보에 보여 줄 복수1 평점. 졸업 요건 기준 학과를 바꾼 뒤 고친 이수구분은 반영하지 않는다.
     * 복수전공 미등록 또는 평가 가능한 학점이 없으면 null을 반환한다.
     */
    public BigDecimal calculateDualMajor1Gpa() {
        if (dualMajor1Id == null) {
            return null;
        }
        return calculateGpa(courseRecords.stream()
                .filter(r -> "복수1".equals(r.getUnchangedCourseTypeName()))
                .toList());
    }

    // 전체·전공별 평점에 동일한 학점 가중평균과 반올림 기준 적용. PDF 원본 평점으로 대체하지 않는다.
    private BigDecimal calculateGpa(List<CourseRecord> records) {
        return GpaCalculator.calculate(records, CourseRecord::getCredits, CourseRecord::getGrade);
    }

    /**
     * 수강 이력 목록의 불변 뷰를 반환한다.
     */
    public List<CourseRecord> getCourseRecords() {
        return Collections.unmodifiableList(courseRecords);
    }

    /**
     * 보유한 수강 이력 중 이수에 성공한 학점 합을 반환한다. P는 포함하고 F·NP는 제외한다.
     */
    public int recordedCredits() {
        return courseRecords.stream()
                .filter(r -> r.getGrade() != Grade.F && r.getGrade() != Grade.NP)
                .mapToInt(CourseRecord::getCredits)
                .sum();
    }

    /**
     * 원문 총취득학점과 파싱된 취득학점 합의 차이를 반환한다.
     * 양수면 PDF에 기재된 총취득학점보다 파싱된 과목 학점이 적어 이수 이력을 더 추가해야 함을,
     * 음수면 파싱된 취득학점 합이 원문 총취득학점보다 많음을 의미한다.
     * 0이면 PDF 파싱 결과와 총취득학점이 정합함을 뜻한다.
     */
    public int creditGap() {
        return totalCredits - recordedCredits();
    }

    /**
     * 소프트 삭제를 수행한다. 삭제 시각을 외부에서 주입받아 기록한다.
     * 이미 삭제된 상태이면 IllegalStateException을 던진다.
     */
    public void markAsDeleted(LocalDateTime deletedAt) {
        if (isDeleted()) {
            throw new IllegalStateException("이미 삭제된 성적표입니다.");
        }
        if (deletedAt == null) {
            throw new IllegalArgumentException("deletedAt must not be null");
        }
        this.deletedAt = deletedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
