package com.donggree.curriculum.internal.application;

import com.donggree.curriculum.CourseClassificationView;
import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.curriculum.GraduationRuleView;
import com.donggree.curriculum.RequirementSetView;
import com.donggree.curriculum.StudentTrack;
import com.donggree.curriculum.internal.domain.areatype.AreaType;
import com.donggree.curriculum.internal.domain.areatype.AreaTypeRepository;
import com.donggree.curriculum.internal.domain.college.College;
import com.donggree.curriculum.internal.domain.college.CollegeRepository;
import com.donggree.curriculum.internal.domain.courseclassification.CourseClassification;
import com.donggree.curriculum.internal.domain.courseclassification.CourseClassificationRepository;
import com.donggree.curriculum.internal.domain.department.Department;
import com.donggree.curriculum.internal.domain.department.DepartmentRepository;
import com.donggree.curriculum.internal.domain.enums.RequirementTrack;
import com.donggree.curriculum.internal.domain.graduationrule.GraduationRule;
import com.donggree.curriculum.internal.domain.requirementset.RequirementSet;
import com.donggree.curriculum.internal.domain.requirementset.RequirementSetRepository;
import com.donggree.curriculum.internal.domain.ruletype.RuleType;
import com.donggree.curriculum.internal.domain.ruletype.RuleTypeRepository;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurriculumLookupServiceImpl implements CurriculumLookupService {

    private final DepartmentRepository departmentRepository;
    private final CollegeRepository collegeRepository;
    private final RequirementSetRepository requirementSetRepository;
    private final RuleTypeRepository ruleTypeRepository;
    private final CourseClassificationRepository courseClassificationRepository;
    private final AreaTypeRepository areaTypeRepository;

    @Override
    public Optional<Long> findDepartmentId(
            String departmentName, int admissionYear, boolean engineeringCertified, String collegeName) {
        if (departmentName == null || departmentName.isBlank()) {
            return Optional.empty();
        }
        String trimmedName = departmentName.trim();
        List<Department> candidates = departmentRepository.findAllByDepartmentName(trimmedName);
        if (candidates.isEmpty()) {
            String normalizedName = stripTrailingParentheticalSuffix(trimmedName);
            if (!normalizedName.equals(trimmedName)) {
                candidates = departmentRepository.findAllByDepartmentName(normalizedName);
            }
        }
        // 일반적인 단일 학과는 세트 등록 여부와 무관하게 기존 업로드 동작을 유지한다.
        if (candidates.size() == 1) return Optional.of(candidates.getFirst().getId());
        if (candidates.isEmpty()) return Optional.empty();

        var matchingIds =
                requirementSetRepository
                        .findByDepartmentIdInAndActiveTrue(
                                candidates.stream().map(Department::getId).toList())
                        .stream()
                        .filter(set -> set.appliesTo(admissionYear, RequirementTrack.ofStudent(engineeringCertified)))
                        .map(RequirementSet::getDepartmentId)
                        .collect(Collectors.toSet());
        List<Department> matching = candidates.stream()
                .filter(dept -> matchingIds.contains(dept.getId()))
                .toList();
        if (matching.size() == 1) return Optional.of(matching.getFirst().getId());

        // 세트가 없어도 단과대로 학과를 특정할 수 있으면 저장 가능. 리포트는 기존 세트 부재 처리.
        if (collegeName == null || collegeName.isBlank()) return Optional.empty();
        var college = collegeRepository.findByCollegeName(collegeName.trim());
        if (college.isEmpty()) return Optional.empty();
        List<Department> narrowed = (matching.isEmpty() ? candidates : matching)
                .stream()
                        .filter(dept -> dept.getCollegeId().equals(college.get().getId()))
                        .toList();
        return narrowed.size() == 1 ? Optional.of(narrowed.getFirst().getId()) : Optional.empty();
    }

    private String stripTrailingParentheticalSuffix(String departmentName) {
        String normalizedName = departmentName;
        while (true) {
            String withoutSuffix =
                    normalizedName.replaceFirst("\\s*[（(][^()（）]*[)）]\\s*$", "").trim();
            if (withoutSuffix.equals(normalizedName)) return normalizedName;
            normalizedName = withoutSuffix;
        }
    }

    @Override
    public Map<Long, String> findDepartmentNamesByIds(List<Long> departmentIds) {
        if (departmentIds.isEmpty()) {
            return new HashMap<>();
        }
        return departmentRepository.findAllById(departmentIds).stream()
                .collect(Collectors.toMap(Department::getId, Department::getDepartmentName));
    }

    @Override
    public List<Long> findDepartmentIdsWithSameName(Long departmentId) {
        return departmentRepository
                .findById(departmentId)
                .map(department -> departmentRepository.findAllByDepartmentName(department.getDepartmentName()).stream()
                        .map(Department::getId)
                        .toList())
                .orElse(List.of());
    }

    @Override
    public Map<Long, String> findCollegeNamesByDepartmentIds(List<Long> departmentIds) {
        if (departmentIds.isEmpty()) {
            return new HashMap<>();
        }
        var departments = departmentRepository.findAllById(departmentIds);
        Map<Long, String> collegeNames =
                collegeRepository
                        .findAllById(departments.stream()
                                .map(Department::getCollegeId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(College::getId, College::getCollegeName));
        Map<Long, String> result = new HashMap<>();
        for (Department department : departments) {
            String collegeName = collegeNames.get(department.getCollegeId());
            if (collegeName != null) {
                result.put(department.getId(), collegeName);
            }
        }
        return result;
    }

    @Override
    public Optional<String> findCollegeNameByDepartmentId(Long departmentId) {
        if (departmentId == null) {
            return Optional.empty();
        }
        return departmentRepository
                .findById(departmentId)
                .map(Department::getCollegeId)
                .flatMap(collegeRepository::findById)
                .map(College::getCollegeName);
    }

    @Override
    public Optional<RequirementSetView> findActiveRequirementSet(
            Long departmentId, int admissionYear, boolean engineeringCertified) {
        RequirementTrack studentTrack = RequirementTrack.ofStudent(engineeringCertified);
        return requirementSetRepository.findByDepartmentIdAndActiveTrue(departmentId).stream()
                .filter(rs -> rs.appliesTo(admissionYear, studentTrack))
                .findFirst()
                .map(rs -> {
                    Department department =
                            departmentRepository.findById(rs.getDepartmentId()).orElse(null);
                    String departmentName = department == null ? null : department.getDepartmentName();
                    String collegeName = department == null
                            ? null
                            : collegeRepository
                                    .findById(department.getCollegeId())
                                    .map(College::getCollegeName)
                                    .orElse(null);
                    return new RequirementSetView(
                            rs.getId(),
                            rs.getDepartmentId(),
                            rs.getYearStart(),
                            rs.getYearEnd(),
                            collegeName,
                            departmentName,
                            rs.getStudentNotice(),
                            rs.getTrack().name());
                });
    }

    @Override
    public List<DepartmentView> findDepartmentsWithRequirementSet(int admissionYear) {
        Map<Long, List<RequirementSet>> sets = requirementSetRepository
                .findByActiveTrueAndYearStartLessThanEqualAndYearEndGreaterThanEqual(admissionYear, admissionYear)
                .stream()
                .collect(Collectors.groupingBy(RequirementSet::getDepartmentId));
        List<Department> departments = departmentRepository.findAllById(List.copyOf(sets.keySet()));
        Map<Long, String> collegeNames =
                collegeRepository
                        .findAllById(departments.stream()
                                .map(Department::getCollegeId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(College::getId, College::getCollegeName));
        return departments.stream()
                .map(department -> new DepartmentView(
                        department.getId(),
                        collegeNames.get(department.getCollegeId()),
                        department.getDepartmentName(),
                        studentTracks(sets.get(department.getId()))))
                .sorted(Comparator.comparing(DepartmentView::collegeName)
                        .thenComparing(DepartmentView::departmentName)
                        .thenComparing(DepartmentView::id))
                .toList();
    }

    /** 과정을 나누지 않는 세트(ALL)만 있으면 비어 있다. */
    private static List<StudentTrack> studentTracks(List<RequirementSet> sets) {
        return Arrays.stream(StudentTrack.values())
                .filter(track ->
                        sets.stream().anyMatch(set -> set.getTrack().name().equals(track.name())))
                .toList();
    }

    @Override
    public List<GraduationRuleView> findGraduationRules(Long requirementSetId) {
        return requirementSetRepository
                .findById(requirementSetId)
                .map(rs -> {
                    List<GraduationRule> rules = rs.getRules();
                    if (rules.isEmpty()) {
                        return List.<GraduationRuleView>of();
                    }
                    List<Long> ruleTypeIds = rules.stream()
                            .map(GraduationRule::getRuleTypeId)
                            .distinct()
                            .toList();
                    Map<Long, RuleType> ruleTypeById = ruleTypeRepository.findAllById(ruleTypeIds).stream()
                            .collect(Collectors.toMap(RuleType::getId, Function.identity()));
                    return rules.stream()
                            .map(rule -> {
                                RuleType rt = ruleTypeById.get(rule.getRuleTypeId());
                                return new GraduationRuleView(
                                        rule.getId(),
                                        rt != null ? rt.getTypeName() : "UNKNOWN",
                                        rt != null ? rt.getCourseType() : null,
                                        rule.getRuleName(),
                                        rule.getRuleConfig());
                            })
                            .toList();
                })
                .orElse(List.of());
    }

    @Override
    public Map<String, CourseClassificationView> findCourseClassifications(
            List<String> courseCodes, int admissionYear) {
        if (courseCodes == null || courseCodes.isEmpty()) {
            return Map.of();
        }

        Map<String, CourseClassification> byCode =
                courseClassificationRepository.findByCourseCodeIn(courseCodes).stream()
                        .filter(cc ->
                                admissionYear >= cc.getStudentYearStart() && admissionYear <= cc.getStudentYearEnd())
                        .collect(Collectors.toMap(
                                CourseClassification::getCourseCode, Function.identity(), (a, b) -> a));

        // area_type_id → area_name 일괄 조회
        List<Long> areaTypeIds = byCode.values().stream()
                .map(CourseClassification::getAreaTypeId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        Map<Long, String> areaNameById = areaTypeRepository.findAllById(areaTypeIds).stream()
                .collect(Collectors.toMap(AreaType::getId, AreaType::getAreaName));

        return byCode.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> {
            CourseClassification cc = e.getValue();
            return new CourseClassificationView(
                    cc.getCourseType(),
                    cc.getAreaTypeId() != null ? areaNameById.get(cc.getAreaTypeId()) : null,
                    cc.getSubCategory(),
                    cc.getSubjectDomain());
        }));
    }
}
