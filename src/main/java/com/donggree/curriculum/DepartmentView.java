package com.donggree.curriculum;

import java.util.List;

/**
 * 다른 모듈의 학과 선택지에 쓰는 공개 읽기 전용 DTO.
 *
 * @param tracks 골라야 하는 과정. 심화과정과 일반과정을 나누지 않는 학과면 비어 있다
 */
public record DepartmentView(Long id, String collegeName, String departmentName, List<StudentTrack> tracks) {

    /** 과정을 나누지 않는 학과. */
    public DepartmentView(Long id, String collegeName, String departmentName) {
        this(id, collegeName, departmentName, List.of());
    }

    /** 이 학과를 해당 과정으로 고를 수 있는지. 과정을 나누지 않는 학과는 과정 없이(null) 골라야 한다. */
    public boolean offers(StudentTrack track) {
        return tracks.isEmpty() ? track == null : track != null && tracks.contains(track);
    }
}
