package com.donggree.place.internal.domain;

/**
 * 작성자 프로필 이미지로 쓰는 성장 단계(1~4). 이수 학기 수는 공개하지 않고 이 단계만 내보낸다.
 * 화면의 내 프로필도 같은 기준을 쓴다(FE utils/home/homeCharacter.ts의 getCharacterStage).
 */
public final class GrowthStage {

    private static final int FIRST = 1;
    private static final int LAST = 4;
    private static final int SEMESTERS_PER_STAGE = 2;

    private GrowthStage() {}

    /**
     * 0~1학기 1단계, 2~3학기 2단계, 4~5학기 3단계, 6학기 이상 4단계.
     *
     * @param staff 승인된 교직원은 학기가 없어 마지막 단계로 본다
     * @param completedSemesters 등록 정규학기 수. 성적표가 없으면 null이고 첫 단계로 본다
     */
    public static int of(boolean staff, Integer completedSemesters) {
        if (staff) {
            return LAST;
        }
        if (completedSemesters == null) {
            return FIRST;
        }
        return Math.clamp(completedSemesters / SEMESTERS_PER_STAGE + FIRST, FIRST, LAST);
    }
}
