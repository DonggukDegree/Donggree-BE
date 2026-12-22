package com.donggree.curriculum;

/** 다른 모듈의 학과 선택지에 쓰는 공개 읽기 전용 DTO. */
public record DepartmentView(Long id, String collegeName, String departmentName) {}
