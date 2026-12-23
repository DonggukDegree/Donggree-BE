package com.donggree.transcript.event;

import com.donggree.curriculum.StudentTrack;

/**
 * 졸업 요건을 판정할 학과나 과정이 달라졌을 때 같은 트랜잭션에서 발행한다.
 * 학생이 학과나 과정을 바꾸거나 되돌렸을 때, 성적표를 처음 올렸거나 새로 올려 학과가 달라졌을 때다.
 * 이전 학과 기준으로 만든 데이터를 정리할 때 사용한다.
 *
 * @param memberId     학과가 달라진 회원 ID
 * @param departmentId 새로 판정할 학과. 성적표의 학과를 찾지 못했으면 null이다
 * @param track        새로 판정할 과정. 과정을 나누지 않는 학과에서는 의미가 없다
 */
public record ReportDepartmentChangedEvent(Long memberId, Long departmentId, StudentTrack track) {}
