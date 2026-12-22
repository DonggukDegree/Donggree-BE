package com.donggree.roadmap.internal.application.readmodel;

import com.donggree.graduation.PlannedGraduationView;
import com.donggree.roadmap.internal.domain.RoadmapPlan;

/**
 * 저장된 계획과 그 계획을 반영한 졸업 요건 판정 결과.
 *
 * @param completedSemesters 성적표의 등록 정규학기 수
 */
public record RoadmapReadModel(RoadmapPlan plan, PlannedGraduationView graduation, int completedSemesters) {}
