package com.donggree.roadmap.internal.application.readmodel;

import com.donggree.curriculum.DepartmentView;
import java.util.List;

/** 신입생의 입학년도와 고를 수 있는 학과. 졸업 요건이 아직 없으면 학과가 비어 있다. */
public record FreshmanDepartments(int admissionYear, List<DepartmentView> departments) {}
